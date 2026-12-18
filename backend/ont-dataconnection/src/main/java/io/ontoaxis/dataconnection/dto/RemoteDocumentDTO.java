package io.ontoaxis.dataconnection.dto;

/**
 * 已校验的远程内容，仅在请求内部传递，不参与日志或 HTTP 序列化。
 *
 * @param contentType 无参数的响应媒体类型
 * @param bytes 已校验的原始字节
 * @author 乌草坡
 * @since 0.1.0
 */
public record RemoteDocumentDTO(String contentType, byte[] bytes) {
	@Override
	public String toString() {
		return "RemoteDocumentDTO[redacted]";
	}
}
