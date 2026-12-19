package io.ontoaxis.workshop.dto;

/**
 * 日期时间显示设置。
 *
 * @param zone IANA 时区标识，空串使用浏览器本地时区
 * @param editable 运行时是否允许用户切换时区
 * @param precision 时间精度
 * @param hour12 是否使用 12 小时制
 * @author 乌草坡
 * @since 0.1.0
 */
public record WorkshopDateTimeDTO(String zone, boolean editable, String precision, boolean hour12) {

}
