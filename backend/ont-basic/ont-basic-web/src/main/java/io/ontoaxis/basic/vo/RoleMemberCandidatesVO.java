package io.ontoaxis.basic.vo;

import java.util.List;

import io.ontoaxis.core.security.identity.DirectoryUser;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 角色成员选择使用的实时目录页。
 *
 * @param issuer 可信签发者
 * @param users 当前页用户
 * @param hasMore 是否还有下一页
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "角色成员候选及所属身份源")
public record RoleMemberCandidatesVO(
		@Schema(description = "可信签发者", requiredMode = Schema.RequiredMode.REQUIRED) String issuer,
		@Schema(description = "当前页用户", requiredMode = Schema.RequiredMode.REQUIRED) List<DirectoryUser> users,
		@Schema(description = "是否还有下一页", requiredMode = Schema.RequiredMode.REQUIRED) boolean hasMore) {
}
