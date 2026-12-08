package io.ontoaxis.platform.dto;

import java.util.List;

import io.ontoaxis.platform.security.identity.DirectoryDepartment;
import io.ontoaxis.platform.security.identity.DirectoryUser;

/**
 * 保存经身份平台核实的自定义目标及其配置时显示快照，不作为实时目录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record RoleDataScopeTargetsDTO(List<DirectoryUser> users, List<DirectoryDepartment> departments) {
	public RoleDataScopeTargetsDTO {
		users = List.copyOf(users);
		departments = List.copyOf(departments);
	}
}
