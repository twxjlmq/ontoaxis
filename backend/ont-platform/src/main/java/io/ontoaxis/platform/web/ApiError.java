package io.ontoaxis.platform.web;

/**
 * 返回给浏览器的最小错误信息。
 *
 * @param code 稳定错误编码
 * @param message 可公开中文提示
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record ApiError(String code, String message) {
}
