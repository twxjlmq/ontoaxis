package io.ontoaxis.object.vo;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import io.ontoaxis.object.dto.ObjectSecurityRuleDTO;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 单主体对象访问策略。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Schema(description = "单主体对象访问策略")
public record ObjectSecurityRuleVO(
		@NotNull @Size(max = 50) @Schema(description = "规则名称", requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@NotNull @Size(max = 16) @Schema(description = "授权主体类型",
				requiredMode = Schema.RequiredMode.REQUIRED) String subjectKind,
		@NotNull @Size(max = 255) @Schema(description = "用户、角色或部门的稳定 ID，应用使用客户端标识",
				requiredMode = Schema.RequiredMode.REQUIRED) String subject,
		@NotNull @Size(max = 128) @Schema(description = "主体展示名不参与授权",
				requiredMode = Schema.RequiredMode.REQUIRED) String subjectName,
		@NotNull @Size(max = 4) @Schema(description = "组间全部或任一",
				requiredMode = Schema.RequiredMode.REQUIRED) String match,
		@NotNull @Size(max = 8) @Schema(description = "条件组为空表示所有行",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@Valid @NotNull ObjectSecurityGroupVO> groups,
		@NotNull @Size(max = 500) @Schema(description = "明文属性",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 256) String> plain,
		@NotNull @Size(max = 500) @Schema(description = "脱敏属性",
				requiredMode = Schema.RequiredMode.REQUIRED) List<@NotBlank @Size(max = 256) String> masked,
		@Size(max = 5) @Schema(description = "允许执行的操作，可选 CREATE、EDIT、DELETE、LINK、UNLINK，缺省只读") List<@NotBlank @Size(
				max = 6) String> operations,
		@Size(max = 500) @Schema(description = "允许写入的明文属性，缺省为空") List<@NotBlank @Size(max = 256) String> editable) {

	/** 转换为策略校验输入。 */
	public ObjectSecurityRuleDTO toDTO() {
		return new ObjectSecurityRuleDTO(name, subjectKind, subject, subjectName, match,
				groups.stream().map(ObjectSecurityGroupVO::toDTO).toList(), plain, masked, operations, editable);
	}

	/** 拒绝未声明的策略参数，防止提交条件被忽略。 */
	@JsonAnySetter
	void rejectUnknownField(String key, Object value) {
		throw new IllegalArgumentException("策略含有未声明的字段");
	}

	/** 返回策略视图。 */
	public static ObjectSecurityRuleVO from(ObjectSecurityRuleDTO v) {
		return new ObjectSecurityRuleVO(v.name(), v.subjectKind(), v.subject(), v.subjectName(), v.match(),
				v.groups().stream().map(ObjectSecurityGroupVO::from).toList(), v.plain(), v.masked(), v.operations(),
				v.editable());
	}
}
