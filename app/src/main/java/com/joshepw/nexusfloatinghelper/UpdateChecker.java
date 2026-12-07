package com.joshepw.nexusfloatinghelper;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 检查 GitHub Releases 上是否有新版本。
 *
 * 安全调整：
 * - 仓库改为 Zero-hhac/FloatingDock（之前指向原作者仓库）。
 * - 不再在应用内用 DownloadManager 下载 APK（原实现不校验下载地址、用 tag 名拼文件名，
 *   还需要 REQUEST_INSTALL_PACKAGES / WRITE_EXTERNAL_STORAGE 权限）。
 *   现在只用浏览器打开 Release 页面，由用户自行下载，系统安装器会校验签名。
 * - 打开的链接必须是本仓库在 github.com 上的 HTTPS 地址，否则退回固定的 Releases 页面。
 * - 所有回调都切回主线程（原实现有两处在子线程直接回调，弹 Toast 会崩溃）。
 */
public final class UpdateChecker {
    private static final String TAG = "UpdateChecker";
    private static final String GITHUB_API_URL =
        "https://api.github.com/repos/Zero-hhac/FloatingDock/releases/latest";
    private static final String GITHUB_REPO_URL = "https://github.com/Zero-hhac/FloatingDock";
    private static final String RELEASES_URL = GITHUB_REPO_URL + "/releases";
    private static final int MAX_RESPONSE_CHARS = 512 * 1024;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private UpdateChecker() {
    }

    public static class UpdateInfo {
        private final String versionName;
        private final String releaseUrl;
        private final String releaseNotes;

        UpdateInfo(String versionName, String releaseUrl, String releaseNotes) {
            this.versionName = versionName;
            this.releaseUrl = releaseUrl;
            this.releaseNotes = releaseNotes;
        }

        public String getVersionName() { return versionName; }
        public String getReleaseUrl() { return releaseUrl; }
        public String getReleaseNotes() { return releaseNotes; }
    }

    public interface UpdateCheckCallback {
        void onUpdateAvailable(UpdateInfo updateInfo);
        void onNoUpdateAvailable();
        void onError(String error);
    }

    public static void checkForUpdates(Context context, UpdateCheckCallback callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            HttpURLConnection connection = null;
            try {
                PackageInfo packageInfo = app.getPackageManager().getPackageInfo(app.getPackageName(), 0);
                String currentVersionName = packageInfo.versionName != null ? packageInfo.versionName : "0";

                connection = (HttpURLConnection) new URL(GITHUB_API_URL).openConnection();
                connection.setRequestMethod("GET");
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                connection.setConnectTimeout(10000);
                connection.setReadTimeout(10000);

                int responseCode = connection.getResponseCode();
                if (responseCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    // 仓库还没有发布任何 Release
                    MAIN.post(callback::onNoUpdateAvailable);
                    return;
                }
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    String msg = app.getString(R.string.update_error_connect, responseCode);
                    MAIN.post(() -> callback.onError(msg));
                    return;
                }

                StringBuilder response = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    char[] buf = new char[4096];
                    int n;
                    while ((n = reader.read(buf)) != -1) {
                        response.append(buf, 0, n);
                        if (response.length() > MAX_RESPONSE_CHARS) {
                            throw new IllegalStateException("响应过大");
                        }
                    }
                }

                JsonObject release = JsonParser.parseString(response.toString()).getAsJsonObject();
                String latestVersionName = normalizeTag(getString(release, "tag_name"));
                String releaseNotes = getString(release, "body");
                String releaseUrl = safeReleaseUrl(getString(release, "html_url"));

                if (latestVersionName.isEmpty()) {
                    MAIN.post(callback::onNoUpdateAvailable);
                    return;
                }

                if (isNewerVersion(currentVersionName, latestVersionName)) {
                    UpdateInfo info = new UpdateInfo(latestVersionName, releaseUrl, releaseNotes);
                    MAIN.post(() -> callback.onUpdateAvailable(info));
                } else {
                    MAIN.post(callback::onNoUpdateAvailable);
                }
            } catch (Exception e) {
                Log.e(TAG, "检查更新失败", e);
                String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                MAIN.post(() -> callback.onError(msg));
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private static String getString(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        return el != null && !el.isJsonNull() ? el.getAsString() : "";
    }

    /** 去掉 tag 前缀 v/V，只保留开头的数字与点，例如 "v1.2.3-beta" -> "1.2.3"。 */
    static String normalizeTag(String tag) {
        if (tag == null) return "";
        String t = tag.trim();
        if (t.startsWith("v") || t.startsWith("V")) {
            t = t.substring(1);
        }
        StringBuilder sb = new StringBuilder();
        for (char c : t.toCharArray()) {
            if (Character.isDigit(c) || c == '.') {
                sb.append(c);
            } else {
                break;
            }
        }
        return sb.toString();
    }

    /** 只接受本仓库的 github.com HTTPS 链接，否则退回 Releases 列表页。 */
    static String safeReleaseUrl(String url) {
        if (url != null && url.startsWith(GITHUB_REPO_URL + "/releases/")) {
            return url;
        }
        return RELEASES_URL;
    }

    static boolean isNewerVersion(String currentVersion, String latestVersion) {
        String[] currentParts = normalizeTag(currentVersion).split("\\.");
        String[] latestParts = normalizeTag(latestVersion).split("\\.");
        int maxLength = Math.max(currentParts.length, latestParts.length);
        for (int i = 0; i < maxLength; i++) {
            int currentPart = parsePart(currentParts, i);
            int latestPart = parsePart(latestParts, i);
            if (latestPart != currentPart) {
                return latestPart > currentPart;
            }
        }
        return false;
    }

    private static int parsePart(String[] parts, int i) {
        if (i >= parts.length || parts[i].isEmpty()) return 0;
        try {
            return Integer.parseInt(parts[i]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 用浏览器打开 Release 页面；url 为空时打开 Releases 列表。 */
    public static void openReleasePage(Context context, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(safeReleaseUrl(url)));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Log.e(TAG, "没有可用的浏览器", e);
        }
    }
}
