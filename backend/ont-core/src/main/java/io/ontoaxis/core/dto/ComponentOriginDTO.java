package io.ontoaxis.core.dto;

/**
 * 待核验的嵌入组件位置，不能指定执行身份或父链路。
 *
 * @param appId 应用标识
 * @param release 应用发布序号
 * @param widgetId 组件标识
 * @author 乌草坡
 * @since 0.1.0
 */
public record ComponentOriginDTO(String appId, long release, String widgetId) {
}
