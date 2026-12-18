package io.ontoaxis.basic.dto;

import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.core.dto.RoleDataScopeDTO;
import io.ontoaxis.core.dto.RoleDataScopeTargetsDTO;

/**
 * 提供角色范围配置及已采集目标的不可变聚合快照，供配置管理和变更消费者使用。
 *
 * @param scope 范围定义和版本
 * @param targets 已核实的用户和部门目标
 * @param audit 持久化的范围审计信息，缺省范围为空
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleDataScopeSnapshotDTO(RoleDataScopeDTO scope, RoleDataScopeTargetsDTO targets, RecordAuditDTO audit) {
}
