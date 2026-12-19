package io.ontoaxis.object.repository.impl;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import io.ontoaxis.core.dto.RecordAuditDTO;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.object.dto.ObjectEventDTO;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SortField;
import org.jooq.impl.DSL;
import tools.jackson.databind.json.JsonMapper;
import org.springframework.stereotype.Repository;

/**
 * 对已校验归属的对象类型编译 PG 查询，属性名和筛选值均按绑定变量处理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqObjectInstanceRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final List<Field<?>> PROJECTION = List.of(DSL.field("id"), DSL.field("business_key"),
			DSL.field("properties::text", String.class).as("attributes"), DSL.field("version"), DSL.field("run_id"),
			DSL.field("release_no"), DSL.field("deletion_candidate"), DSL.field("creator_id"), DSL.field("creator"),
			DSL.field("create_time", OffsetDateTime.class), DSL.field("updater_id"), DSL.field("updater"),
			DSL.field("update_time", OffsetDateTime.class));

	/**
	 * 无数据库模式下仍允许生成契约。
	 * @param context 可缺省的事务数据库上下文
	 */
	public JooqObjectInstanceRepository(Optional<DSLContext> context) {
		super(context, () -> new BusinessException(503, "INSTANCE_UNAVAILABLE", "对象存储不可用"));
	}

	/**
	 * 元模型来自同一事务内按负责人取到的定义，数据与计数共用查询范围。
	 * @param typeId 对象类型标识
	 * @param query 包含分页及属性条件的查询
	 * @param fields 当前允许展示的属性
	 * @param titleProperty 当前可见的标题属性编码
	 * @return 满足全部条件的对象及总量
	 * @param plan 已授权的实例范围与字段权限
	 */
	public AccessPage<ObjectInstanceDTO> query(String typeId, ObjectQueryDTO query,
			Map<String, ObjectPropertyDTO> fields, String titleProperty, ObjectSecurityPlanDTO plan) {
		var db = requireDslContext();
		var table = DSL.table("ont_object_instance");
		Condition scope = scope(typeId, query, fields).and(plan.rows());
		Field<?> order = query.sort().isEmpty() ? DSL.field("update_time") : typed(fields.get(query.sort()));
		SortField<?> direction = query.descending() ? order.desc() : order.asc();
		long total = db.fetchCount(table, scope);
		var rows = db.select(projection(plan))
			.from(table)
			.where(scope)
			.orderBy(direction.nullsLast(), DSL.field("id").asc())
			.limit(query.pageSize())
			.offset((query.page() - 1) * query.pageSize())
			.fetch(row -> instance(row, fields.keySet(), titleProperty, plan));
		return new AccessPage<>(rows, total);
	}

	/**
	 * @param typeId 当前已授权类型
	 * @param query 已验证的查询
	 * @param fields 可见属性
	 * @param limit 探测上限
	 * @return 有序标识及其版本
	 * @param plan 已授权的实例范围与字段权限
	 */
	public Map<String, Long> members(String typeId, ObjectQueryDTO query, Map<String, ObjectPropertyDTO> fields,
			int limit, ObjectSecurityPlanDTO plan) {
		var id = DSL.field("id", String.class);
		var version = DSL.field("version", Long.class);
		return requireDslContext().select(id, version)
			.from("ont_object_instance")
			.where(scope(typeId, query, fields).and(plan.rows()))
			.orderBy(id)
			.limit(limit)
			.fetchMap(id, version);
	}

	/**
	 * 固定集合只返回当前类型仍可访问的成员。成员全部失效时返回显式空清单。
	 * @param typeId 已授权类型
	 * @param ids 固定成员
	 * @return 保持选择顺序的可用标识
	 * @param plan 已授权的实例范围与字段权限
	 */
	public List<String> visibleMembers(String typeId, List<String> ids, ObjectSecurityPlanDTO plan) {
		var visible = requireDslContext().select(DSL.field("id", java.util.UUID.class))
			.from("ont_object_instance")
			.where(DSL.condition("type_id={0} and deleted_at is null", DSL.val(parseUuid(typeId))))
			.and(plan.rows())
			.and(DSL.field("id", java.util.UUID.class).in(ids.stream().map(this::parseUuid).toList()))
			.fetchSet(0, String.class);
		return ids.stream().filter(visible::contains).toList();
	}

	/**
	 * @param typeId 已授权的对象类型
	 * @param query 规范化后的查询
	 * @param fields 允许使用的属性
	 * @return 数据库直接返回的集合大小，不读取任何对象明细
	 * @param plan 已授权的实例范围与字段权限
	 */
	public long count(String typeId, ObjectQueryDTO query, Map<String, ObjectPropertyDTO> fields,
			ObjectSecurityPlanDTO plan) {
		return requireDslContext().select(DSL.field("count(*)", Long.class))
			.from("ont_object_instance")
			.where(scope(typeId, query, fields).and(plan.rows()))
			.fetchSingle()
			.value1();
	}

	/**
	 * 用列位置分组，避免将绑定的 JSON 属性名重复编译为不同参数。精确值以十进制文本返回。
	 * @param typeId 已授权对象类型
	 * @param query 规范化的集合条件
	 * @param fields 可见属性
	 * @param dimensions 行列属性
	 * @param operator 统计方法
	 * @param metric 已验证的数值属性，计数时为空
	 * @param limit 分组上限及额外的探测行
	 * @return 同一快照下的分组与数值
	 * @param plan 已授权的实例范围与字段权限
	 */
	public List<ObjectBucketDTO> aggregate(String typeId, ObjectQueryDTO query, Map<String, ObjectPropertyDTO> fields,
			List<String> dimensions, ObjectAggregateOperator operator, ObjectPropertyDTO metric, int limit,
			ObjectSecurityPlanDTO plan) {
		var row = DSL.coalesce(propertyTextField(fields.get(dimensions.getFirst())), DSL.inline(""));
		var column = dimensions.size() == 2
				? DSL.coalesce(propertyTextField(fields.get(dimensions.getLast())), DSL.inline("")) : DSL.inline("");
		Field<BigDecimal> number = metric == null ? DSL.inline(BigDecimal.ONE)
				: propertyTextField(metric).cast(BigDecimal.class);
		Field<BigDecimal> value = switch (operator) {
			case COUNT -> DSL.field("count(*)", BigDecimal.class);
			case SUM -> DSL.sum(number);
			case AVG -> DSL.avg(number);
			case MIN -> DSL.min(number);
			case MAX -> DSL.max(number);
		};
		return requireDslContext().select(row, column, value, DSL.field("count(*)", Long.class))
			.from("ont_object_instance")
			.where(scope(typeId, query, fields).and(plan.rows()))
			.groupBy(DSL.inline(1), DSL.inline(2))
			.orderBy(DSL.inline(1), DSL.inline(2))
			.limit(limit)
			.fetch(item -> new ObjectBucketDTO(
					dimensions.size() == 2 ? List.of(item.value1(), item.value2()) : List.of(item.value1()),
					item.value3() == null ? "" : item.value3().stripTrailingZeros().toPlainString(), item.value4()));
	}

	/**
	 * @param typeId 已授权的对象类型
	 * @param query 规范化后的查询
	 * @param fields 允许使用的属性
	 * @return 对象浏览及集合统计共用的查询范围
	 */
	private Condition scope(String typeId, ObjectQueryDTO query, Map<String, ObjectPropertyDTO> fields) {
		Condition scope = DSL.condition("type_id = {0} and deleted_at is null", DSL.val(parseUuid(typeId)));
		var stack = new ArrayDeque<Condition>();
		for (var step : query.expression()) {
			var condition = criteria(step.search(), step.filters(), fields);
			switch (step.operator()) {
				case MATCH -> {
					if (step.ids() != null) {
						var ids = step.ids().stream().map(this::parseUuid).toList();
						condition = condition.and(DSL.field("id", java.util.UUID.class).in(ids));
					}
					stack.push(condition);
				}
				case INTERSECT, UNION, SUBTRACT -> {
					var right = stack.pop();
					var left = stack.pop();
					// 缺失属性的比较为 NULL，差集应保留所有未命中右集合的对象。
					var combined = switch (step.operator()) {
						case UNION -> left.or(right);
						case INTERSECT -> left.and(right);
						case SUBTRACT -> left.and(DSL.condition("({0}) is not true", right));
						default -> throw new IllegalStateException("集合算子无效");
					};
					stack.push(combined.and(condition));
				}
			}
		}
		if (!stack.isEmpty())
			scope = scope.and(stack.pop());
		return scope.and(criteria(query.search(), query.filters(), fields))
			.and(criteria(query.keyword(), List.of(), fields));
	}

	/** 从真值开始构造谓词，未筛选的集合参与并集时必须包含全部可见实例。 */
	private Condition criteria(String search, List<ObjectFilterDTO> filters, Map<String, ObjectPropertyDTO> fields) {
		Condition scope = DSL.trueCondition();
		if (!search.isBlank()) {
			scope = scope.and(DSL.condition("""
					exists (select 1 from jsonb_each_text(properties) attr
					        where attr.key = any({0}) and position(lower({1}) in lower(attr.value)) > 0)
					""", DSL.val(fields.keySet().toArray(String[]::new)), DSL.val(search)));
		}
		for (var filter : filters) {
			scope = scope.and(matches(fields.get(filter.property()), filter));
		}
		return scope;
	}

	/**
	 * 仅使用元模型确定类型转换，精确小数不经过浮点数。
	 * @param property 已校验的属性定义
	 * @return 适合比较与排序的字段表达式
	 */
	private Field<?> typed(ObjectPropertyDTO property) {
		Field<String> value = propertyTextField(property);
		return switch (property.type()) {
			case "INTEGER", "DECIMAL" -> value.cast(BigDecimal.class);
			case "DATETIME" -> DSL.field("cast({0} as timestamp with time zone)", OffsetDateTime.class, value);
			default -> value;
		};
	}

	/**
	 * 使用参数访问 JSON 属性。
	 * @param property 已校验的属性定义
	 * @return 按编码读取属性的文本表达式
	 */
	private Field<String> propertyTextField(ObjectPropertyDTO property) {
		return DSL.field("jsonb_extract_path_text(properties, {0})", String.class, DSL.val(property.code()));
	}

	/**
	 * 将受支持的运算编译为绑定值条件。
	 * @param property 已校验的属性定义
	 * @param filter 规范化后的比较条件
	 * @return 参数化的属性条件
	 */
	private Condition matches(ObjectPropertyDTO property, ObjectFilterDTO filter) {
		var field = propertyTextField(property);
		return switch (filter.operator()) {
			case "IN" -> field.in(filter.values());
			case "EMPTY" -> field.isNull().or(field.eq(""));
			case "CONTAINS" -> field.containsIgnoreCase(filter.value());
			case "EQ" -> field.eq(filter.value());
			case "NE" -> field.ne(filter.value());
			case "GT" -> DSL.condition("{0} > {1}", typed(property), parameter(property, filter.value()));
			case "GTE" -> DSL.condition("{0} >= {1}", typed(property), parameter(property, filter.value()));
			case "LT" -> DSL.condition("{0} < {1}", typed(property), parameter(property, filter.value()));
			case "LTE" -> DSL.condition("{0} <= {1}", typed(property), parameter(property, filter.value()));
			default -> throw new IllegalArgumentException("未校验的查询条件");
		};
	}

	/**
	 * 根据元模型绑定比较参数。
	 * @param property 已校验的属性定义
	 * @param value 待转换的值
	 * @return 符合属性类型的绑定参数
	 */
	private Field<?> parameter(ObjectPropertyDTO property, String value) {
		return switch (property.type()) {
			case "INTEGER", "DECIMAL" -> DSL.val(new BigDecimal(value));
			case "DATETIME" -> DSL.field("cast({0} as timestamp with time zone)", OffsetDateTime.class, DSL.val(value));
			default -> DSL.val(value);
		};
	}

	/**
	 * 同一类型下按实例标识读取，禁止用其它类型的标识跨范围取值。
	 * @param typeId 对象类型标识
	 * @param id 资源的内部标识
	 * @param fields 当前允许展示的属性
	 * @param titleProperty 当前可见的标题属性编码
	 * @return 已授权类型内的对象实例
	 * @param plan 已授权的实例范围与字段权限
	 */
	public ObjectInstanceDTO loadObjectInstance(String typeId, String id, Set<String> fields, String titleProperty,
			ObjectSecurityPlanDTO plan) {
		var row = requireDslContext().select(projection(plan))
			.from("ont_object_instance")
			.where("type_id=? and id=? and deleted_at is null", parseUuid(typeId), parseUuid(id))
			.and(plan.rows())
			.fetchOne();
		if (row == null)
			throw new BusinessException(404, "INSTANCE_MISSING", "对象实例不存在");
		return instance(row, fields, titleProperty, plan);
	}

	/**
	 * 数据集读取与同步运行有不同的标识。
	 * @param typeId 对象类型标识
	 * @param runId 实例最近变更的同步运行标识
	 * @return 数据集读取运行标识
	 */
	public String readId(String typeId, String runId) {
		if (runId.isEmpty())
			return "";
		return requireDslContext()
			.fetchSingle("select read_id from ont_object_sync_run where type_id=? and id=?", parseUuid(typeId),
					parseUuid(runId))
			.get(0, String.class);
	}

	/**
	 * 仅在对象已经按类型核验后读取其历史，不返回历史中已隐藏的属性值。
	 * @param id 资源的内部标识
	 * @return 最近一百次对象变化
	 */
	public List<ObjectEventDTO> events(String id) {
		return requireDslContext().fetch("""
				select kind, version, coalesce(run_id::text,''), create_time, coalesce(creator,'') as actor
				from ont_object_event where instance_id=? order by version desc limit 100
				""", parseUuid(id))
			.map(row -> new ObjectEventDTO(row.get(0, String.class), row.get(1, Long.class), row.get(2, String.class),
					row.get(3, OffsetDateTime.class).toInstant(), row.get(4, String.class)));
	}

	/** 复用行过滤条件，由数据库在同一快照内确定每一行命中的授权，避免跨行合并明文权限。 */
	private List<Field<?>> projection(ObjectSecurityPlanDTO plan) {
		if (!plan.protectedType())
			return PROJECTION;
		var result = new ArrayList<Field<?>>(PROJECTION);
		for (int i = 0; i < plan.conditions().size(); i++)
			result.add(DSL.field(plan.conditions().get(i)).as("rule_" + i));
		return result;
	}

	/**
	 * 以当前可见的标题属性呈现实例。
	 * @param row 当前对象的查询投影
	 * @param fields 当前允许展示的属性
	 * @param titleProperty 当前可见的标题属性编码
	 * @return 仅包含当前可见属性的对象
	 * @param plan 已授权的实例范围与字段权限
	 */
	private ObjectInstanceDTO instance(Record row, Set<String> fields, String titleProperty,
			ObjectSecurityPlanDTO plan) {
		var values = new LinkedHashMap<String, String>();
		var json = JSON.readTree(row.get("attributes", String.class));
		for (var key : plan.protectedType() ? plan.readable() : fields) {
			if (json.hasNonNull(key))
				values.put(key, json.get(key).asString());
		}
		if (plan.protectedType()) {
			var matched = new ArrayList<Integer>();
			for (int i = 0; i < plan.conditions().size(); i++)
				if (Boolean.TRUE.equals(row.get("rule_" + i, Boolean.class)))
					matched.add(i);
			var projected = plan.project(values, matched);
			String id = row.get("id", String.class);
			String label = projected.get(titleProperty);
			return new ObjectInstanceDTO(id, "", label == null || label.isBlank() ? id : label, projected,
					row.get("version", Long.class), "", row.get("release_no", Long.class), false,
					new RecordAuditDTO(null, null, null));
		}
		// 标题键可能已更换，旧标题所用的字段也可能已被隐藏。
		String key = row.get("business_key", String.class);
		String title = values.get(titleProperty);
		return new ObjectInstanceDTO(row.get("id", String.class), key, title == null || title.isBlank() ? key : title,
				values, row.get("version", Long.class),
				row.get("run_id", String.class) == null ? "" : row.get("run_id", String.class),
				row.get("release_no", Long.class), row.get("deletion_candidate", Boolean.class), recordAudit(row));
	}

}
