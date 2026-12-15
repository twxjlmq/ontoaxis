package io.ontoaxis.access.dto;

import java.util.Set;

/**
 * 已核实的机器应用输入。
 *
 * @param name 名称
 * @param clientId 客户端标识
 * @param subject 服务账号标识
 * @param ownerSubject 负责人标识
 * @param ownerName 负责人名称
 * @param purpose 用途
 * @param roleId 普通角色标识
 * @param scopes 访问范围
 * @param version 编辑时的版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record MachineApplicationDTO(String name, String clientId, String subject, String ownerSubject, String ownerName,
		String purpose, String roleId, Set<String> scopes, Long version) {

}
