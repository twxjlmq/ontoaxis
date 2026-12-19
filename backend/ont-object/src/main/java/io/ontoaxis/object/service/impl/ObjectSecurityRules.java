package io.ontoaxis.object.service.impl;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.authorization.AuthorizationDataProvider;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.identity.IdentityPlatformDirectory;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectSecurityConditionDTO;
import io.ontoaxis.object.dto.ObjectSecurityDTO;
import io.ontoaxis.object.dto.ObjectSecurityMaskDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import io.ontoaxis.object.dto.ObjectSecurityRuleDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.security.ObjectApplicationScope;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;

/**
 * 将同一条授权规则编译为数据库条件与内存预览条件。 角色和部门只在规则引用时按执行人解析，在本次计算内复用。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ObjectSecurityRules {

	private static final Set<String> ORDERED = Set.of("INTEGER", "DECIMAL", "DATE", "DATETIME");

	private static final Set<String> OPERATIONS = Set.of("CREATE", "EDIT", "DELETE", "LINK", "UNLINK");

	private static final Set<String> TEMPLATES = Set.of("NAME", "PHONE", "ID_CARD", "CARD", "EMAIL", "FULL", "CUSTOM");

	private final AuthenticatedIdentity actor;

	private final IdentityPlatformDirectory directory;

	private final AuthorizationDataProvider provider;

	private Set<String> roleIds;

	private Set<String> departments;

	private Set<String> descendants;

	ObjectSecurityRules(AuthenticatedIdentity actor, IdentityPlatformDirectory directory,
			AuthorizationDataProvider provider) {
		this.actor = actor;
		this.directory = directory;
		this.provider = provider;
	}

	/** 数据归属使用业务属性，不根据同步任务创建人推定。 */
	boolean applies(String kind, String subject, String account) {
		var machine = ObjectApplicationScope.current();
		if (machine != null)
			return "APPLICATION".equals(kind) && subject.equals(machine.clientId()) && actor.subject().equals(account);
		return switch (kind) {
			case "USER" -> subject.equals(actor.subject());
			case "APPLICATION" -> false;
			case "ROLE" -> {
				if (roleIds == null)
					roleIds = provider.effectiveRoleIds(actor);
				yield roleIds.contains(subject);
			}
			case "DEPARTMENT" -> departments(false).contains(subject);
			default -> throw invalid();
		};
	}

	private Set<String> departments(boolean expand) {
		if (!actor.issuer().equals(directory.issuer()))
			return Set.of();
		if (departments == null)
			departments = directory.findUserDepartmentIds(actor.subject());
		if (!expand || departments.isEmpty())
			return departments;
		if (descendants == null)
			descendants = directory.findDepartmentAndDescendantIds(departments);
		return descendants;
	}

	/** 校验所有授权，不能忽略不认识的规则、字段或比较参数。 */
	static void validate(ObjectSecurityDTO policy, ObjectTypeDefinitionDTO type) {
		var fields = fields(type);
		var masks = new HashSet<String>();
		var names = new HashSet<String>();
		int comparisons = 0;
		for (var mask : policy.masks()) {
			if (!fields.containsKey(mask.property()) || !masks.add(mask.property()) || !TEMPLATES.contains(mask.kind())
					|| mask.symbol().codePointCount(0, mask.symbol().length()) != 1 || mask.symbol().isBlank()
					|| mask.symbol().codePoints().anyMatch(Character::isISOControl) || mask.prefix() < 0
					|| mask.suffix() < 0 || mask.prefix() > 32 || mask.suffix() > 32)
				throw invalid();
		}
		for (var rule : policy.rules()) {
			if (rule.name().isBlank() || !names.add(rule.name().strip()) || rule.subject().isBlank()
					|| !Set.of("USER", "ROLE", "DEPARTMENT", "APPLICATION").contains(rule.subjectKind())
					|| "ROLE".equals(rule.subjectKind())
							&& !UuidIdentifier.normalize(rule.subject()).equals(rule.subject())
					|| !fields.keySet().containsAll(rule.plain()) || !masks.containsAll(rule.masked())
					|| rule.plain().stream().anyMatch(rule.masked()::contains)
					|| !Set.of("ALL", "ANY").contains(rule.match()))
				throw invalid();
			if ("APPLICATION".equals(rule.subjectKind()) && !rule.operations().isEmpty())
				throw new BusinessException(422, "OBJECT_SECURITY_INVALID", "应用只能配置读取权限");
			if (!rule.operations().contains("CREATE") && rule.editable().stream().anyMatch(type.identity()::contains))
				throw new BusinessException(422, "OBJECT_SECURITY_INVALID", "主键只能在创建时填写，请移除主键的可写授权或选择创建操作");
			if (!OPERATIONS.containsAll(rule.operations())
					|| new HashSet<>(rule.operations()).size() != rule.operations().size()
					|| new HashSet<>(rule.editable()).size() != rule.editable().size()
					|| !rule.plain().containsAll(rule.editable())
					|| rule.editable().stream().anyMatch(code -> !"ACTION".equals(fields.get(code).source()))
					|| (!rule.editable().isEmpty() && rule.operations().stream().allMatch("DELETE"::equals)))
				throw new BusinessException(422, "OBJECT_SECURITY_INVALID",
						"请核对写入操作，可编辑属性必须是本规则中由动作维护的明文属性，操作和属性均不能重复");
			for (var group : rule.groups()) {
				if (!Set.of("ALL", "ANY").contains(group.match()) || group.conditions().isEmpty())
					throw invalid();
				for (var item : group.conditions()) {
					var field = fields.get(item.property());
					if (field == null || ++comparisons > 256)
						throw invalid();
					boolean in = "IN".equals(item.operator());
					if ("CONSTANT".equals(item.source())) {
						if (item.values().isEmpty() || !in && item.values().size() != 1
								|| !Set.of("IN", "EQ", "NE", "GT", "GE", "LT", "LE").contains(item.operator())
								|| !Set.of("IN", "EQ", "NE").contains(item.operator())
										&& !ORDERED.contains(field.type()))
							throw invalid();
						item.values().forEach(value -> PropertyValues.normalize(field, value));
					}
					else if (!item.values().isEmpty() || !"STRING".equals(field.type())
							|| !("USER".equals(item.source()) && "EQ".equals(item.operator())
									|| Set.of("DEPARTMENTS", "DESCENDANTS").contains(item.source()) && in))
						throw invalid();
				}
			}
		}
	}

	private static Map<String, ObjectPropertyDTO> fields(ObjectTypeDefinitionDTO type) {
		Map<String, ObjectPropertyDTO> fields = new HashMap<>();
		for (var property : type.properties())
			if (!"HIDDEN".equals(property.display()))
				fields.put(property.code(), property);
		return fields;
	}

	/** 每个规则单独计算，查询属性必须在所有适用规则中都获得明文权限。 */
	ObjectSecurityPlanDTO compile(ObjectSecurityDTO policy, ObjectTypeDefinitionDTO type,
			Map<String, String> applications) {
		var fields = fields(type);
		var readable = new LinkedHashSet<String>();
		var searchable = new LinkedHashSet<>(fields.keySet());
		Map<String, ObjectSecurityMaskDTO> masks = new HashMap<>();
		for (var mask : policy.masks())
			masks.put(mask.property(), mask);
		List<ObjectSecurityRuleDTO> rules = new ArrayList<>();
		List<Condition> conditions = new ArrayList<>();
		List<Predicate<Map<String, String>>> tests = new ArrayList<>();
		for (var rule : policy.rules()) {
			if (!applies(rule.subjectKind(), rule.subject(), applications.get(rule.subject())))
				continue;
			var groups = rule.groups()
				.stream()
				.map(group -> combine(group.match(),
						group.conditions().stream().map(c -> compare(fields.get(c.property()), c)).toList()))
				.toList();
			var compiled = combine(rule.match(), groups);
			rules.add(rule);
			conditions.add(compiled.sql());
			tests.add(compiled.test());
			readable.addAll(rule.plain());
			readable.addAll(rule.masked());
			searchable.retainAll(rule.plain());
		}
		readable.retainAll(fields.keySet());
		if (rules.isEmpty())
			searchable.clear();
		return new ObjectSecurityPlanDTO(true, rules.isEmpty() ? DSL.falseCondition() : DSL.or(conditions),
				List.copyOf(conditions), List.copyOf(tests), List.copyOf(rules), Map.copyOf(masks),
				Set.copyOf(searchable), Set.copyOf(readable));
	}

	private record Check(Condition sql, Predicate<Map<String, String>> test) {
	}

	private Check combine(String match, List<Check> checks) {
		if (checks.isEmpty())
			return new Check(DSL.trueCondition(), row -> true);
		var sql = checks.stream().map(Check::sql).toList();
		return "ALL".equals(match) ? new Check(DSL.and(sql), row -> checks.stream().allMatch(c -> c.test().test(row)))
				: new Check(DSL.or(sql), row -> checks.stream().anyMatch(c -> c.test().test(row)));
	}

	private Check compare(ObjectPropertyDTO property, ObjectSecurityConditionDTO item) {
		var key = property.code();
		var field = DSL.field("jsonb_extract_path_text(properties, {0})", String.class, DSL.val(key));
		Set<String> values = switch (item.source()) {
			case "USER" -> Set.of(actor.subject());
			case "DEPARTMENTS", "DESCENDANTS" -> departments("DESCENDANTS".equals(item.source()));
			case "CONSTANT" -> new LinkedHashSet<>(
					item.values().stream().map(value -> PropertyValues.normalize(property, value)).toList());
			default -> throw invalid();
		};
		if (values.isEmpty())
			return new Check(DSL.falseCondition(), row -> false);
		if ("IN".equals(item.operator()) || "EQ".equals(item.operator()))
			return new Check(DSL.condition("{0} = any({1})", field, DSL.val(values.toArray(String[]::new))),
					row -> row.get(key) != null && values.contains(row.get(key)));
		String expected = values.iterator().next();
		if ("NE".equals(item.operator()))
			return new Check(field.ne(expected), row -> row.get(key) != null && !expected.equals(row.get(key)));
		return switch (property.type()) {
			case "INTEGER", "DECIMAL" ->
				ordered(key, field.cast(BigDecimal.class), new BigDecimal(expected), BigDecimal::new, item.operator());
			case "DATETIME" -> ordered(key, DSL.field("""
					(extract(epoch from cast(split_part(rtrim({0},'Z'),'.',1) as timestamp))
					                    + cast('0.' || split_part(rtrim({0},'Z'),'.',2) as numeric))
					               """, BigDecimal.class, field), instant(expected), ObjectSecurityRules::instant,
					item.operator());
			case "DATE" -> ordered(key, field.cast(java.time.LocalDate.class), java.time.LocalDate.parse(expected),
					java.time.LocalDate::parse, item.operator());
			default -> throw invalid();
		};
	}

	/** 时区按 UTC 统一，整秒和小数分别计算，避免数据库时间戳的微秒舍入导致纳秒边界错误授权。 */
	private static BigDecimal instant(String value) {
		var timestamp = OffsetDateTime.parse(value.endsWith("Z") ? value : value + "Z");
		return BigDecimal.valueOf(timestamp.toEpochSecond()).add(BigDecimal.valueOf(timestamp.getNano(), 9));
	}

	private <T extends Comparable<? super T>> Check ordered(String key, Field<T> field, T value,
			java.util.function.Function<String, T> parse, String op) {
		var sql = switch (op) {
			case "GT" -> field.gt(value);
			case "GE" -> field.ge(value);
			case "LT" -> field.lt(value);
			case "LE" -> field.le(value);
			default -> throw invalid();
		};
		return new Check(sql, row -> {
			String raw = row.get(key);
			if (raw == null)
				return false;
			int cmp = parse.apply(raw).compareTo(value);
			return switch (op) {
				case "GT" -> cmp > 0;
				case "GE" -> cmp >= 0;
				case "LT" -> cmp < 0;
				case "LE" -> cmp <= 0;
				default -> false;
			};
		});
	}

	private static BusinessException invalid() {
		return new BusinessException(422, "OBJECT_SECURITY_INVALID", "请核对规则名称、属性、条件及脱敏模板，同一属性不能同时选择明文和脱敏");
	}

}
