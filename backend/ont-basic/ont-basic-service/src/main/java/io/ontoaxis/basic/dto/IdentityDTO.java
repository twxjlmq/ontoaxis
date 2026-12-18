package io.ontoaxis.basic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;

/**
 * 标识外部身份及其显示信息，不保存凭据。
 *
 * @param issuer 可信身份签发者
 * @param subject 签发者内稳定的主体标识
 * @param username 身份平台用户名
 * @param displayName 姓名或昵称，缺失时为空字符串
 * @param audit 创建和修改记录，缺失时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record IdentityDTO(String issuer, String subject, String username, String displayName, RecordAuditDTO audit) {
}
