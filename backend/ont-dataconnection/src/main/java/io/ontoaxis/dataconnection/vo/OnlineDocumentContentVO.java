package io.ontoaxis.dataconnection.vo;

import java.time.Instant;
import java.util.Base64;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 在线文档内容。
 *
 * @param contentType 已验证的媒体类型
 * @param contentBase64 文档原始字节的 Base64 编码
 * @param sha256 内容摘要
 * @param size 原始字节数
 * @param fetchedAt 远程读取时间
 * @param audit 创建及最近修改信息
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "在线文档内容")
public record OnlineDocumentContentVO(
		@Schema(description = "已验证的媒体类型", requiredMode = Schema.RequiredMode.REQUIRED) String contentType,
		@Schema(description = "原始文档的 Base64 编码", requiredMode = Schema.RequiredMode.REQUIRED) String contentBase64,
		@Schema(description = "内容 SHA-256", requiredMode = Schema.RequiredMode.REQUIRED) String sha256,
		@Schema(description = "原始字节数", requiredMode = Schema.RequiredMode.REQUIRED) int size,
		@Schema(description = "远程读取时间", requiredMode = Schema.RequiredMode.REQUIRED) Instant fetchedAt,
		@Schema(description = "创建及最近修改信息", nullable = true) RecordAuditDTO audit) {
	/**
	 * 转换为接口结果。
	 * @param row 服务层结果
	 * @return 在线文档内容
	 */
	public static OnlineDocumentContentVO fromDTO(OnlineDocumentContentDTO row) {
		return new OnlineDocumentContentVO(row.contentType(), Base64.getEncoder().encodeToString(row.bytes()),
				row.sha256(), row.bytes().length, row.fetchedAt(), row.audit());
	}

	@Override
	public String toString() {
		return "OnlineDocumentContentVO[" + this.contentType + "]";
	}
}
