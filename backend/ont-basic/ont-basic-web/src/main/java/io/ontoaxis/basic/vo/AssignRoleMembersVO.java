package io.ontoaxis.basic.vo;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import io.ontoaxis.core.exception.BusinessException;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 同一身份源内的角色成员分配请求，兼容原有单人请求。
 *
 * @param issuer 所选用户的可信签发者
 * @param subjects 所选用户的稳定主体标识
 * @param subject 旧版单人请求的稳定主体标识
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "分配角色成员，subjects 和旧版 subject 必须且只能提供一个。")
public record AssignRoleMembersVO(
		@Schema(description = "所选用户的可信签发者",
				requiredMode = Schema.RequiredMode.REQUIRED) @NotBlank @Size(max = 512) String issuer,
		@Schema(description = "所选用户的稳定主体标识") @Size(min = 1, max = 100) List<@NotBlank @Size(max = 255) String> subjects,
		@Schema(description = "兼容旧版单人请求", deprecated = true) @Size(max = 255) String subject) {

	/**
	 * 将单人与多人请求统一为一个待核验的列表。
	 * @return 用户主体标识
	 */
	public List<String> selectedSubjects() {
		if ((subjects == null) == (subject == null)) {
			throw new BusinessException(400, "INVALID_INPUT", "请使用一种方式指定角色成员");
		}
		return subjects == null ? List.of(subject) : subjects;
	}

}
