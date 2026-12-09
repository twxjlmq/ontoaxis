package io.ontoaxis.system.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import io.ontoaxis.platform.dto.DataChangeMetadataDTO;
import io.ontoaxis.platform.event.DataChangePublisher;
import io.ontoaxis.platform.service.impl.AbstractCrudService;
import io.ontoaxis.platform.web.AccessPage;
import io.ontoaxis.platform.web.BusinessException;
import io.ontoaxis.platform.web.PageRequest;
import io.ontoaxis.system.dto.WriteMetadataDTO;
import io.ontoaxis.system.model.RoleModel;
import io.ontoaxis.system.repository.RolePermissionRepository;
import io.ontoaxis.system.repository.RoleRepository;
import io.ontoaxis.system.repository.SubjectRoleRepository;
import io.ontoaxis.system.service.RoleManagementService;

import org.springframework.transaction.annotation.Transactional;

/**
 * 管理角色定义，协调删除引用检查、版本更新及提交后变更通知。
 * <p>
 * 功能及调用者授权由HTTP入口拦截处理，由通用模板发布变更事实。
 * </p>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public class DefaultRoleManagementService extends AbstractCrudService<RoleModel> implements RoleManagementService {

	private final RoleRepository roleRepository;

	private final RolePermissionRepository rolePermissionRepository;

	private final SubjectRoleRepository subjectRoleRepository;

	/**
	 * 装配此服务的明确协作者。
	 * @param roleRepository 角色定义持久化
	 * @param rolePermissionRepository 角色权限关联
	 * @param subjectRoleRepository 身份角色关联
	 * @param dataChangePublisher 通用变更通知
	 */
	public DefaultRoleManagementService(RoleRepository roleRepository,
			RolePermissionRepository rolePermissionRepository, SubjectRoleRepository subjectRoleRepository,
			DataChangePublisher dataChangePublisher) {
		super(dataChangePublisher);
		this.roleRepository = roleRepository;
		this.rolePermissionRepository = rolePermissionRepository;
		this.subjectRoleRepository = subjectRoleRepository;
	}

	/**
	 * 执行角色分页查询用例。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param pageSize 每页数量，一至一百
	 * @return 匹配角色的分页结果，包含总数与当前页
	 */
	@Override
	public AccessPage<RoleModel> findRoles(String q, int page, int pageSize) {
		validatePagination(q, page, pageSize);
		return this.roleRepository.findRoles(q, page, pageSize);
	}

	/**
	 * 执行角色创建用例。
	 * @param code 可选稳定编码，缺省或空白时自动生成
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 新建角色的完整快照
	 */
	@Override
	@Transactional
	public RoleModel createRole(String code, String name, boolean enabled, WriteMetadataDTO metadata) {
		validateRoleName(name);
		String roleCode = resolveRoleCode(code);
		return insert(() -> this.roleRepository.insertRole(roleCode, name, enabled),
				created -> changeMetadata("ROLE_CREATED", created, metadata));
	}

	/**
	 * 校验可选编码，为未填写编码的角色生成稳定业务编码；数据库唯一约束继续兜底。
	 * @param code 用户提交的可选角色编码
	 * @return 不超过六十四位、符合格式约束的角色编码
	 */
	private String resolveRoleCode(String code) {
		if (code != null && code.length() > 64) {
			invalidInput("角色编码最多64位");
		}
		if (code == null || code.isBlank()) {
			return "role_" + UUID.randomUUID().toString().replace("-", "");
		}
		if (!code.matches("[a-z][a-z0-9_-]{0,63}")) {
			invalidInput("角色编码须以小写字母开头，仅含小写字母、数字、下划线或短横线");
		}
		return code;
	}

	/**
	 * 执行角色更新用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param name 角色显示名称，不超过一百二十八字
	 * @param enabled 角色启用状态
	 * @param version 客户端读取的预期角色版本
	 * @param metadata 服务端审计身份及目标版本前置条件
	 * @return 通过版本及内置保护校验的当前角色
	 */
	@Override
	@Transactional
	public RoleModel updateRole(String roleId, String name, boolean enabled, long version, WriteMetadataDTO metadata) {
		RoleModel before = this.roleRepository.getRoleByIdForUpdate(roleId);
		metadata.verifyVersion(before.version());
		getEditableRole(roleId, version, true);
		validateRoleName(name);
		return update(before, () -> {
			this.roleRepository.updateRole(roleId, name, enabled, version);
			return this.roleRepository.getRoleById(roleId);
		}, after -> changeMetadata("ROLE_UPDATED", after, metadata));
	}

	/**
	 * 执行角色删除用例。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param metadata 服务端审计身份及目标版本前置条件
	 */
	@Override
	@Transactional
	public void deleteRole(String roleId, WriteMetadataDTO metadata) {
		metadata.verifyVersion(this.roleRepository.getRoleByIdForUpdate(roleId).version());
		RoleModel role = this.roleRepository.getRoleById(roleId);
		if (role.builtin()) {
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能删除");
		}

		if (!this.subjectRoleRepository.findRoleMembers(roleId).isEmpty()) {
			throw new BusinessException(409, "ROLE_HAS_MEMBERS", "请先撤销角色成员");
		}
		DataChangeMetadataDTO change = changeMetadata("ROLE_DELETED", role, metadata);
		delete(role, () -> {
			this.rolePermissionRepository.replaceRolePermissions(roleId, Set.of());
			this.roleRepository.deleteRole(roleId);
		}, change);

	}

	/**
	 * 采集角色操作关联事实，不记录审计或指定消费者。
	 * @param operation 业务动作
	 * @param role 角色快照
	 * @param metadata 可信操作者
	 * @return 变更元数据
	 */
	private DataChangeMetadataDTO changeMetadata(String operation, RoleModel role, WriteMetadataDTO metadata) {
		return new DataChangeMetadataDTO("ROLE", role.id(), operation, metadata.actor(), null, role.version(), Map
			.of("permissionCodes", List.copyOf(this.rolePermissionRepository.findRolePermissionCodes(role.id()))));
	}

	/**
	 * 限制搜索长度、分页大小及偏移范围。
	 * @param q 按编码或名称匹配的搜索词
	 * @param page 从一开始的页码
	 * @param size 每页数量，一至一百
	 */
	private void validatePagination(String q, int page, int size) {
		if (q == null || q.length() > 128 || page < 1 || page > PageRequest.MAX_PAGE || size < 1
				|| size > PageRequest.MAX_PAGE_SIZE) {
			invalidInput("分页或搜索条件不合法");
		}
	}

	/**
	 * 校验角色当前版本以及内置角色保护。
	 * @param roleId UUID格式的角色独立字符串标识
	 * @param version 客户端读取的预期角色版本
	 * @param protect 是否拒绝修改内置角色
	 * @return 操作后的角色快照；幂等无变化时返回原角色
	 */
	private RoleModel getEditableRole(String roleId, long version, boolean protect) {
		RoleModel role = this.roleRepository.getRoleById(roleId);
		if (role.version() != version) {
			throw new BusinessException(409, "VERSION_CONFLICT", "角色已被修改，请刷新");
		}
		if (protect && role.builtin()) {
			throw new BusinessException(403, "BUILTIN_ROLE", "内置角色不能修改");
		}
		return role;
	}

	/**
	 * 验证角色展示名称的长度及非空约束。
	 * @param name 角色显示名称，不超过一百二十八字
	 */
	private void validateRoleName(String name) {
		if (name == null || name.isBlank() || name.length() > 128) {
			invalidInput("请输入不超过128字的名称");
		}
	}

	/**
	 * 以统一输入错误拒绝非法命令。
	 * @param message 面向用户的输入错误说明
	 */
	private void invalidInput(String message) {
		throw new BusinessException(400, "INVALID_INPUT", message);
	}

}
