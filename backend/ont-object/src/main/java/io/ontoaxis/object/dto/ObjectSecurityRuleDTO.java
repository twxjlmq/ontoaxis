package io.ontoaxis.object.dto;

import java.util.List;

/**
 * 单主体的行范围、属性展示及允许执行的写操作。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSecurityRuleDTO(String name, String subjectKind, String subject, String subjectName, String match,
		List<ObjectSecurityGroupDTO> groups, List<String> plain, List<String> masked, List<String> operations,
		List<String> editable) {
	/** 历史策略缺少写入配置时保持只读。 */
	public ObjectSecurityRuleDTO {
		operations = operations == null ? List.of() : List.copyOf(operations);
		editable = editable == null ? List.of() : List.copyOf(editable);
	}

	/** 只读规则无需提供写入配置。 */
	public ObjectSecurityRuleDTO(String name, String subjectKind, String subject, String subjectName, String match,
			List<ObjectSecurityGroupDTO> groups, List<String> plain, List<String> masked) {
		this(name, subjectKind, subject, subjectName, match, groups, plain, masked, List.of(), List.of());
	}
}
