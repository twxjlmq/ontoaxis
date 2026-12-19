package io.ontoaxis.object.dto;

import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.stream.Collectors;
import io.ontoaxis.core.exception.BusinessException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import org.jooq.Condition;

/**
 * 当前主体的对象授权计划。每条规则的行条件与属性权限始终配对。 只允许用本次查询所命中的规则投影，不能把另一行的明文授权合并进来。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record ObjectSecurityPlanDTO(boolean protectedType, Condition rows, List<Condition> conditions,
		List<Predicate<Map<String, String>>> tests, List<ObjectSecurityRuleDTO> rules,
		Map<String, ObjectSecurityMaskDTO> masks, Set<String> searchable, Set<String> readable) {

	/**
	 * @return 主体可能执行的操作，仅供展示，不用于批准具体写入
	 */
	public Set<String> operations() {
		return rules.stream().flatMap(rule -> rule.operations().stream()).collect(Collectors.toUnmodifiableSet());
	}

	/**
	 * @return 主体可能写入的属性，仍需逐行、逐操作核验
	 */
	public Set<String> editable() {
		return rules.stream()
			.flatMap(rule -> rule.editable().stream())
			.filter(readable::contains)
			.collect(Collectors.toUnmodifiableSet());
	}

	/**
	 * 必须由同一条规则覆盖操作及其前后行，只有符合条件的规则可贡献本次写授权。
	 * @param effect 创建、编辑、删除、建立或解除关联
	 * @param before 完整的原始属性，创建时忽略
	 * @param after 完整的变更后属性，删除时忽略
	 * @param fields 此次请求实际写入的属性，未改动端点属性时为空集合
	 */
	public void requireWrite(String effect, Map<String, String> before, Map<String, String> after, Set<String> fields) {
		if (!protectedType)
			return;
		if (effect == null || fields == null || (before == null && !"CREATE".equals(effect))
				|| (after == null && !"DELETE".equals(effect)))
			throw denied();
		var pending = new HashSet<>(fields);
		for (int i = 0; i < rules.size(); i++) {
			var rule = rules.get(i);
			var test = tests.get(i);
			if (!rule.operations().contains(effect) || (!"CREATE".equals(effect) && !test.test(before))
					|| (!"DELETE".equals(effect) && !test.test(after)))
				continue;
			for (String code : rule.editable())
				if (readable.contains(code) && rule.plain().contains(code))
					pending.remove(code);
			if (pending.isEmpty())
				return;
		}
		throw denied();
	}

	private static BusinessException denied() {
		return new BusinessException(403, "OBJECT_WRITE_DENIED", "当前对象或属性不允许执行此操作");
	}

	/**
	 * @return 按该行实际值匹配的规则下标
	 */
	public List<Integer> matches(Map<String, String> raw) {
		return IntStream.range(0, tests.size()).filter(i -> tests.get(i).test(raw)).boxed().toList();
	}

	/**
	 * @return 当前行命中的明文属性与脱敏展示结果
	 */
	public Map<String, String> project(Map<String, String> raw) {
		return project(raw, matches(raw));
	}

	/**
	 * 变更预览只采用前后均命中的规则，防止借假设值提前读取新范围的字段。
	 * @param before 变更前属性
	 * @param after 合并后的属性
	 * @return 可展示的变更结果
	 */
	public Map<String, String> projectChange(Map<String, String> before, Map<String, String> after) {
		if (!protectedType)
			return after;
		var original = new HashSet<>(matches(before));
		return project(after, matches(after).stream().filter(original::contains).toList());
	}

	/**
	 * @param raw 已解析的对象值
	 * @param matched 同一行由数据库实际匹配的规则下标
	 * @return 脱敏后可下发的值，未授权字段不返回
	 */
	public Map<String, String> project(Map<String, String> raw, List<Integer> matched) {
		if (!protectedType)
			return raw;
		Map<String, String> values = new LinkedHashMap<>();
		for (int index : matched) {
			var rule = rules.get(index);
			for (String code : rule.plain())
				if (readable.contains(code) && raw.containsKey(code))
					values.put(code, raw.get(code));
			for (String code : rule.masked())
				if (readable.contains(code) && raw.containsKey(code) && !values.containsKey(code))
					values.put(code, masks.get(code).mask(raw.get(code)));
		}
		return values;
	}
}
