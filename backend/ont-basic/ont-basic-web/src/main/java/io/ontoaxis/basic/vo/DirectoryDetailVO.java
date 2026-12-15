package io.ontoaxis.basic.vo;

import java.util.List;

import io.ontoaxis.core.security.identity.DirectoryDepartment;
import io.ontoaxis.core.security.identity.DirectoryUser;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 身份详情。
 *
 * @param issuer 签发者
 * @param user 实时身份
 * @param departments 直属群组
 * @param grants 有效授予来源
 * @param suspended 已暂停本地访问
 * @param version 本地访问版本
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "身份详情")
public record DirectoryDetailVO(@Schema(description = "签发者", requiredMode = Schema.RequiredMode.REQUIRED) String issuer,
		@Schema(description = "实时身份", requiredMode = Schema.RequiredMode.REQUIRED) DirectoryUser user,
		@Schema(description = "直属群组",
				requiredMode = Schema.RequiredMode.REQUIRED) List<DirectoryDepartment> departments,
		@Schema(description = "有效授予来源", requiredMode = Schema.RequiredMode.REQUIRED) List<DirectoryGrantVO> grants,
		@Schema(description = "已暂停本地访问", requiredMode = Schema.RequiredMode.REQUIRED) boolean suspended,
		@Schema(description = "本地访问版本", requiredMode = Schema.RequiredMode.REQUIRED) long version) {

}
