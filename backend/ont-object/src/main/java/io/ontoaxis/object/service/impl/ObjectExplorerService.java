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
import io.ontoaxis.core.dto.RecordAuditDTO;
import io.ontoaxis.object.dto.ObjectSecurityPlanDTO;
import io.ontoaxis.object.dto.ObjectExplorerSchemaDTO;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.dto.ObjectDetailDTO;
import io.ontoaxis.object.dto.ObjectFilterDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.repository.impl.JooqObjectInstanceRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.dto.VisiblePropertyDTO;
import io.ontoaxis.object.service.ObjectCatalogReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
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
public class ObjectExplorerService
		implements ObjectCatalogReader, ObjectInstanceReader, ObjectSetReader, ObjectPropertyReader {

	private static final SafeLogger LOG = SafeLogger.getLogger(ObjectExplorerService.class);

	private final ObjectSecurityService security;

	private final JooqObjectTypeRepository jooqObjectTypeRepository;

	private final JooqObjectInstanceRepository jooqObjectInstanceRepository;

	/**
	 * 按类型确定可用字段后才查询实例。
	 * @param security 对象访问策略
	 * @param jooqObjectTypeRepository 类型与映射版本仓储
	 * @param jooqObjectInstanceRepository 已提交实例查询仓储
	 */
	public ObjectExplorerService(JooqObjectTypeRepository jooqObjectTypeRepository,
			JooqObjectInstanceRepository jooqObjectInstanceRepository, ObjectSecurityService security) {
		this.security = security;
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
	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<ObjectTypeSummaryDTO> types(AuthenticatedIdentity actor, String keyword, int page, int size) {
		PageRequest.validateSearch(keyword, page, size);
		var shared = security.shared(actor);
		var result = jooqObjectTypeRepository.explore(actor, keyword.strip(), page, size, shared);
		return new AccessPage<>(
				result.items().stream().map(type -> shared.contains(type.id()) ? summary(type) : type).toList(),
				result.total());
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<VisiblePropertyDTO> properties(AuthenticatedIdentity actor, String typeId, int page, int size) {
		PageRequest.validateSearch("", page, size);
		var fields = access(actor, typeId).readable();
		var items = fields.values()
			.stream()
			.skip((page - 1L) * size)
			.limit(size)
			.map(field -> new VisiblePropertyDTO(field.code(), field.name(), field.type()))
			.toList();
		return new AccessPage<>(items, fields.size());
	}

	/**
	 * 在读取任何业务值之前验证字段名、运算和分页限制。
	 * @param actor 授权入口解析的负责人
	 * @param typeId 对象类型标识
	 * @param query 包含分页及属性条件的查询
	 * @return 满足全部条件的对象及总量
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	@Override
	public AccessPage<ObjectInstanceDTO> query(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		var access = access(actor, typeId);
		var fields = access.searchable();
		var validated = validate(query, fields);
		LOG.debug("查询对象 typeId={} page={} size={} filters={}", typeId, query.page(), query.pageSize(),
				query.filters().size());
		return jooqObjectInstanceRepository.query(typeId, validated, fields, access.definition().titleProperty(),
				access.plan());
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
	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<ObjectBucketDTO> aggregate(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query,
			List<String> dimensions, ObjectAggregateOperator operator, String measure) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		var access = access(actor, typeId);
		var fields = access.searchable();
		var validated = validate(query, fields);
		ObjectPropertyDTO metric = metric(fields, dimensions, operator, measure);
		LOG.debug("统计对象集合 typeId={} dimensions={} operator={}", typeId, dimensions.size(), operator);
		int limit = 500;
		var buckets = jooqObjectInstanceRepository.aggregate(typeId, validated, fields, dimensions, operator, metric,
				limit + 1, access.plan());
		if (buckets.size() > limit) {
			LOG.warn("对象统计超过分组限制 typeId={} limit={}", typeId, limit);
			throw new BusinessException(413, "OBJECT_GROUP_LIMIT", "分组过多，请添加筛选条件或更换分组属性");
		}
		LOG.trace("对象集合统计完成 typeId={} groups={}", typeId, buckets.size());
		return buckets;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public void validateAggregation(AuthenticatedIdentity actor, String typeId, List<String> dimensions,
			ObjectAggregateOperator operator, String measure) {
		metric(access(actor, typeId).searchable(), dimensions, operator, measure);
	}

	/**
	 * @param fields 当前可见属性
	 * @param dimensions 分组及可选分段属性
	 * @param operator 聚合算子
	 * @param measure 度量编码
	 * @return 已校验的数值属性，计数时为 null
	 */
	private ObjectPropertyDTO metric(Map<String, ObjectPropertyDTO> fields, List<String> dimensions,
			ObjectAggregateOperator operator, String measure) {
		if (dimensions.isEmpty() || dimensions.size() > 2 || dimensions.stream().distinct().count() != dimensions.size()
				|| !fields.keySet().containsAll(dimensions))
			throw invalid();
		ObjectPropertyDTO metric = fields.get(measure);
		if (operator == ObjectAggregateOperator.COUNT ? !measure.isEmpty()
				: metric == null || !Set.of("INTEGER", "DECIMAL").contains(metric.type()))
			throw invalid();
		return metric;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public void validateFilters(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters) {
		validate(setQuery(filters), access(actor, typeId).searchable());
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public long count(AuthenticatedIdentity actor, String typeId, List<ObjectFilterDTO> filters) {
		return countQuery(actor, typeId, setQuery(filters));
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public Map<String, Long> members(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query, int limit) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		if (limit < 1 || limit == Integer.MAX_VALUE)
			throw invalid();
		var access = access(actor, typeId);
		var fields = access.searchable();
		var result = this.jooqObjectInstanceRepository.members(typeId, validate(query, fields), fields, limit + 1,
				access.plan());
		if (result.size() > limit) {
			LOG.warn("自动化集合采样超限 typeId={} limit={}", typeId, limit);
			throw new BusinessException(413, "OBJECT_MEMBER_LIMIT", "符合条件的对象过多，请缩小范围或调整自动化成员上限");
		}
		return result;
	}

	@Override
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public long countQuery(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		var access = access(actor, typeId);
		var fields = access.searchable();
		ObjectQueryDTO validated = validate(query, fields);
		LOG.debug("统计可见对象集合 typeId={} filters={}", typeId, query.filters().size());
		return this.jooqObjectInstanceRepository.count(typeId, validated, fields, access.plan());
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
		return instance(actor, typeId, id).properties();
	}

	/**
	 * @param actor 执行人
	 * @param typeId 对象类型
	 * @param id 实例标识
	 * @return 当前可访问的对象及授权属性，不读取映射或历史
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ObjectInstanceDTO instance(AuthenticatedIdentity actor, String typeId, String id) {
		var access = access(actor, typeId);
		var current = access.definition();
		var visible = access.readable().keySet();
		LOG.debug("读取对象可见属性 typeId={} fields={}", typeId, visible.size());
		return jooqObjectInstanceRepository.loadObjectInstance(typeId, id, visible, current.titleProperty(),
				access.plan());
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
		var access = access(actor, typeId);
		var type = access.type();
		var current = access.definition();
		var visible = access.readable().keySet();
		var instance = jooqObjectInstanceRepository.loadObjectInstance(typeId, id, visible, current.titleProperty(),
				access.plan());
		if (access.plan().protectedType())
			return new ObjectDetailDTO(instance, restricted(access), "", 0, "", List.of());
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
	ObjectTypeSummaryDTO visibleType(AuthenticatedIdentity actor, String id) {
		return requireVisibleType(actor, id, security.plan(actor, id));
	}

	private ObjectTypeSummaryDTO requireVisibleType(AuthenticatedIdentity actor, String id,
			ObjectSecurityPlanDTO plan) {
		var type = plan.protectedType() ? jooqObjectTypeRepository.authorizedType(actor, id)
				: jooqObjectTypeRepository.loadTypeSummary(actor, id);
		if ("HIDDEN".equals(type.visibility()))
			throw new BusinessException(404, "OBJECT_TYPE_MISSING", "对象类型或版本不存在");
		return type;
	}

	/**
	 * 在集合保存或固定版本读取事务中验证查询，不执行全表扫描。
	 * @param actor 当前主体
	 * @param typeId 绑定类型
	 * @param query 需复核的筛选条件
	 * @return 已按当前可见属性规范化的条件
	 */
	ObjectQueryDTO savedQuery(AuthenticatedIdentity actor, String typeId, ObjectQueryDTO query) {
		PageRequest.validateSearch(query.search(), query.page(), query.pageSize());
		return validate(query, access(actor, typeId).searchable());
	}

	/** 同一次读取只解析一次策略。查询属性须在所有命中范围内都允许明文读取。 */
	private Access access(AuthenticatedIdentity actor, String id) {
		var plan = security.plan(actor, id);
		var type = requireVisibleType(actor, id, plan);
		var definition = jooqObjectTypeRepository.definition(type, 0);
		var readable = fields(definition);
		if (plan.protectedType())
			readable.keySet().retainAll(plan.readable());
		var searchable = new LinkedHashMap<>(readable);
		if (plan.protectedType())
			searchable.keySet().retainAll(plan.searchable());
		return new Access(type, definition, readable, searchable, plan);
	}

	private record Access(ObjectTypeSummaryDTO type, ObjectTypeDefinitionDTO definition,
			Map<String, ObjectPropertyDTO> readable, Map<String, ObjectPropertyDTO> searchable,
			ObjectSecurityPlanDTO plan) {
	}

	/** 跨负责人只公开浏览标签，不返回负责人、审计身份及描述。 */
	private ObjectTypeSummaryDTO summary(ObjectTypeSummaryDTO t) {
		return new ObjectTypeSummaryDTO(t.id(), t.code(), t.name(), "", "", t.version(), t.publishedVersion(),
				t.status(), t.visibility(), t.icon(), t.color(), new RecordAuditDTO(null, null, null), t.syncing());
	}

	/** 不携带明文默认值、历史映射、引用目标或敏感主键。 */
	private ObjectTypeDefinitionDTO restricted(Access access) {
		var d = access.definition();
		var properties = access.readable()
			.values()
			.stream()
			.map(p -> new ObjectPropertyDTO(p.code(), p.name(), p.type(), p.required(),
					access.searchable().containsKey(p.code()) ? p.options() : List.of(), "", p.precision(), p.scale(),
					p.unit(), "", p.display(), p.indexed(), p.source(), "", ""))
			.toList();
		return new ObjectTypeDefinitionDTO(d.code(), d.name(), "",
				access.readable().containsKey(d.titleProperty()) ? d.titleProperty() : "", List.of(), "", 0, properties,
				d.status(), d.visibility(), d.pluralName(), d.icon(), d.color(), "", "", "");
	}

	/**
	 * @param actor 当前访问身份
	 * @param typeId 类型标识
	 * @param release 版本，零为当前生效版本
	 * @return 可浏览的类型、展示字段和查询范围
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public ObjectExplorerSchemaDTO schema(AuthenticatedIdentity actor, String typeId, long release) {
		var access = access(actor, typeId);
		var type = access.type();
		boolean secured = access.plan().protectedType();
		if (release < 0 || secured && release > 0 && release != type.version())
			throw invalid();
		var definition = secured ? restricted(access)
				: release == 0 ? access.definition() : jooqObjectTypeRepository.definition(type, release);
		return new ObjectExplorerSchemaDTO(secured ? summary(type) : type, definition,
				List.copyOf(access.searchable().keySet()),
				access.readable().keySet().stream().filter(code -> !access.searchable().containsKey(code)).toList(),
				secured, access.plan().operations().stream().sorted().toList(),
				access.plan().editable().stream().sorted().toList());
	}

	/** 固定集合的成员也需接受当前行权限检查。 */
	List<String> visibleMembers(AuthenticatedIdentity actor, String typeId, List<String> ids) {
		var plan = security.plan(actor, typeId);
		requireVisibleType(actor, typeId, plan);
		return jooqObjectInstanceRepository.visibleMembers(typeId, ids, plan);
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
			var values = filter.values();
			if ("IN".equals(filter.operator())) {
				if (!"STRING".equals(field.type()) || !filter.value().isEmpty() || values == null || values.isEmpty()
						|| values.size() > 100
						|| values.stream().anyMatch(v -> v == null || v.isBlank() || v.length() > 256))
					throw invalid();
				conditions.add(new ObjectFilterDTO(field.code(), "IN", "",
						values.stream().map(v -> PropertyValues.normalize(field, v)).distinct().toList()));
				continue;
			}
			if (values != null)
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
