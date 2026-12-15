package io.ontoaxis.basic.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.RoleDataScopeDetailsDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.repository.RoleDataScopeRepository;
import io.ontoaxis.basic.repository.RoleDataScopeTargetRepository;
import io.ontoaxis.basic.repository.RoleRepositoryOperations;
import io.ontoaxis.basic.service.RoleDataScopeService;
import io.ontoaxis.basic.service.RoleDataScopeWriter;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryLookupBudget;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.core.security.policy.DataScopeMode;

import org.springframework.stereotype.Service;

/**
 * 管理角色数据范围；外部目录查验与事务写入分离，防止长时间占用业务事务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultRoleDataScopeService implements RoleDataScopeService {

	private final RoleRepositoryOperations roleRepositoryOperations;

	private final RoleDataScopeRepository roleDataScopeRepository;

	private final RoleDataScopeTargetRepository roleDataScopeTargetRepository;

	private final IdentityPlatformDirectory identityPlatformDirectory;

	private final RoleDataScopeWriter roleDataScopeWriter;

	/**
	 * 创建范围管理用例。
	 * @param roleRepositoryOperations 角色
	 * @param roleDataScopeRepository 范围定义
	 * @param roleDataScopeTargetRepository 目标
	 * @param identityPlatformDirectory 实时目录
	 * @param roleDataScopeWriter 事务写入
	 */
	public DefaultRoleDataScopeService(RoleRepositoryOperations roleRepositoryOperations,
			RoleDataScopeRepository roleDataScopeRepository,
			RoleDataScopeTargetRepository roleDataScopeTargetRepository,
			IdentityPlatformDirectory identityPlatformDirectory, RoleDataScopeWriter roleDataScopeWriter) {
		this.roleRepositoryOperations = roleRepositoryOperations;
		this.roleDataScopeRepository = roleDataScopeRepository;
		this.roleDataScopeTargetRepository = roleDataScopeTargetRepository;
		this.identityPlatformDirectory = identityPlatformDirectory;
		this.roleDataScopeWriter = roleDataScopeWriter;
	}

	@Override
	public RoleDataScopeDetailsDTO getRoleDataScope(String roleId) {
		RoleDTO role = this.roleRepositoryOperations.getRoleById(roleId);

		RoleDataScopeDTO scope = this.roleDataScopeRepository.findByRoleId(roleId)
			.orElse(new RoleDataScopeDTO(roleId, null,
					"system_admin".equals(role.code()) && role.builtin() ? DataScopeMode.ALL : DataScopeMode.SELF, 0));
		RoleDataScopeTargetsDTO targets = this.roleDataScopeTargetRepository.findTargets(roleId);
		if (scope.mode() == DataScopeMode.CUSTOM) {
			targets = new DirectoryDisplayLookup(this.identityPlatformDirectory).targets(scope.issuer(), targets);
		}
		return view(scope, targets, false);
	}

	@Override
	public RoleDataScopeDetailsDTO saveRoleDataScope(String roleId, DataScopeMode mode, List<String> userIds,
			List<String> departmentIds, long version, String issuer, WriteMetadataDTO metadata) {

		if (this.roleRepositoryOperations.getRoleById(roleId).builtin())
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色的数据权限由系统维护");
		if (mode == null || version < 0 || version == Long.MAX_VALUE)
			invalid("数据范围或版本不合法");
		List<String> users = validateIds(userIds), departments = validateIds(departmentIds);
		if (mode != DataScopeMode.CUSTOM && (!users.isEmpty() || !departments.isEmpty()))
			invalid("仅部分可见模式可以指定用户和部门");
		if (mode == DataScopeMode.CUSTOM && users.isEmpty() && departments.isEmpty())
			invalid("部分可见至少选择一个用户或部门");
		RoleDataScopeTargetsDTO targets = new RoleDataScopeTargetsDTO(List.of(), List.of());
		if (mode == DataScopeMode.CUSTOM) {
			if (!issuer.equals(this.identityPlatformDirectory.issuer()))
				throw new BusinessException(503, "IDENTITY_SOURCE_MISMATCH", "目录与配置身份源不一致");
			DirectoryLookupBudget budget = new DirectoryLookupBudget();
			List<DirectoryUser> selectedUsers = new ArrayList<>();
			List<DirectoryDepartment> selectedDepartments = new ArrayList<>();
			for (String userId : users) {
				budget.check();
				DirectoryUser user = this.identityPlatformDirectory.getUser(userId);
				budget.check();
				if (!user.enabled())
					invalid("不能选择已停用的用户");
				selectedUsers.add(user);
			}
			for (String departmentId : departments) {
				budget.check();
				DirectoryDepartment department = this.identityPlatformDirectory.getDepartment(departmentId);
				budget.check();
				selectedDepartments.add(department);
			}
			targets = new RoleDataScopeTargetsDTO(selectedUsers, selectedDepartments);
		}
		RoleDataScopeDTO stored = this.roleDataScopeWriter.save(roleId, issuer, mode, targets, version, metadata);
		return view(stored, targets, false);
	}

	/**
	 * 将受控范围映射为管理视图。
	 * @param scope 范围
	 * @param targets 目标快照
	 * @param editable 是否可编辑
	 * @return 管理视图
	 */
	private RoleDataScopeDetailsDTO view(RoleDataScopeDTO scope, RoleDataScopeTargetsDTO targets, boolean editable) {
		return new RoleDataScopeDetailsDTO(scope.roleId(), scope.mode(),
				targets.users().stream().map(DirectoryUser::id).toList(),
				targets.departments().stream().map(DirectoryDepartment::id).toList(), targets.users(),
				targets.departments(), scope.version(), editable);
	}

	/**
	 * 校验有界稳定ID并去重。
	 * @param ids 输入ID
	 * @return 有序去重ID
	 */
	private List<String> validateIds(List<String> ids) {
		if (ids == null || ids.size() > 100
				|| ids.stream().anyMatch(id -> id == null || id.isBlank() || id.length() > 255))
			invalid("自定义范围每类最多100个有效目标");
		return List.copyOf(new LinkedHashSet<>(ids));
	}

	/**
	 * 拒绝非法范围输入。
	 * @param message 用户可见原因
	 */
	private void invalid(String message) {
		throw new BusinessException(400, "INVALID_DATA_SCOPE", message);
	}

}
