package io.ontoaxis.access.security.permission;

import java.util.List;

import io.ontoaxis.core.capability.PermissionDefinition;
import io.ontoaxis.core.security.authorization.PermissionResourceDataProvider;

import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.ListableBeanFactory;

/**
 * 优先使用显式Bean；否则按权限编码前两段唯一匹配提供者，兼容接口代理。
 * <p>
 * 缺失、歧义或类型错误均明确失败，不静默降级，不根据控制器或方法名猜测。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class ResourceDataProviderResolver {

	private final BeanFactory beanFactory;

	/**
	 * @param beanFactory 当前应用提供者的名称和公共接口入口
	 */
	public ResourceDataProviderResolver(BeanFactory beanFactory) {
		this.beanFactory = beanFactory;
	}

	/**
	 * 解析只读提供者，不调用其getResource方法。
	 * @param permissionCode 合法的三段式权限编码
	 * @param explicitName 显式Bean名称；空字符串表示自动匹配
	 * @return 唯一匹配的提供者
	 */
	public PermissionResourceDataProvider resolve(String permissionCode, String explicitName) {
		if (!explicitName.isEmpty()) {
			return this.beanFactory.getBean(explicitName, PermissionResourceDataProvider.class);
		}
		if (!(this.beanFactory instanceof ListableBeanFactory listable)) {
			throw new IllegalStateException("自动匹配需要可枚举Bean工厂");
		}
		if (!PermissionDefinition.isValidCode(permissionCode)) {
			throw new IllegalStateException("权限编码不合法");
		}
		String resourceType = permissionCode.substring(0, permissionCode.lastIndexOf(':'));
		List<PermissionResourceDataProvider> matches = listable.getBeansOfType(PermissionResourceDataProvider.class)
			.values()
			.stream()
			.filter(provider -> provider.resourceTypes().contains(resourceType))
			.toList();
		if (matches.size() != 1) {
			throw new IllegalStateException("资源数据提供者必须唯一匹配：" + resourceType);
		}
		return matches.getFirst();
	}

}
