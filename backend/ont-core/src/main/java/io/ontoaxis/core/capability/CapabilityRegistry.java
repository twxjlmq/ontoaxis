package io.ontoaxis.core.capability;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.SmartInitializingSingleton;

/**
 * 持有由 HTTP 权限注解汇总的不可变目录，不再维护手工权限或前端页面注册表。
 * <p>
 * 常规装配在全部单例完成后扫描，再由 ApplicationRunner 同步数据库；提前读取失败关闭。 相同编码和元数据合并，冲突或越界阻止初始化，不发布半份目录。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class CapabilityRegistry implements SmartInitializingSingleton {

	private final java.util.function.Supplier<List<PermissionDefinition>> permissionAnnotationScanner;

	private volatile List<PermissionDefinition> permissions;

	/**
	 * 注册扫描式目录，暂不解析 Controller 依赖。
	 * @param permissionAnnotationScanner 当前应用已装配入口的扫描器
	 */
	public CapabilityRegistry(java.util.function.Supplier<List<PermissionDefinition>> permissionAnnotationScanner) {
		this.permissionAnnotationScanner = permissionAnnotationScanner;
	}

	/**
	 * 根据已取得的定义校验目录，用于确定性元数据验证。
	 * @param definitions 已取得的权限元数据
	 */
	public CapabilityRegistry(List<PermissionDefinition> definitions) {
		this.permissionAnnotationScanner = null;
		this.permissions = validated(definitions);
	}

	@Override
	public void afterSingletonsInstantiated() {
		if (this.permissionAnnotationScanner != null) {
			this.permissions = validated(this.permissionAnnotationScanner.get());
		}
	}

	/**
	 * @return 已完成校验的不可变权限目录；初始化前拒绝读取
	 */
	public List<PermissionDefinition> permissions() {
		List<PermissionDefinition> snapshot = this.permissions;
		if (snapshot == null) {
			throw new IllegalStateException("权限注解目录尚未完成初始化");
		}
		return snapshot;
	}

	/**
	 * 合并相同编码并拒绝冲突，成功后一次发布稳定顺序。
	 * @param definitions 扫描结果
	 * @return 校验后的目录
	 */
	private List<PermissionDefinition> validated(List<PermissionDefinition> definitions) {
		Map<String, PermissionDefinition> unique = new LinkedHashMap<>();
		for (PermissionDefinition definition : definitions) {
			PermissionDefinition existing = unique.putIfAbsent(definition.code(), definition);
			if (existing != null && !existing.equals(definition)) {
				throw new IllegalArgumentException("同一权限编码存在不同名称或模块：" + definition.code());
			}
			if (unique.size() > 5000) {
				throw new IllegalArgumentException("权限目录超过容量限制");
			}
		}
		return unique.values().stream().sorted(Comparator.comparing(PermissionDefinition::code)).toList();
	}

}
