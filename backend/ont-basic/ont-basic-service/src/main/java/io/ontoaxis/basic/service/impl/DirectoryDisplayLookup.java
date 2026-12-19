package io.ontoaxis.basic.service.impl;

import java.util.List;
import java.util.function.Supplier;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.dto.RoleGroupDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryLookupBudget;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;

/**
 * 为一次角色查询刷新已关联身份的展示信息，不用于授权、分配或保存。
 * <p>
 * 目录不提供按一批稳定标识查询的接口。只解析当前结果中的引用，共享时间预算， 目录不可用后本次查询余下的引用直接显示缓存，仍保留撤销入口。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class DirectoryDisplayLookup {

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final DirectoryLookupBudget budget = new DirectoryLookupBudget();

	private boolean unavailable;

	/**
	 * 创建单次查询使用的展示信息解析器。
	 * @param identityPlatformDirectory 可信目录
	 */
	DirectoryDisplayLookup(IdentityPlatformDirectory identityPlatformDirectory) {
		this.identityPlatformDirectory = identityPlatformDirectory;
	}

	/**
	 * 按签发者和主体刷新成员名称。
	 * @param cached 持久成员引用
	 * @return 成员展示信息
	 */
	IdentityDTO member(IdentityDTO cached) {
		return resolveDirectoryEntry(cached.issuer(), cached, () -> {
			DirectoryUser user = this.identityPlatformDirectory.getUser(cached.subject());
			return new IdentityDTO(cached.issuer(), cached.subject(), user.username(), user.displayName(),
					cached.audit());
		}, () -> new IdentityDTO(cached.issuer(), cached.subject(), "", "用户已失效", cached.audit()));
	}

	/**
	 * 刷新指定用户和部门的显示名称，失效的引用仍可从配置中移除。
	 * @param issuer 授权目标所属身份源
	 * @param cached 已选目标快照
	 * @return 仅用于回显的用户和部门
	 */
	RoleDataScopeTargetsDTO targets(String issuer, RoleDataScopeTargetsDTO cached) {
		List<DirectoryUser> users = cached.users()
			.stream()
			.map(user -> resolveDirectoryEntry(issuer, user, () -> this.identityPlatformDirectory.getUser(user.id()),
					() -> new DirectoryUser(user.id(), "", user.displayName() + "（已失效）", false)))
			.toList();
		List<DirectoryDepartment> departments = cached.departments()
			.stream()
			.map(dept -> resolveDirectoryEntry(issuer, dept,
					() -> this.identityPlatformDirectory.getDepartment(dept.id()),
					() -> new DirectoryDepartment(dept.id(), null, dept.name() + "（已失效）", dept.path() + "（已失效）",
							false)))
			.toList();
		return new RoleDataScopeTargetsDTO(users, departments);
	}

	/**
	 * 区分临时故障、已删除和不再属于当前身份源的引用。
	 * @param <T> 展示类型
	 * @param issuer 身份源
	 * @param cached 仅供故障降级的快照
	 * @param current 实时读取
	 * @param missing 失效引用
	 * @return 展示结果
	 */
	private <T> T resolveDirectoryEntry(String issuer, T cached, Supplier<T> current, Supplier<T> missing) {
		if (this.unavailable) {
			return cached;
		}
		try {
			this.budget.check();
			return this.identityPlatformDirectory.issuer().equals(issuer) ? current.get() : missing.get();
		}
		catch (IllegalArgumentException exception) {
			return missing.get();
		}
		catch (BusinessException exception) {
			if (exception.status() == 404) {
				return missing.get();
			}
			if (exception.status() != 503) {
				throw exception;
			}
			this.unavailable = true;
			return cached;
		}
	}

	/**
	 * 获取当前群组路径，目录中已删除的绑定明确标记失效。
	 * @param cached 绑定时快照
	 * @return 最新展示数据
	 */
	RoleGroupDTO group(RoleGroupDTO cached) {
		String path = resolveDirectoryEntry(cached.issuer(), cached.path() + "（缓存）",
				() -> this.identityPlatformDirectory.getDepartment(cached.groupId()).path(),
				() -> cached.path() + "（已失效）");
		return new RoleGroupDTO(cached.id(), cached.roleId(), cached.issuer(), cached.groupId(), path, cached.audit());
	}

}
