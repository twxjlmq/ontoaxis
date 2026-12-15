package io.ontoaxis.basic.dto;

import java.util.List;

import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;

/**
 * 身份目录详情与本地访问状态。
 *
 * @param issuer 签发者
 * @param user 用户
 * @param departments 直属群组
 * @param grants 有效角色来源
 * @param suspended 本地已暂停
 * @param version 本地访问版本
 * @author 乌草坡
 * @since 0.1.0
 */
public record DirectoryDetailDTO(String issuer, DirectoryUser user, List<DirectoryDepartment> departments,
		List<RoleGrantDTO> grants, boolean suspended, long version) {

}
