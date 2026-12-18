package io.ontoaxis.dataconnection.dto;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;

/**
 * 已读取的在线文档，保留原始字节以便对比内容并原样交付。
 *
 * @param contentType 已验证的媒体类型
 * @param bytes 文档原始字节
 * @param sha256 内容摘要
 * @param fetchedAt 远程读取时间
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
public record OnlineDocumentContentDTO(String contentType, byte[] bytes, String sha256, Instant fetchedAt,
		RecordAuditDTO audit) {
	/**
	 * 为已验证的远程内容计算 SHA-256。
	 * @param document 受控客户端返回的文档
	 * @return 附内容摘要和读取时间的文档
	 */
	public static OnlineDocumentContentDTO fromRemote(RemoteDocumentDTO document) {
		byte[] data = document.bytes();
		if (data.length == 0 || data.length > 4 * 1024 * 1024)
			throw new BusinessException(413, "DOCUMENT_SIZE", "文档为空或超过大小限制");
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
			return new OnlineDocumentContentDTO(document.contentType(), data, HexFormat.of().formatHex(digest),
					Instant.now(), null);
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("运行环境缺少 SHA-256", ex);
		}
	}

	@Override
	public String toString() {
		return "OnlineDocumentContentDTO[" + this.contentType + "]";
	}
}
