package io.ontoaxis.aip.service.impl;

import java.util.Collections;
import java.util.Map;

import io.ontoaxis.aip.repository.impl.JooqChatRepository;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.service.FunctionRegistry;
import io.ontoaxis.object.dto.LinkInstanceDTO;
import io.ontoaxis.object.dto.ObjectInstanceDTO;
import io.ontoaxis.object.dto.ObjectQueryDTO;
import io.ontoaxis.object.service.LinkInstanceReader;
import io.ontoaxis.object.service.ObjectInstanceReader;

import org.springframework.stereotype.Service;

/**
 * 以本人身份调用已有的查询和函数入口，不把结果写入会话或交给模型。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ChatToolService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ChatToolService.class);

	private final JooqChatRepository jooqChatRepository;

	private final ObjectInstanceReader objectInstanceReader;

	private final LinkInstanceReader linkInstanceReader;

	private final FunctionRegistry functionRegistry;

	/**
	 * @param jooqChatRepository 当前访问者的会话归属
	 * @param objectInstanceReader 对象实例读取入口
	 * @param linkInstanceReader 关系实例读取入口
	 * @param functionRegistry 只读函数执行入口
	 */
	public ChatToolService(JooqChatRepository jooqChatRepository, ObjectInstanceReader objectInstanceReader,
			LinkInstanceReader linkInstanceReader, FunctionRegistry functionRegistry) {
		this.jooqChatRepository = jooqChatRepository;
		this.objectInstanceReader = objectInstanceReader;
		this.linkInstanceReader = linkInstanceReader;
		this.functionRegistry = functionRegistry;
	}

	/**
	 * @param actor 当前执行人
	 * @param id 会话标识
	 * @param typeId 对象类型
	 * @param query 对象过滤条件
	 * @return 与对象浏览器一致的可见实例
	 */
	public AccessPage<ObjectInstanceDTO> objects(AuthenticatedIdentity actor, String id, String typeId,
			ObjectQueryDTO query) {
		this.jooqChatRepository.loadChatSummary(actor, id);
		limit(query.pageSize());
		LOG.debug("会话工具查询对象 page={} filters={}", query.page(), query.filters().size());
		return this.objectInstanceReader.query(actor, typeId, query);
	}

	/**
	 * @param actor 当前执行人
	 * @param id 会话标识
	 * @param typeId 关联类型
	 * @param objectId 可选端点对象
	 * @param page 页码
	 * @param size 每页条数
	 * @return 当前有效的双向关联
	 */
	public AccessPage<LinkInstanceDTO> links(AuthenticatedIdentity actor, String id, String typeId, String objectId,
			int page, int size) {
		this.jooqChatRepository.loadChatSummary(actor, id);
		limit(size);
		if (typeId.isBlank() || (!objectId.isEmpty() && objectId.isBlank()))
			throw new BusinessException(422, "CHAT_TOOL_SCOPE", "请选择有效的关联类型及对象");
		LOG.debug("会话工具查询关联 page={} byEndpoint={}", page, !objectId.isEmpty());
		return this.linkInstanceReader.instances(actor, typeId, objectId, false, false, page, size);
	}

	/**
	 * @param actor 当前执行人
	 * @param id 会话标识
	 * @param functionId 已发布函数
	 * @param release 发布序号
	 * @param inputs 标量及列表输入
	 * @param sets 按函数声明的类型执行集合查询
	 * @return 指定版本的计算结果
	 */
	public LogicResultDTO function(AuthenticatedIdentity actor, String id, String functionId, long release,
			Map<String, String> inputs, Map<String, ObjectQueryDTO> sets) {
		this.jooqChatRepository.loadChatSummary(actor, id);
		if (release < 1 || inputs.size() + sets.size() > 24 || !Collections.disjoint(inputs.keySet(), sets.keySet()))
			throw new BusinessException(422, "CHAT_FUNCTION_INPUT", "请核对函数版本和参数");
		LOG.debug("会话工具执行已发布函数 release={} inputs={} objectSets={}", release, inputs.size(), sets.size());
		return this.functionRegistry.execute(actor, functionId, release, inputs, LogicCaller.AIP, sets);
	}

	/**
	 * @param size 会话工具每次最多展示二十条明细
	 */
	private void limit(int size) {
		if (size < 1 || size > 20)
			throw new BusinessException(422, "CHAT_TOOL_LIMIT", "请每页最多查询 20 条明细");
	}

}
