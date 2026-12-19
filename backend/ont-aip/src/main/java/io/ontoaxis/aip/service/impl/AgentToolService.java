package io.ontoaxis.aip.service.impl;

import java.util.ArrayList;
import io.ontoaxis.object.dto.ObjectSetStepDTO;
import io.ontoaxis.object.enums.ObjectSetOperator;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.pagination.PageRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.ontoaxis.aip.dto.AgentObjectCitationDTO;
import io.ontoaxis.aip.dto.AgentObjectSampleDTO;
import io.ontoaxis.aip.dto.AgentToolDTO;
import io.ontoaxis.aip.dto.AgentVariableDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.logic.dto.LogicInputDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.logic.service.LogicCatalogReader;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.ActionTypeReader;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectInstanceReader;
import io.ontoaxis.object.service.SavedObjectSetReader;

import org.springframework.stereotype.Service;

/**
 * 执行定义内声明的只读操作。对象集合固定版本，结果限制在调用方可见范围。 动作只查签名，此处不依赖任何写入服务。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class AgentToolService {

	private final AgentAccess agentAccess;

	private final LogicCatalogReader logicCatalogReader;

	private final FunctionRegistry functionRegistry;

	private final ObjectInstanceReader objectInstanceReader;

	private final LinkInstanceReader linkInstanceReader;

	private final SavedObjectSetReader savedObjectSetReader;

	private final ActionTypeReader actionTypeReader;

	/**
	 * @param agentAccess 运行时权限
	 * @param logicCatalogReader 版本签名
	 * @param functionRegistry 只读计算
	 * @param objectInstanceReader 实例
	 * @param linkInstanceReader 关联
	 * @param savedObjectSetReader 固定集合
	 * @param actionTypeReader 动作参数
	 */
	public AgentToolService(AgentAccess agentAccess, LogicCatalogReader logicCatalogReader,
			FunctionRegistry functionRegistry, ObjectInstanceReader objectInstanceReader,
			LinkInstanceReader linkInstanceReader, SavedObjectSetReader savedObjectSetReader,
			ActionTypeReader actionTypeReader) {
		this.agentAccess = agentAccess;
		this.logicCatalogReader = logicCatalogReader;
		this.functionRegistry = functionRegistry;
		this.objectInstanceReader = objectInstanceReader;
		this.linkInstanceReader = linkInstanceReader;
		this.savedObjectSetReader = savedObjectSetReader;
		this.actionTypeReader = actionTypeReader;
	}

	/** 仅传递输入名称和类型，不外发函数定义、测试用例或动作默认值。 */
	List<String> signature(AuthenticatedIdentity actor, AgentToolDTO tool) {
		return switch (tool.kind()) {
			case "OBJECT" -> {
				requireObjectReadAccess(actor);
				yield List.of("query");
			}
			case "LINK" -> {
				requireObjectReadAccess(actor);
				this.agentAccess.require(actor, "object:link:read");
				yield List.of("objectId");
			}
			case "FUNCTION", "CONTEXT_FUNCTION" ->
				inputs(actor, tool).stream().map(field -> field.name() + ":" + field.type()).toList();
			case "ACTION" -> {
				requireObjectReadAccess(actor);
				this.agentAccess.require(actor, "object:action:read", "object:action:execute", "object:link:read");
				var current = this.actionTypeReader.availableDetail(actor, tool.refId(), 0);
				if (current.version() != tool.version() || "DEPRECATED".equals(current.definition().status()))
					throw invalid();
				yield current.definition().parameters();
			}
			case "STATE" -> List.of("name", "value");
			case "CLARIFY" -> List.of("question");
			default -> throw invalid();
		};
	}

	/** 运行时按固定版本读取，不接受模型提供的集合标识或表达式。 */
	ObjectQueryDTO scope(AuthenticatedIdentity actor, AgentVariableDTO variable) {
		requireObjectReadAccess(actor);
		this.agentAccess.require(actor, "object:set:read");
		var set = this.savedObjectSetReader.detail(actor, variable.setId(), variable.setVersion());
		if (!set.summary().typeId().equalsIgnoreCase(variable.objectTypeId())
				|| set.summary().version() != variable.setVersion())
			throw invalid();
		return set.query();
	}

	/**
	 * 对象查询最多 31 步。预留静态成员匹配和与固定范围取交集的两步。
	 * @param scope 将被助手回写的原始查询
	 */
	static void checkWritebackRange(ObjectQueryDTO scope) {
		if (scope.expression().size() > 29)
			throw new BusinessException(422, "AGENT_SET_EXPRESSION_LIMIT", "启用集合回写时原集合最多支持 29 步，请简化集合条件");
	}

	/**
	 * 只允许在已授权的初始集合内缩小本轮范围。显式空列表不能退回整个集合。
	 * @param scope 固定发布版本定义的授权范围
	 * @param ids 上轮自动输出、引用选择或调试选择
	 * @return 追加静态成员交集的查询
	 */
	ObjectQueryDTO restrict(ObjectQueryDTO scope, List<String> ids) {
		checkWritebackRange(scope);
		if (ids.size() > PageRequest.MAX_PAGE_SIZE)
			throw invalid();
		var members = ids.stream().map(UuidIdentifier::normalize).distinct().toList();
		if (members.size() != ids.size())
			throw invalid();
		var steps = new ArrayList<>(scope.expression());
		steps.add(new ObjectSetStepDTO(ObjectSetOperator.MATCH, "", List.of(), members));
		if (!scope.expression().isEmpty())
			steps.add(new ObjectSetStepDTO(ObjectSetOperator.INTERSECT, "", List.of(), null));
		return new ObjectQueryDTO(scope.search(), scope.filters(), scope.sort(), scope.descending(), 1,
				PageRequest.MAX_PAGE_SIZE, List.copyOf(steps), scope.keyword());
	}

	/**
	 * 集合回写使用完整成员，不能把前五条外发样例当成全部结果。
	 * @param actor 运行人
	 * @param sample 已经交付前复核的查询来源
	 * @return 完整可见标识，超过单页限制时拒绝截断
	 */
	List<String> output(AuthenticatedIdentity actor, AgentObjectSampleDTO sample) {
		var q = sample.query();
		var full = new ObjectQueryDTO(q.search(), q.filters(), q.sort(), q.descending(), 1, PageRequest.MAX_PAGE_SIZE,
				q.expression(), q.keyword());
		var rows = this.objectInstanceReader.query(actor, sample.typeId(), full);
		if (rows.total() > PageRequest.MAX_PAGE_SIZE)
			throw new BusinessException(422, "AGENT_SET_LIMIT", "回写结果超过 " + PageRequest.MAX_PAGE_SIZE + " 个对象，请缩小查询范围");
		var ids = rows.items().stream().map(item -> item.id()).toList();
		if (rows.total() != ids.size() || !Long.valueOf(rows.total()).equals(sample.modelData().get("total"))
				|| !ids.stream().limit(5).toList().equals(sample.citations().stream().map(item -> item.id()).toList()))
			throw new BusinessException(409, "AGENT_SAMPLE_CHANGED", "对象检索结果已变化，请重新提问");
		return ids;
	}

	/**
	 * 回写目标可能比来源更窄，按目标固定范围求交集，不能扩大模型及函数的输入。
	 * @param actor 运行人
	 * @param target 目标集合变量
	 * @param base 已核验的初始查询
	 * @param ids 来源完整成员
	 * @return 目标范围内仍可见的成员
	 */
	List<String> intersection(AuthenticatedIdentity actor, AgentVariableDTO target, ObjectQueryDTO base,
			List<String> ids) {
		if (ids.isEmpty())
			return List.of();
		return this.objectInstanceReader.query(actor, target.objectTypeId(), restrict(base, ids))
			.items()
			.stream()
			.map(item -> item.id())
			.toList();
	}

	/** 可见的集合变量按固定集合取样，保留原有筛选、排序和成员限制。 */
	AgentObjectSampleDTO sample(AuthenticatedIdentity actor, AgentVariableDTO variable, ObjectQueryDTO scope,
			List<String> selected) {
		var query = new ObjectQueryDTO(scope.search(), scope.filters(), scope.sort(), scope.descending(), 1, 5,
				scope.expression(), scope.keyword());
		return sample(actor, "OBJECT_SET", variable.name(), variable.objectTypeId(), query, selected);
	}

	/** 对象工具仅接受搜索词，类型与返回数量由服务端限定。 */
	AgentObjectSampleDTO search(AuthenticatedIdentity actor, AgentToolDTO tool, Map<String, String> args,
			List<String> selected) {
		var query = new ObjectQueryDTO(optional(args, "query"), List.of(), "", false, 1, 5);
		return sample(actor, "OBJECT", tool.name(), tool.refId(), query, selected);
	}

	/** 对象标题可能包含业务主键。引用留在本地，未选属性时仅向模型提供匹配总数。 */
	private AgentObjectSampleDTO sample(AuthenticatedIdentity actor, String kind, String name, String typeId,
			ObjectQueryDTO query, List<String> selected) {
		requireObjectReadAccess(actor);
		var rows = this.objectInstanceReader.query(actor, typeId, query);
		var citations = rows.items()
			.stream()
			.map(item -> new AgentObjectCitationDTO(typeId, item.id(), item.title(), kind, name, rows.total()))
			.toList();
		Map<String, Object> data = selected.isEmpty() ? Map.of("total", rows.total()) : Map.of("total", rows.total(),
				"items", rows.items().stream().map(item -> fields(item.properties(), selected)).toList());
		return new AgentObjectSampleDTO(kind, name, typeId, query, List.copyOf(selected), data, citations);
	}

	/** 模型往返期间对象、范围或字段发生变化时，避免再次发送旧值或交付失效的引用。 */
	void recheck(AuthenticatedIdentity actor, AgentObjectSampleDTO previous) {
		var current = sample(actor, previous.kind(), previous.name(), previous.typeId(), previous.query(),
				previous.selected());
		if (!current.equals(previous))
			throw new BusinessException(409, "AGENT_SAMPLE_CHANGED", "对象检索结果已变化，请重新提问");
	}

	/** 本轮允许的字段与实际可见字段取交集。 */
	private Map<String, String> fields(Map<String, String> values, List<String> selected) {
		Map<String, String> result = new LinkedHashMap<>();
		for (String name : selected)
			if (values.containsKey(name))
				result.put(name, values.get(name));
		return result;
	}

	/** 参数只允许使用定义指定的工具，筛选值不拼入语句。 */
	Object read(AuthenticatedIdentity actor, AgentToolDTO tool, Map<String, String> args, Map<String, String> values,
			Map<String, ObjectQueryDTO> sets, String question) {
		return switch (tool.kind()) {
			case "LINK" -> {
				requireObjectReadAccess(actor);
				this.agentAccess.require(actor, "object:link:read");
				var rows = this.linkInstanceReader.instances(actor, tool.refId(), optional(args, "objectId"), false,
						false, 1, 1);
				// 关联端点的标题可能包含业务键，未取得端点属性授权时仅返回可见数量。
				yield Map.of("total", rows.total());
			}
			case "FUNCTION", "CONTEXT_FUNCTION" -> calculate(actor, tool, args, values, sets, question);
			default -> throw invalid();
		};
	}

	/** 固定变量按名称绑定，模型不能替换它们。 */
	private String calculate(AuthenticatedIdentity actor, AgentToolDTO tool, Map<String, String> args,
			Map<String, String> values, Map<String, ObjectQueryDTO> sets, String question) {
		Map<String, String> remaining = new LinkedHashMap<>(args);
		Map<String, String> fields = new LinkedHashMap<>();
		Map<String, ObjectQueryDTO> queries = new LinkedHashMap<>();
		for (LogicInputDTO input : inputs(actor, tool)) {
			String name = input.name();
			if ("OBJECT_SET".equals(input.type())) {
				if (!sets.containsKey(name))
					throw invalid();
				queries.put(name, sets.get(name));
			}
			else if (values.containsKey(name))
				fields.put(name, values.get(name));
			else if ("question".equals(name))
				fields.put(name, question);
			else if (remaining.containsKey(name))
				fields.put(name, remaining.remove(name));
			else
				throw invalid();
		}
		if (!remaining.isEmpty())
			throw invalid();
		return this.functionRegistry.execute(actor, tool.refId(), tool.version(), fields, LogicCaller.AIP, queries)
			.value();
	}

	/** 函数的签名与执行使用同一发布号。 */
	List<LogicInputDTO> inputs(AuthenticatedIdentity actor, AgentToolDTO tool) {
		this.agentAccess.require(actor, "logic:function:read", "logic:function:execute");
		return this.logicCatalogReader.detail(actor, tool.refId(), tool.version()).definition().inputs();
	}

	private void requireObjectReadAccess(AuthenticatedIdentity actor) {
		this.agentAccess.require(actor, "object:type:read", "object:instance:read");
	}

	private String optional(Map<String, String> args, String name) {
		if (args.isEmpty())
			return "";
		if (args.size() != 1 || !args.containsKey(name) || args.get(name).length() > 128)
			throw invalid();
		return args.get(name);
	}

	private BusinessException invalid() {
		return new BusinessException(422, "AGENT_BINDING", "请检查工具、输入名称、对象集合和发布版本");
	}

}
