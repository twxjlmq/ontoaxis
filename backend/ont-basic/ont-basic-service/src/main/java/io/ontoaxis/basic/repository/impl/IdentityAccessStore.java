package io.ontoaxis.basic.repository.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import io.ontoaxis.basic.dto.DataChangeMetadataDTO;
import io.ontoaxis.basic.dto.RoleDTO;
import io.ontoaxis.basic.dto.RoleGroupDTO;
import io.ontoaxis.basic.dto.WriteMetadataDTO;
import io.ontoaxis.basic.entity.SysIdentity;
import io.ontoaxis.basic.entity.SysRoleGroup;
import io.ontoaxis.basic.event.SystemAuditEvents;
import io.ontoaxis.basic.repository.IdentityMappingRepository;
import io.ontoaxis.basic.repository.RoleGroupRepository;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.DirectoryDepartment;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Repository;

/**
 * 保存本地身份访问状态、偏好与群组映射，对授权变更发布白名单审计事实。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class IdentityAccessStore {

	private final Optional<RoleGroupRepository> roleGroupRepository;

	private final Optional<IdentityMappingRepository> identityMappingRepository;

	private final ApplicationEventPublisher applicationEventPublisher;

	/**
	 * 注入本地存储及事件发布器。
	 * @param roleGroupRepository 群组映射
	 * @param identityMappingRepository 身份存储
	 * @param applicationEventPublisher 变更发布器
	 */
	public IdentityAccessStore(Optional<RoleGroupRepository> roleGroupRepository,
			Optional<IdentityMappingRepository> identityMappingRepository,
			ApplicationEventPublisher applicationEventPublisher) {
		this.roleGroupRepository = roleGroupRepository;
		this.identityMappingRepository = identityMappingRepository;
		this.applicationEventPublisher = applicationEventPublisher;
	}

	/**
	 * 按可信身份读取本地状态。
	 * @param issuer 签发者
	 * @param subject 主体
	 * @return 已经落库的身份
	 */
	public Optional<SysIdentity> findIdentity(String issuer, String subject) {
		return this.identityMappingRepository.flatMap(repository -> repository.findByIssuerAndSubject(issuer, subject));
	}

	/**
	 * 保存当前用户的时区。
	 * @param identity 当前用户
	 * @param timeZone 时区
	 */
	public void saveTimeZone(AuthenticatedIdentity identity, String timeZone) {
		this.identityMappingRepository.orElseThrow(IdentityAccessStore::unavailable)
			.updateTimeZone(identity.issuer(), identity.subject(), timeZone, RecordAuditUtils.actorId(identity),
					identity.recordName());
	}

	/**
	 * 原子切换访问状态，冲突时不写入成功审计。
	 * @param target 目标身份
	 * @param suspended 是否暂停
	 * @param version 期望版本
	 * @param metadata 操作来源
	 */
	public void changeAccess(AuthenticatedIdentity target, boolean suspended, long version, WriteMetadataDTO metadata) {
		if (this.identityMappingRepository.orElseThrow(IdentityAccessStore::unavailable)
			.updateAccess(target.issuer(), target.subject(), suspended, version,
					RecordAuditUtils.actorId(metadata.actor()), metadata.actor().recordName()) != 1) {
			throw new BusinessException(409, "VERSION_CONFLICT", "访问状态已变更，请刷新后重试");
		}
		SysIdentity identity = findIdentity(target.issuer(), target.subject()).orElseThrow();
		SystemAuditEvents.publish(this.applicationEventPublisher, SysIdentity.class, !suspended, suspended,
				new DataChangeMetadataDTO("IDENTITY", identity.getId(),
						suspended ? "ACCESS_SUSPENDED" : "ACCESS_RESTORED", metadata.actor(), target, version + 1,
						Map.of()));
	}

	/**
	 * 查询绑定及展示快照。
	 * @param roleId 目标角色
	 * @return 所有直属群组映射
	 */
	public List<RoleGroupDTO> findGroups(String roleId) {
		return this.roleGroupRepository.orElseThrow(IdentityAccessStore::unavailable)
			.findByRoleIdOrderByGroupPathAsc(roleId)
			.stream()
			.map(IdentityAccessStore::toDTO)
			.toList();
	}

	/**
	 * 保存已核验的群组关联。
	 * @param role 已锁定角色
	 * @param issuer 可信签发者
	 * @param group 实时群组
	 * @param metadata 操作来源
	 */
	public void bind(RoleDTO role, String issuer, DirectoryDepartment group, WriteMetadataDTO metadata) {
		SysRoleGroup link = new SysRoleGroup();
		link.setRoleId(role.id());
		link.setIssuer(issuer);
		link.setGroupId(group.id());
		link.setGroupPath(group.path());
		RecordAuditUtils.created(link, metadata.actor());
		SysRoleGroup saved = this.roleGroupRepository.orElseThrow(IdentityAccessStore::unavailable).save(link);
		SystemAuditEvents.publish(this.applicationEventPublisher, SysRoleGroup.class, null, toDTO(saved),
				new DataChangeMetadataDTO("ROLE", role.id(), "ROLE_GROUP_BOUND", metadata.actor(), null, role.version(),
						Map.of()));
	}

	/**
	 * 按角色和绑定标识解除映射，已失效的群组也可清理。
	 * @param role 已锁定角色
	 * @param id 绑定标识
	 * @param metadata 操作来源
	 */
	public void unbind(RoleDTO role, String id, WriteMetadataDTO metadata) {
		RoleGroupRepository repository = this.roleGroupRepository.orElseThrow(IdentityAccessStore::unavailable);
		SysRoleGroup link = repository.findById(id)
			.filter(item -> role.id().equals(item.getRoleId()))
			.orElseThrow(() -> new BusinessException(404, "NOT_FOUND", "角色群组映射不存在"));
		repository.delete(link);
		SystemAuditEvents.publish(this.applicationEventPublisher, SysRoleGroup.class, toDTO(link), null,
				new DataChangeMetadataDTO("ROLE", role.id(), "ROLE_GROUP_UNBOUND", metadata.actor(), null,
						role.version(), Map.of()));
	}

	/**
	 * 创建只读映射快照。
	 * @param link 绑定实体
	 * @return 绑定信息
	 */
	private static RoleGroupDTO toDTO(SysRoleGroup link) {
		return new RoleGroupDTO(link.getId(), link.getRoleId(), link.getIssuer(), link.getGroupId(),
				link.getGroupPath(), RecordAuditDTO.from(link));
	}

	/**
	 * 缺少业务数据库时拒绝变更。
	 * @return 配置错误
	 */
	private static BusinessException unavailable() {
		return new BusinessException(403, "DATABASE_REQUIRED", "管理功能需要业务数据库");
	}

	/**
	 * 更新已同步身份的站内消息偏好。
	 * @param identity 当前身份
	 * @param roles 接收角色变动
	 * @param tokens 接收个人令牌变动
	 * @param automation 接收自动化通知，为空时保留原值
	 */
	public void updateNotificationPreferences(AuthenticatedIdentity identity, boolean roles, boolean tokens,
			Boolean automation) {
		this.identityMappingRepository.orElseThrow(IdentityAccessStore::unavailable)
			.updateNotificationPreferences(identity.issuer(), identity.subject(), roles, tokens, automation,
					RecordAuditUtils.actorId(identity), identity.recordName());
	}

}
