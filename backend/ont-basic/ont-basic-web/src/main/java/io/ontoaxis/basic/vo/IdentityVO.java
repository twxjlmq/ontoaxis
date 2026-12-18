package io.ontoaxis.basic.vo;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 提供已验证身份的最小目录投影，不保存凭据。
 *
 * @param issuer 可信身份签发者
 * @param subject 签发者内稳定的主体标识
 * @param username 身份平台的登录用户名
 * @param displayName 身份平台的姓名或昵称，缺失时为空字符串
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "提供已验证身份的最小目录投影，不保存凭据。")
public record IdentityVO(@Schema(description = "可信身份签发者", requiredMode = Schema.RequiredMode.REQUIRED) String issuer,
		@Schema(description = "签发者内稳定的主体标识", requiredMode = Schema.RequiredMode.REQUIRED) String subject,
		@Schema(description = "身份平台的登录用户名", requiredMode = Schema.RequiredMode.REQUIRED) String username,
		@Schema(description = "身份平台的姓名或昵称，缺失时为空字符串", requiredMode = Schema.RequiredMode.REQUIRED) String displayName,
		@Schema(description = "创建和修改记录", nullable = true) RecordAuditDTO audit) {

	/**
	 * 从持久化模型提取接口展示字段。
	 * @param model 已读取的业务数据
	 * @return 不暴露持久化类型的接口视图
	 */
	public static IdentityVO fromDTO(IdentityDTO model) {
		return new IdentityVO(model.issuer(), model.subject(), model.username(), model.displayName(), model.audit());
	}
}
