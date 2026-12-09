package io.ontoaxis.system.model;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.platform.dto.RoleDataScopeDTO;
import io.ontoaxis.platform.dto.RoleDataScopeTargetsDTO;

/**
 * 提供角色范围配置及已采集目标的不可变聚合快照，供变更消费者使用。
 *
 * @param scope 范围定义和版本
 * @param targets 已核实的用户和部门目标
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleDataScopeModel(RoleDataScopeDTO scope, RoleDataScopeTargetsDTO targets) implements Auditable {
}
