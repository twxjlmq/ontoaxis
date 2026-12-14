package io.ontoaxis.basic.dto;

import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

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
	 * 从入口授权结果提取写入所需的审计身份和版本前置条件。
	 * @param metadata 当前调用的授权元数据
	 * @return 业务写入元数据
	 */
	public static WriteMetadataDTO fromAuthorization(AuthorizationMetadataDTO metadata) {
		return new WriteMetadataDTO(metadata.actor(), metadata.targetVersion());
	}

	/**
	 * 将可信操作人写入基础模块实体的记录字段。
	 * @param entity 支持创建人及更新人的业务实体
	 * @param creating 是否为新增
	 */
	public void applyRecordActor(io.ontoaxis.core.entity.AbstractRecordEntity entity, boolean creating) {
		String name = actor.displayName() == null || actor.displayName().isBlank() ? actor.username()
				: actor.displayName();
		if (creating) {
			entity.setCreatorId(actor.subject());
			entity.setCreator(name);
		}
		entity.setUpdaterId(actor.subject());
		entity.setUpdater(name);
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
