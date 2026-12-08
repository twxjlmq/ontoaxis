package io.ontoaxis.platform.security.authorization;

import java.util.Set;

import io.ontoaxis.platform.dto.PermissionResourceDTO;

/**
 * 由资源拥有模块只读提供记录的真实归属及版本，不执行调用者权限判断。
 * <p>
 * 注解可指定 Spring Bean 名称；未指定时按 resourceTypes 的资源标识唯一匹配，不推导任意表名。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PermissionResourceDataProvider {

	/**
	 * @return 可自动匹配的资源标识，采用权限编码前两段；空集合仅支持显式引用
	 */
	default Set<String> resourceTypes() {
		return Set.of();
	}

	/**
	 * 按记录标识查询可信资源事实，不存在须明确拒绝。
	 * @param resourceId 注解从入口参数取得的记录标识
	 * @return 与请求目标一致的事实，不能以客户端归属代替数据库结果
	 */
	PermissionResourceDTO getResource(String resourceId);

}
