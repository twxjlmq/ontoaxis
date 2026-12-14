package io.ontoaxis.core.security.context;

import io.ontoaxis.core.dto.AuthorizationMetadataDTO;
import io.ontoaxis.core.security.permission.PermissionTargetId;

/**
 * 向 Controller 提供本次方法授权通过后的只读元数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AuthorizationMetadataContext {

	/**
	 * 获取当前调用的授权元数据。
	 * @throws IllegalStateException 当前调用未绑定授权元数据
	 * @return 本次调用的授权元数据
	 */
	AuthorizationMetadataDTO requireCurrent();

	/**
	 * 校验当前授权目标与请求目标一致，返回同一份授权元数据。
	 * @param targetId 请求目标标识，无目标时为空
	 * @return 目标匹配的授权元数据
	 * @throws IllegalStateException 缺少授权元数据或目标不匹配
	 */
	default AuthorizationMetadataDTO requireMatchingTarget(String targetId) {
		AuthorizationMetadataDTO metadata = requireCurrent();
		if (!PermissionTargetId.matches(targetId, metadata.targetId())) {
			throw new IllegalStateException("入口目标上下文不匹配");
		}
		return metadata;
	}

}
