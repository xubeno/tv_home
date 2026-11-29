package com.gathin.tvhome;

import java.util.Map;

/** Conservative fallback where a general anonymous TV catalogue check is still unavailable.
 * These are public programme IDs, with native title checks on 2026-11-29; see VIDEO-RECOMMENDATIONS.md.
 * Unknown programmes and different client versions fail closed. Never infer TV rights from a web URL.
 */
final class TvContentEligibility {
    private static final Map<String, String> YOUKU = new java.util.HashMap<>();
    private static final Map<String, String> BILI_PGC = new java.util.HashMap<>();
    static {
        YOUKU.put("bcaa87c7834c46f99e7b", "嫁金钗");
        YOUKU.put("defb2de92bf046259ffb", "欢迎来龙餐馆");
        YOUKU.put("caab6ed59a5547a78fb1", "光阴之外");
        YOUKU.put("adcf514e1f7b412a91e3", "十万狂花入梦来");
        BILI_PGC.put("46585", "灵笼 第二季"); BILI_PGC.put("28747", "凡人修仙传");
    }
    private TvContentEligibility() { }
    static boolean verified(RecommendationPlatform platform, String version, String id, String title) {
        String expected = platform == RecommendationPlatform.YOUKU && "14.0.1.15".equals(version) ? YOUKU.get(id)
                : platform == RecommendationPlatform.BILIBILI && "1.8.9".equals(version) ? BILI_PGC.get(id) : null;
        return expected != null && FilmCatalog.titleKey(expected).equals(FilmCatalog.titleKey(title));
    }
    static boolean proof(RecommendationPlatform platform, String type, String value) {
        return platform != null && (platform == RecommendationPlatform.TENCENT && value.equals("tencent_tv_catalog")
                || platform == RecommendationPlatform.MANGO && value.equals("mango_ott_catalog")
                || platform == RecommendationPlatform.BILIBILI && type.equals("ugc") && value.equals("bilibili_tv_detail")
                || (platform == RecommendationPlatform.YOUKU || platform == RecommendationPlatform.BILIBILI && type.equals("pgc"))
                    && value.equals("native_verified"));
    }
}
