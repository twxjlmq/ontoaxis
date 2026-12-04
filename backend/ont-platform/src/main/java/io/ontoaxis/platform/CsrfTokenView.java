package io.ontoaxis.platform;

/**
 * 定义浏览器提交写请求所需的 CSRF 信息。
 *
 * @param token 框架生成并按默认处理器编码的 CSRF 值
 * @param headerName 写请求需要附加的请求头
 * @param parameterName 表单提交使用的参数名
 * @author 乌草坡
 * @since 0.1.0-SNAPSHOT
 */
public record CsrfTokenView(String token, String headerName, String parameterName) {
}
