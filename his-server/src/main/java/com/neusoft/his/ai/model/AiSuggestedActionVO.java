package com.neusoft.his.ai.model;

/** 白名单页面导航提示：只有 routeKey（AiRouteKey）与当前语言 label，不含 URL/脚本/动作参数。 */
public record AiSuggestedActionVO(AiRouteKey routeKey, String label) {
}
