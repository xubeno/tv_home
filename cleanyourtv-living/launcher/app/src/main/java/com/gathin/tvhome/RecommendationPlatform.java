package com.gathin.tvhome;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import java.util.LinkedHashMap;
import java.util.Map;

/** Order is the user's duplicate-content preference, not a playback entitlement. */
enum RecommendationPlatform {
    TENCENT("tencent", "com.ktcp.video", "腾讯视频"),
    YOUKU("youku", "com.cibn.tv", "优酷"),
    BILIBILI("bilibili", "com.xiaodianshi.tv.yst", "哔哩哔哩"),
    MANGO("mango", "com.hunantv.license", "芒果TV");

    final String key, packageName, label;
    RecommendationPlatform(String key, String packageName, String label) {
        this.key = key; this.packageName = packageName; this.label = label;
    }
    static RecommendationPlatform from(String key) {
        for (RecommendationPlatform platform : values()) if (platform.key.equals(key)) return platform;
        return null;
    }
    static Map<RecommendationPlatform, String> installed(Context context) {
        Map<RecommendationPlatform, String> result = new LinkedHashMap<>();
        PackageManager pm = context.getPackageManager();
        for (RecommendationPlatform platform : values()) try {
            PackageInfo info = pm.getPackageInfo(platform.packageName, 0);
            if (info.applicationInfo != null && info.applicationInfo.enabled
                    && (pm.getLeanbackLaunchIntentForPackage(platform.packageName) != null
                    || pm.getLaunchIntentForPackage(platform.packageName) != null))
                result.put(platform, info.versionName == null ? "" : info.versionName);
        } catch (PackageManager.NameNotFoundException ignored) { }
        return result;
    }
    String uri(String contentId, String contentType, String partId) {
        if (this == TENCENT && contentId.matches("[A-Za-z0-9]{8,40}"))
            return "tenvideo2://tvrecommendation/video?action=1&cover_id=" + contentId;
        if (this == YOUKU && contentId.matches("[A-Za-z0-9]{8,64}"))
            return "cibntv_yingshi://yingshi_youku_detail?id=" + contentId;
        if (this == BILIBILI && contentId.matches("[1-9][0-9]{0,17}")
                && (contentType.equals("ugc") || contentType.equals("pgc")))
            return "yst://com.xiaodianshi.tv.yst?type=3&isBangumi="
                    + (contentType.equals("pgc") ? "1&seasonId=" : "0&avId=") + contentId;
        if (this == MANGO && contentId.matches("[1-9][0-9]{0,11}") && partId.matches("[1-9][0-9]{0,11}"))
            return "mgtvapp://vod/player?clipId=" + contentId + "&partId=" + partId + "&fullPlay=0";
        return null;
    }
    Intent intent(String contentId, String contentType, String partId) {
        String value = uri(contentId, contentType, partId);
        return value == null ? null : new Intent(Intent.ACTION_VIEW, Uri.parse(value)).setPackage(packageName);
    }
}
