package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import io.ontoaxis.aip.dto.McpActionSignatureDTO;
import io.ontoaxis.aip.dto.McpCallableDTO;
import io.ontoaxis.aip.dto.McpFunctionSignatureDTO;
import io.ontoaxis.aip.dto.McpKnowledgeTitleDTO;
import io.ontoaxis.aip.dto.McpLinkTypeDTO;
import io.ontoaxis.aip.dto.McpLinkedObjectDTO;
import io.ontoaxis.aip.dto.McpObjectDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import io.ontoaxis.object.dto.ObjectBucketDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectAggregateOperator;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.LinkTypeReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.ObjectSetReader;
import io.ontoaxis.wiki.service.WikiService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import static io.ontoaxis.aip.service.impl.McpToolService.id;
import static io.ontoaxis.aip.service.impl.McpToolService.invalid;
import static io.ontoaxis.aip.service.impl.McpToolService.page;
import static io.ontoaxis.aip.service.impl.McpToolService.positive;
import static io.ontoaxis.aip.service.impl.McpToolService.text;

/**
 * 第三方智能体的资源发现与只读查询。工具授权后继续核对凭据资源范围和领域访问权限。
 * <p>
 * 机器凭据的授权版本和端点在分页前参与过滤。关联、对象及其属性使用同一数据库快照。 返回签名只含调用所需字段，不公开逻辑实现、测试样例、映射、审批人和默认值。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class McpDiscoveryService {

	private static final int PAGE_SIZE = 10;

	private static final Set<String> SCALARS = Set.of("STRING", "BOOLEAN", "NUMBER", "DATE");

	private final ObjectInstanceReader objectInstanceReader;

	private final ObjectSetReader objectSetReader;

	private final LinkTypeReader linkTypeReader;

	private final LinkInstanceReader linkInstanceReader;

	private final LogicCatalogReader logicCatalogReader;

	private final ActionTypeReader actionTypeReader;

	private final ActionExecutionService actionExecutionService;

	private final WikiService wikiService;

	/**
	 * @param objectInstanceReader 使用浏览器的行过滤和属性投影
	 * @param objectSetReader 在可查询属性范围内分组
	 * @param linkTypeReader 可见关联目录
	 * @param linkInstanceReader 双向可见的关联实例
	 * @param logicCatalogReader 函数发布快照
	 * @param actionTypeReader 可预检的动作目录
	 * @param actionExecutionService 定义版本与执行资格核验
	 * @param wikiService 正式词条授权检索
	 */
	public McpDiscoveryService(ObjectInstanceReader objectInstanceReader, ObjectSetReader objectSetReader,
			LinkTypeReader linkTypeReader, LinkInstanceReader linkInstanceReader, LogicCatalogReader logicCatalogReader,
			ActionTypeReader actionTypeReader, ActionExecutionService actionExecutionService, WikiService wikiService) {
		this.objectInstanceReader = objectInstanceReader;
		this.objectSetReader = objectSetReader;
		this.linkTypeReader = linkTypeReader;
		this.linkInstanceReader = linkInstanceReader;
		this.logicCatalogReader = logicCatalogReader;
		this.actionTypeReader = actionTypeReader;
		this.actionExecutionService = actionExecutionService;
		this.wikiService = wikiService;
	}

	/**
	 * @param actor 当前主体
	 * @param args 类型与实例标识
	 * @param resources 机器范围或 null
	 * @return 可见实例，不包含来源、主键或版本历史
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public McpObjectDTO object(AuthenticatedIdentity actor, Map<String, Object> args, Set<String> resources) {
		String type = id(args, "typeId");
		String object = id(args, "objectId");
		require(resources, "OBJECT:" + type);
		var row = objects(actor, type, List.of(object)).get(object);
		if (row == null)
			throw denied();
		return row;
	}

	/**
	 * @param actor 当前主体
	 * @param type 已核准的对象类型
	 * @param ids 本页要读取的内部标识
	 * @return 已投影的实例，按内部标识索引
	 */
	private Map<String, McpObjectDTO> objects(AuthenticatedIdentity actor, String type, List<String> ids) {
		var step = new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), ids);
		var query = new ObjectQueryDTO("", List.of(), "", false, 1, PAGE_SIZE, List.of(step), "");
		return this.objectInstanceReader.query(actor, type, query)
			.items()
			.stream()
			.map(row -> new McpObjectDTO(row.id(), row.title(), row.version(), row.properties()))
			.collect(Collectors.toMap(McpObjectDTO::id, row -> row));
	}

	/**
	 * @param actor 当前主体
	 * @param args 搜索范围、分组和度量
	 * @param resources 机器范围或 null
	 * @return 完整授权集合的分组，未分组时仅支持计数
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public List<ObjectBucketDTO> aggregate(AuthenticatedIdentity actor, Map<String, Object> args,
			Set<String> resources) {
		String type = id(args, "typeId");
		require(resources, "OBJECT:" + type);
		var query = new ObjectQueryDTO(text(args.getOrDefault("query", ""), 128), List.of(), "", false, 1, PAGE_SIZE);
		if (!(args.getOrDefault("dimensions", List.of()) instanceof List<?> raw) || raw.size() > 2)
			throw invalid();
		var dimensions = raw.stream().map(key -> text(key, 64)).toList();
		String measure = text(args.getOrDefault("measure", ""), 64);
		ObjectAggregateOperator operator;
		try {
			operator = ObjectAggregateOperator.valueOf(text(args.get("operator"), 8));
		}
		catch (IllegalArgumentException ex) {
			throw invalid();
		}
		boolean count = operator == ObjectAggregateOperator.COUNT;
		if (count != measure.isEmpty() || dimensions.stream().anyMatch(String::isBlank))
			throw invalid();
		if (!dimensions.isEmpty())
			return this.objectSetReader.aggregate(actor, type, query, dimensions, operator, measure);
		if (!count)
			throw invalid();
		long total = this.objectSetReader.countQuery(actor, type, query);
		return List.of(new ObjectBucketDTO(List.of(), Long.toString(total), total));
	}

	/**
	 * @param actor 当前主体
	 * @param args 端点类型与页码
	 * @param resources 机器范围或 null
	 * @return 两端都可见的关联定义
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<McpLinkTypeDTO> links(AuthenticatedIdentity actor, Map<String, Object> args,
			Set<String> resources) {
		String type = id(args, "typeId");
		require(resources, "OBJECT:" + type);
		var page = this.linkTypeReader.browse(actor, type, allowed(resources, "LINK:"), allowed(resources, "OBJECT:"),
				page(args), PAGE_SIZE);
		return new AccessPage<>(page.items().stream().map(link -> {
			var d = link.definition();
			return new McpLinkTypeDTO(link.id(), d.code(), d.sourceTypeId(), d.targetTypeId(), d.forwardName(),
					d.reverseName());
		}).toList(), page.total());
	}

	/**
	 * 关联类型与端点均经授权后，再批量读取一页对端，避免逐个查库。
	 * @param actor 当前主体
	 * @param args 关联类型、起点和页码
	 * @param resources 机器范围或 null
	 * @return 保留关联顺序和当前版本的可见对象页
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<McpLinkedObjectDTO> related(AuthenticatedIdentity actor, Map<String, Object> args,
			Set<String> resources) {
		String link = id(args, "typeId");
		String start = id(args, "objectId");
		int index = page(args);
		require(resources, "LINK:" + link);
		var definition = this.linkTypeReader.detail(actor, link, 0).definition();
		require(resources, "OBJECT:" + definition.sourceTypeId());
		require(resources, "OBJECT:" + definition.targetTypeId());
		var edges = this.linkInstanceReader.instances(actor, link, start, false, false, index, PAGE_SIZE);
		if (edges.items().isEmpty())
			return new AccessPage<>(List.of(), edges.total());
		var first = edges.items().getFirst();
		String type = first.sourceId().equals(start) ? first.targetTypeId() : first.sourceTypeId();
		var ids = edges.items().stream().map(edge -> opposite(start, edge)).distinct().toList();
		var rows = objects(actor, type, ids);
		return new AccessPage<>(edges.items().stream().map(edge -> {
			var row = rows.get(opposite(start, edge));
			if (row == null)
				throw denied();
			return new McpLinkedObjectDTO(edge.id(), edge.version(), type, row);
		}).toList(), edges.total());
	}

	/**
	 * @param start 查询起点
	 * @param edge 双向可见的关联
	 * @return 与起点相邻的实例标识
	 */
	private String opposite(String start, LinkInstanceDTO edge) {
		return edge.sourceId().equals(start) ? edge.targetId() : edge.sourceId();
	}

	/**
	 * @param actor 当前主体
	 * @param args 名称或编码与页码
	 * @param resources 机器范围或 null
	 * @return 已发布的可调用函数目录
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<McpCallableDTO> functions(AuthenticatedIdentity actor, Map<String, Object> args,
			Set<String> resources) {
		var page = this.logicCatalogReader.publishedScalars(actor, text(args.getOrDefault("query", ""), 128),
				allowed(resources, "FUNCTION:"), page(args), PAGE_SIZE);
		return new AccessPage<>(page.items()
			.stream()
			.map(item -> new McpCallableDTO(item.id(), item.code(), item.name(), item.release()))
			.toList(), page.total());
	}

	/**
	 * @param actor 当前主体
	 * @param args 函数标识和发布序号
	 * @param resources 机器范围或 null
	 * @return 可调用的标量签名
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public McpFunctionSignatureDTO function(AuthenticatedIdentity actor, Map<String, Object> args,
			Set<String> resources) {
		String function = id(args, "functionId");
		long release = positive(args.get("version"));
		require(resources, "FUNCTION:" + function + ":" + release);
		var definition = this.logicCatalogReader.detail(actor, function, release).definition();
		if (!SCALARS.contains(definition.outputType())
				|| definition.inputs().stream().anyMatch(input -> !SCALARS.contains(input.type())))
			throw invalid();
		var inputs = definition.inputs().stream().collect(Collectors.toMap(LogicInputDTO::name, LogicInputDTO::type));
		return new McpFunctionSignatureDTO(function, release, definition.name(), inputs, definition.outputType());
	}

	/**
	 * @param actor 个人调用主体
	 * @param args 搜索词和页码
	 * @return 可预检动作的定位信息
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<McpCallableDTO> actions(AuthenticatedIdentity actor, Map<String, Object> args) {
		var page = this.actionTypeReader.available(actor, text(args.getOrDefault("query", ""), 128), "", page(args),
				PAGE_SIZE);
		return new AccessPage<>(page.items()
			.stream()
			.map(item -> new McpCallableDTO(item.id(), item.definition().code(), item.definition().name(),
					item.version()))
			.toList(), page.total());
	}

	/**
	 * @param actor 个人调用主体
	 * @param args 动作标识和版本
	 * @return 经过版本和绑定复核的预检签名
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public McpActionSignatureDTO action(AuthenticatedIdentity actor, Map<String, Object> args) {
		String action = id(args, "actionId");
		long version = positive(args.get("version"));
		var d = this.actionTypeReader.availableDetail(actor, action, version).definition();
		this.actionExecutionService.requireDefinition(actor, action, version);
		return new McpActionSignatureDTO(action, version, d.name(), d.typeId(), d.effect(), d.linkTypeId(),
				d.parameters(), d.required(), !d.reviewer().isEmpty());
	}

	/**
	 * @param actor 当前主体
	 * @param args 标题关键词与页码
	 * @param resources 机器范围或 null
	 * @return 仅限有效发布版本的标题和引用标识
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	public AccessPage<McpKnowledgeTitleDTO> knowledge(AuthenticatedIdentity actor, Map<String, Object> args,
			Set<String> resources) {
		String query = text(args.get("query"), 128).strip();
		if (query.isEmpty())
			throw invalid();
		var page = this.wikiService.searchTitles(actor, query, allowed(resources, "KNOWLEDGE:"), page(args), PAGE_SIZE);
		return new AccessPage<>(page.items()
			.stream()
			.map(item -> new McpKnowledgeTitleDTO(item.id(), item.release(), item.title()))
			.toList(), page.total());
	}

	/**
	 * @param resources 机器范围或 null
	 * @param key 完整资源键，函数及知识包含发布序号
	 */
	private void require(Set<String> resources, String key) {
		if (resources != null && !resources.contains(key))
			throw denied();
	}

	/**
	 * @param resources 机器范围或 null
	 * @param prefix 资源类别前缀
	 * @return 当前类别的资源限制，个人调用不附加限制
	 */
	private Set<String> allowed(Set<String> resources, String prefix) {
		if (resources == null)
			return null;
		return resources.stream()
			.filter(key -> key.startsWith(prefix))
			.map(key -> key.substring(prefix.length()))
			.collect(Collectors.toUnmodifiableSet());
	}

	/**
	 * @return 统一处理缺少授权和资源不可用的情况
	 */
	private BusinessException denied() {
		return new BusinessException(403, "MCP_DENIED", "当前凭据无权访问指定资源");
	}

}
