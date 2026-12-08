package io.ontoaxis.system.dto;

import io.ontoaxis.platform.security.identity.AuthenticatedIdentity;
import io.ontoaxis.platform.web.BusinessException;

/**
 * 提供写用例审计事实及普通状态版本前置条件，不承载授权规则。
 *
 * @param actor 由可信调用端提供的审计身份
 * @param expectedTargetVersion 调用端读取的目标版本，无前置条件时为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record WriteMetadataDTO(AuthenticatedIdentity actor, Long expectedTargetVersion) {
	public WriteMetadataDTO {
		java.util.Objects.requireNonNull(actor, "审计主体不能为空");
	}

	/**
	 * 校验普通目标版本前置条件。
	 * @param actualVersion 当前聚合版本，变化时要求调用方重新读取
	 */
	public void verifyVersion(long actualVersion) {
		if (expectedTargetVersion != null && expectedTargetVersion != actualVersion) {
			throw new BusinessException(409, "TARGET_VERSION_CONFLICT", "目标已变更，请刷新后重试");
		}
	}
}
