package io.ontoaxis.object.service.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.object.dto.ObjectDetailDTO;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqObjectInstanceRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.service.ObjectPropertyReader;
import io.ontoaxis.object.service.ObjectSetReader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 对象浏览只读取已经提交的实例，类型、属性、数量与详情在同一可重复读快照内解析。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ObjectExplorerService implements ObjectSetReader, ObjectPropertyReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectExplorerService.class);

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	private final JooqObjectInstanceRepository jooqObjectInstanceRepository;

	/**
	 * 按类型确定可用字段后才查询实例。
	 * @param jooqObjectTypeRepository 类型与映射版本仓储
	 * @param jooqObjectInstanceRepository 已提交实例查询仓储
	 */
	public ObjectExplorerService(JooqObjectTypeRepository jooqObjectTypeRepository,
			JooqObjectInstanceRepository jooqObjectInstanceRepository) {
		this.jooqObjectTypeRepository = jooqObjectTypeRepository;
		this.jooqObjectInstanceRepository = jooqObjectInstanceRepository;
	}

	/**
	 * 仅列出负责人范围内的可见类型。
	 * @param actor 授权入口解析的负责人
	 * @param keyword 类型名或 API 名称关键字
	 * @param page 分页参数，页码从一开始
	 * @param size 每页记录数，最多一百条
	 * @return 当前负责人可见的类型页
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ObjectTypeSummaryDTO> types(AuthenticatedIdentity actor, String keyword, int page, int size) {
		PageRequest.validateSearch(keyword, page, size);
		return jooqObjectTypeRepository.explore(actor, keyword.strip(), page, size);
	}

	/**
	 * 在读取任何业务值之前验证字段名、运算和分页限制。
	 * @param actor 授权入口解析的负责人
	 * @param typeId 对象类型标识
	 * @param query 包含分页及属性条件的查询
	 * @return 满足全部条件的对象及总量
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ObjectInstanceDTO> query(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		var definition = jooqObjectTypeRepository.definition(visibleType(actor, typeId), 0);
		var fields = fields(definition);
		var validated = validate(query, fields);
		LOG.debug("查询对象 typeId={} page={} size={} filters={}", typeId, query.page(), query.pageSize(),
				query.filters().size());
		return jooqObjectInstanceRepository.query(typeId, validated, fields, definition.titleProperty());
	}

	/**
	 * 共用对象查询约束。分组过多时要求缩小范围，不返回不完整的图表。
	 * @param actor 当前负责人
	 * @param typeId 对象类型
	 * @param query 集合条件
	 * @param dimensions 分组属性
	 * @param operator 聚合方法
	 * @param measure 可选数值属性
	 * @return 可见分组及结果
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<ObjectBucketDTO> aggregate(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query,
			List<String> dimensions, ObjectAggregateOperator operator, String measure) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		var fields = fields(jooqObjectTypeRepository.definition(visibleType(actor, typeId), 0));
		var validated = validate(query, fields);
		if (dimensions.isEmpty() || dimensions.size() > 2 || dimensions.stream().distinct().count() != dimensions.size()
				|| !fields.keySet().containsAll(dimensions))
			throw invalid();
		var metric = fields.get(measure);
		if (operator == ObjectAggregateOperator.COUNT ? !measure.isEmpty()
				: metric == null || !Set.of("INTEGER", "DECIMAL").contains(metric.type()))
			throw invalid();
		LOG.debug("统计对象集合 typeId={} dimensions={} operator={}", typeId, dimensions.size(), operator);
		int limit = 500;
		var buckets = jooqObjectInstanceRepository.aggregate(typeId, validated, fields, dimensions, operator, metric,
				limit + 1);
		if (buckets.size() > limit) {
			LOG.warn("对象统计超过分组限制 typeId={} limit={}", typeId, limit);
			throw new BusinessException(413, "OBJECT_GROUP_LIMIT", "分组过多，请添加筛选条件或更换分组属性");
		}
		LOG.trace("对象集合统计完成 typeId={} groups={}", typeId, buckets.size());
		return buckets;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public void validateFilters(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters) {
		validate(setQuery(filters), fields(jooqObjectTypeRepository.definition(visibleType(actor, typeId), 0)));
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public long count(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters) {
		var fields = fields(jooqObjectTypeRepository.definition(visibleType(actor, typeId), 0));
		var query = validate(setQuery(filters), fields);
		LOG.debug("统计可见对象集合 typeId={} filters={}", typeId, filters.size());
		return jooqObjectInstanceRepository.count(typeId, query, fields);
	}

	/**
	 * @param filters 集合筛选条件
	 * @return 不含搜索和排序的条件，计数不使用分页
	 */
	private ObjectQueryDTO setQuery(List<ObjectFilterDTO> filters) {
		return new ObjectQueryDTO("", filters, "", false, 1, 1);
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Map<String, String> visibleProperties(AuthenticatedIdentity actor, String typeId, String id) {
		var current = jooqObjectTypeRepository.definition(visibleType(actor, typeId), 0);
		var visible = fields(current).keySet();
		LOG.debug("读取对象可见属性 typeId={} fields={}", typeId, visible.size());
		return jooqObjectInstanceRepository.get(typeId, id, visible, current.titleProperty()).properties();
	}

	/**
	 * 读取实例实际来源版本，禁止用最新映射替换历史来源。
	 * @param actor 授权入口解析的负责人
	 * @param typeId 对象类型标识
	 * @param id 资源的内部标识
	 * @return 实例及写入时的来源和变更记录
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ObjectDetailDTO detail(AuthenticatedIdentity actor, String typeId, String id) {
		var type = visibleType(actor, typeId);
		var current = jooqObjectTypeRepository.definition(type, 0);
		var visible = fields(current).keySet();
		var instance = jooqObjectInstanceRepository.get(typeId, id, visible, current.titleProperty());
		var source = jooqObjectTypeRepository.definition(type, instance.release());
		// 已同步属性沿用实际写入版本，表单中的动作属性始终使用当前授权模型。
		var properties = new LinkedHashMap<String, ObjectPropertyDTO>();
		for (var field : source.properties()) {
			if (visible.contains(field.code()) && !"ACTION".equals(field.source()))
				properties.put(field.code(), field);
		}
		for (var field : current.properties()) {
			if (visible.contains(field.code()) && "ACTION".equals(field.source()))
				properties.put(field.code(), field);
		}
		var definition = new ObjectTypeDefinitionDTO(source.code(), source.name(), source.description(),
				current.titleProperty(), source.identity(), source.datasetId(), source.revision(),
				java.util.List.copyOf(properties.values()), source.status(), source.visibility(), source.pluralName(),
				source.icon(), source.color(), source.deprecationReason(), source.deprecationDate(),
				source.replacementId());
		return new ObjectDetailDTO(instance, definition, definition.datasetId(), definition.revision(),
				jooqObjectInstanceRepository.readId(typeId, instance.runId()),
				jooqObjectInstanceRepository.events(instance.id()));
	}

	/**
	 * 直接输入隐藏类型标识与访问不存在的类型返回相同结果。
	 * @param actor 授权入口解析的负责人
	 * @param id 资源的内部标识
	 * @return 按当前身份查到的可见类型
	 */
	private ObjectTypeSummaryDTO visibleType(AuthenticatedIdentity actor, String id) {
		var type = jooqObjectTypeRepository.get(actor, id);
		if ("HIDDEN".equals(type.visibility()))
			throw new BusinessException(404, "OBJECT_TYPE_MISSING", "对象类型或版本不存在");
		return type;
	}

	/**
	 * 按当前定义排除隐藏属性。
	 * @param definition 生效的类型定义
	 * @return 按属性编码索引的展示字段
	 */
	private Map<String, ObjectPropertyDTO> fields(ObjectTypeDefinitionDTO definition) {
		var fields = new LinkedHashMap<String, ObjectPropertyDTO>();
		for (var field : definition.properties())
			if (!"HIDDEN".equals(field.display()))
				fields.put(field.code(), field);
		return fields;
	}

	/**
	 * 拒绝未公开的筛选和排序属性，规范化精确数值与时间。
	 * @param query 包含分页及属性条件的查询
	 * @param fields 当前允许展示的属性
	 * @return 已校验并规范化的查询
	 */
	static ObjectQueryDTO validate(ObjectQueryDTO query, Map<String, ObjectPropertyDTO> fields) {
		if (!query.sort().isEmpty() && !fields.containsKey(query.sort()))
			throw invalid();
		PageRequest.validateSearch(query.keyword(), 1, 1);
		if (query.expression().size() > 31)
			throw invalid();
		var steps = new ArrayList<ObjectSetStepDTO>();
		int depth = 0;
		for (var step : query.expression()) {
			if (step.operator() == ObjectSetOperator.MATCH)
				depth++;
			else if (--depth < 1)
				throw invalid();
			PageRequest.validateSearch(step.search(), 1, 1);
			if (step.ids() != null && (step.operator() != ObjectSetOperator.MATCH || step.ids().size() > 200))
				throw invalid();
			steps.add(new ObjectSetStepDTO(step.operator(), step.search().strip(),
					validateFilters(step.filters(), fields), step.ids()));
		}
		if (!steps.isEmpty() && depth != 1)
			throw invalid();
		LOG.trace("对象集合条件校验通过 steps={}", steps.size());
		return new ObjectQueryDTO(query.search().strip(), validateFilters(query.filters(), fields), query.sort(),
				query.descending(), query.page(), query.pageSize(), steps, query.keyword().strip());
	}

	/** 对主查询及集合表达式的每个节点应用相同的可见性和属性类型约束。 */
	private static List<ObjectFilterDTO> validateFilters(List<ObjectFilterDTO> filters,
			Map<String, ObjectPropertyDTO> fields) {
		if (filters.size() > 10)
			throw invalid();
		var conditions = new ArrayList<ObjectFilterDTO>();
		for (var filter : filters) {
			var field = fields.get(filter.property());
			if (field == null || filter.value().length() > 256)
				throw invalid();
			String value = switch (filter.operator()) {
				case "EMPTY" -> "";
				case "CONTAINS" -> {
					if (filter.value().isBlank())
						throw invalid();
					yield filter.value();
				}
				case "EQ", "NE", "LT", "GT", "LTE", "GTE" -> {
					if (!Set.of("EQ", "NE").contains(filter.operator())
							&& !Set.of("DATE", "DATETIME", "INTEGER", "DECIMAL", "STRING").contains(field.type()))
						throw invalid();
					yield PropertyValues.normalize(field, filter.value());
				}
				default -> throw invalid();
			};
			conditions.add(new ObjectFilterDTO(field.code(), filter.operator(), value));
		}
		return conditions;
	}

	/**
	 * 对非法字段和条件统一返回校验错误。
	 * @return 可返回给调用方的查询错误
	 */
	private static BusinessException invalid() {
		LOG.warn("对象查询被拒绝，属性或筛选方式不适用");
		return new BusinessException(422, "INVALID_OBJECT_QUERY", "请检查筛选属性、比较方式和排序字段");
	}

}
