package io.ontoaxis.core.service;

import java.util.Set;
import io.ontoaxis.core.dto.EffectiveAuthorizationDTO;

/**
 * 共享工作流布局前复用与画布相同的资源核验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LineageVisibility {

	/**
	 * @param grant 当前请求的有效授权
	 * @return 当前可见的类型和资源标识组合
	 */
	Set<String> keys(EffectiveAuthorizationDTO grant);

}
