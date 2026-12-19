package io.ontoaxis.aip.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import io.ontoaxis.object.dto.VisiblePropertyDTO;
import io.ontoaxis.aip.dto.McpConfirmationStatusDTO;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import io.ontoaxis.aip.dto.McpActionPreviewDTO;
import io.ontoaxis.aip.dto.McpFunctionResultDTO;
import io.ontoaxis.aip.dto.McpKnowledgeDTO;
import io.ontoaxis.aip.dto.McpLinkDTO;
import io.ontoaxis.aip.dto.McpObjectDTO;
import io.ontoaxis.aip.dto.McpObjectTypeDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.ActionExecutionService;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectCatalogReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.wiki.util.WikiPassages;
import io.ontoaxis.wiki.service.WikiService;

import org.springframework.stereotype.Service;

/**
 * 将已通过工具权限校验的 MCP 请求转为受限业务调用。身份只取自认证入口，不传递调用方指定的执行模式或审批结论。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class McpToolService {

	private static final int PAGE_SIZE = 10;

	private static final Set<String> SCALARS = Set.of("STRING", "BOOLEAN", "NUMBER", "DATE");

	private final ObjectCatalogReader objectCatalogReader;

	private final ObjectInstanceReader objectInstanceReader;

	private final LinkInstanceReader linkInstanceReader;

	private final LogicCatalogReader logicCatalogReader;

	private final FunctionRegistry functionRegistry;

	private final ActionExecutionService actionExecutionService;

	private final WikiService wikiService;

	private final McpConfirmationService confirmations;

	/**
	 * @param objectCatalogReader 可浏览类型与属性
	 * @param objectInstanceReader 按对象浏览器规则查询可见属性
	 * @param linkInstanceReader 当前有效关联
	 * @param logicCatalogReader 已发布函数签名
	 * @param functionRegistry 固定版本的只读执行入口
	 * @param actionExecutionService 动作预检
	 * @param wikiService 正式知识引用
	 * @param confirmations 独立的本人动作确认请求
	 */
	public McpToolService(ObjectCatalogReader objectCatalogReader, ObjectInstanceReader objectInstanceReader,
			LinkInstanceReader linkInstanceReader, LogicCatalogReader logicCatalogReader,
			FunctionRegistry functionRegistry, ActionExecutionService actionExecutionService, WikiService wikiService,
			McpConfirmationService confirmations) {
		this.confirmations = confirmations;
		this.objectCatalogReader = objectCatalogReader;
		this.objectInstanceReader = objectInstanceReader;
		this.linkInstanceReader = linkInstanceReader;
		this.logicCatalogReader = logicCatalogReader;
		this.functionRegistry = functionRegistry;
		this.actionExecutionService = actionExecutionService;
		this.wikiService = wikiService;
	}

	/** 仅返回调用主体可见的属性元数据。 */
	public AccessPage<VisiblePropertyDTO> describe(AuthenticatedIdentity actor, Map<String, Object> arguments) {
		return this.objectCatalogReader.properties(actor, id(arguments, "typeId"), page(arguments), PAGE_SIZE);
	}

	/** 只创建待本人确认的请求，外部凭据不能替用户确认。 */
	public McpConfirmationStatusDTO submit(AuthenticatedIdentity actor, Map<String, Object> arguments) {
		return confirmations.request(actor, id(arguments, "actionId"),
				actionRequest(arguments, id(arguments, "requestId")));
	}

	/** 按名称和编码发现允许访问的类型。 */
	public AccessPage<McpObjectTypeDTO> types(AuthenticatedIdentity actor, Map<String, Object> args) {
		String query = text(args.getOrDefault("query", ""), 128);
		var types = this.objectCatalogReader.types(actor, query, page(args), PAGE_SIZE);
		return new AccessPage<>(types.items()
			.stream()
			.map(type -> new McpObjectTypeDTO(type.id(), type.code(), type.name(), type.version()))
			.toList(), types.total());
	}

	/** 分页检索可见对象。 */
	public AccessPage<McpObjectDTO> objects(AuthenticatedIdentity actor, Map<String, Object> args) {
		String query = text(args.getOrDefault("query", ""), 128);
		var scope = new ObjectQueryDTO(query, List.of(), "", false, page(args), PAGE_SIZE);
		var rows = this.objectInstanceReader.query(actor, id(args, "typeId"), scope);
		return new AccessPage<>(rows.items()
			.stream()
			.map(row -> new McpObjectDTO(row.id(), row.title(), row.version(), row.properties()))
			.toList(), rows.total());
	}

	/** 查询当前关联。 */
	public AccessPage<McpLinkDTO> links(AuthenticatedIdentity actor, Map<String, Object> args) {
		var rows = this.linkInstanceReader.instances(actor, id(args, "typeId"), id(args, "objectId"), false, false,
				page(args), PAGE_SIZE);
		return new AccessPage<>(rows.items()
			.stream()
			.map(row -> new McpLinkDTO(row.id(), row.version(), row.sourceId(), row.sourceTitle(), row.targetId(),
					row.targetTitle(), row.forwardName(), row.reverseName()))
			.toList(), rows.total());
	}

	/** 固定版本执行标量函数。 */
	public McpFunctionResultDTO function(AuthenticatedIdentity actor, Map<String, Object> args) {
		String functionId = id(args, "functionId");
		long release = positive(args.get("version"));
		var inputs = fields(args.get("inputs"));
		var definition = this.logicCatalogReader.detail(actor, functionId, release).definition();
		if (!SCALARS.contains(definition.outputType())
				|| definition.inputs().stream().anyMatch(input -> !SCALARS.contains(input.type())))
			throw new BusinessException(422, "MCP_SCALAR_REQUIRED", "工具仅支持输入和输出均为标量的已发布函数");
		var result = this.functionRegistry.execute(actor, functionId, release, inputs, LogicCaller.AIP);
		return new McpFunctionResultDTO(functionId, release, result.value());
	}

	/** 预检变更，只返回受影响的字段名。 */
	public McpActionPreviewDTO preview(AuthenticatedIdentity actor, Map<String, Object> args) {
		String actionId = id(args, "actionId");
		var request = actionRequest(args, UUID.randomUUID().toString());
		var result = this.actionExecutionService.preview(actor, actionId, request);
		var changes = new TreeSet<>(result.before().keySet());
		changes.addAll(result.after().keySet());
		changes.removeIf(key -> Objects.equals(result.before().get(key), result.after().get(key)));
		return new McpActionPreviewDTO(true, result.objectId(), result.objectVersion(), result.linkId(),
				List.copyOf(changes));
	}

	private static ActionRequestDTO actionRequest(Map<String, Object> args, String requestId) {
		return new ActionRequestDTO(requestId, positive(args.get("version")), optionalId(args, "object"),
				optionalVersion(args, "object"), optionalId(args, "target"), optionalVersion(args, "target"),
				optionalId(args, "link"), optionalVersion(args, "link"), fields(args.get("values")));
	}

	/** 按授权读取截断后的正式词条。 */
	public McpKnowledgeDTO knowledge(AuthenticatedIdentity actor, Map<String, Object> args) {
		String id = id(args, "id");
		long release = positive(args.get("release"));
		var article = this.wikiService.citation(actor, id, release).definition();
		String body = WikiPassages.withoutOriginal(article.body());
		boolean truncated = body.codePointCount(0, body.length()) > 4000;
		return new McpKnowledgeDTO(id, release, article.title(),
				truncated ? body.substring(0, body.offsetByCodePoints(0, 4000)) : body, truncated);
	}

	/** JSON 输入只接受整数，避免浮点截断或字符串隐式转换。 */
	static long positive(Object value) {
		if (!(value instanceof Integer || value instanceof Long) || ((Number) value).longValue() < 1)
			throw invalid();
		return ((Number) value).longValue();
	}

	static int page(Map<String, Object> args) {
		long page = positive(args.getOrDefault("page", 1));
		if (page > PageRequest.MAX_PAGE)
			throw invalid();
		return (int) page;
	}

	static String id(Map<String, Object> args, String key) {
		return UuidIdentifier.normalize(text(args.get(key), 36));
	}

	/** 可选目标必须与预期版本配对出现，缺失时统一映射为无目标。 */
	private static String optionalId(Map<String, Object> args, String resource) {
		boolean present = args.containsKey(resource + "Id");
		if (present != args.containsKey(resource + "Version"))
			throw invalid();
		return present ? id(args, resource + "Id") : "";
	}

	private static long optionalVersion(Map<String, Object> args, String resource) {
		String key = resource + "Version";
		return args.containsKey(key) ? positive(args.get(key)) : 0;
	}

	private static Map<String, String> fields(Object raw) {
		if (!(raw instanceof Map<?, ?> values) || values.size() > 32)
			throw invalid();
		Map<String, String> fields = new HashMap<>();
		for (var entry : values.entrySet()) {
			String name = text(entry.getKey(), 64);
			if (name.isBlank())
				throw invalid();
			fields.put(name, text(entry.getValue(), 2000));
		}
		return Map.copyOf(fields);
	}

	static String text(Object value, int limit) {
		if (!(value instanceof String text) || text.length() > limit || text.indexOf(0) >= 0)
			throw invalid();
		return text;
	}

	static BusinessException invalid() {
		return new BusinessException(422, "MCP_INVALID_ARGUMENTS", "请核对工具名称、字段、值类型和范围");
	}

}
