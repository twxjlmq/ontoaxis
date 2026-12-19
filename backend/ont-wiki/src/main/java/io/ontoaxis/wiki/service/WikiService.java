package io.ontoaxis.wiki.service;

import java.util.Set;
import java.util.List;
import java.util.Map;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiEmbeddingDTO;
import io.ontoaxis.wiki.dto.WikiChunkDTO;
import io.ontoaxis.wiki.dto.WikiScoreDTO;
import io.ontoaxis.wiki.dto.WikiSnippetDTO;
import io.ontoaxis.wiki.dto.WikiSourceDTO;
import io.ontoaxis.wiki.dto.WikiOriginDTO;
import io.ontoaxis.wiki.dto.WikiCandidateResultDTO;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.dto.WikiSearchDTO;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import io.ontoaxis.wiki.enums.WikiCommand;

/**
 * 知识管理和授权检索。问答只能使用 search 和 citation，历史版本仅供管理端显式查阅。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface WikiService {

	/**
	 * @param actor 当前请求人
	 * @param selected 排名前十的候选得分
	 * @param term 关键词，用于尚未建立分块索引的 PDF 定位
	 * @return 按词条标识索引的生效版本摘录
	 */
	Map<String, WikiSnippetDTO> snippets(AuthenticatedIdentity actor, List<WikiScoreDTO> selected, String term);

	/**
	 * @param actor 当前请求主体
	 * @param query 查询词
	 * @param embedding 可选的查询向量
	 * @return 通过来源与关联授权的候选得分
	 */
	List<WikiScoreDTO> candidates(AuthenticatedIdentity actor, String query, WikiEmbeddingDTO embedding);

	/**
	 * @param actor 负责人
	 * @param id 词条标识
	 * @param release 建立向量依据的正式版本
	 * @param chunks 按原文顺序排列的同模型嵌入片段
	 */
	void index(AuthenticatedIdentity actor, String id, long release, List<WikiChunkDTO> chunks);

	/**
	 * @param actor 请求人
	 * @param title 候选标题，检查当前可见项中是否已有同名条目
	 */
	void checkTitle(AuthenticatedIdentity actor, String title);

	/**
	 * @param actor 当前负责人
	 * @param kind 业务来源类型
	 * @param sourceId 原始记录标识
	 * @return 已复核授权及引用的来源
	 */
	WikiSourceDTO source(AuthenticatedIdentity actor, String kind, String sourceId);

	/**
	 * @param actor 当前负责人
	 * @param definition 生成内容
	 * @param origin 固定来源及生成批次
	 * @param source 用户选择的原始摘要
	 * @return 新草稿或同一来源已有词条
	 */
	WikiCandidateResultDTO store(AuthenticatedIdentity actor, WikiDefinitionDTO definition, WikiOriginDTO origin,
			WikiSourceDTO source);

	/**
	 * @param actor 当前请求主体
	 * @param q 关键词
	 * @param limit 最大词条数
	 * @return 仍有权使用的当前发布版本
	 */
	List<WikiDetailDTO> search(AuthenticatedIdentity actor, String q, int limit);

	/**
	 * @param actor 访问者
	 * @param id 词条标识
	 * @param release 引用版本
	 * @return 仍可用于回答的确切发布版本
	 */
	WikiDetailDTO citation(AuthenticatedIdentity actor, String id, long release);

	/**
	 * @param actor 访问者
	 * @param request 目录筛选
	 * @param page 页码
	 * @param size 每页数量
	 * @return 可见词条及总量
	 */
	AccessPage<WikiSummaryDTO> list(AuthenticatedIdentity actor, WikiSearchDTO request, int page, int size);

	/**
	 * @param actor 访问者
	 * @return 可见目录
	 */
	List<String> topics(AuthenticatedIdentity actor);

	/**
	 * @param actor 访问者
	 * @param id 词条标识
	 * @param release 序号，零为工作定义
	 * @return 可见的词条详情
	 */
	WikiDetailDTO detail(AuthenticatedIdentity actor, String id, long release);

	/**
	 * @param actor 访问者
	 * @param id 词条标识
	 * @param page 页码
	 * @param size 每页数量
	 * @return 可见发布历史
	 */
	AccessPage<WikiSummaryDTO> history(AuthenticatedIdentity actor, String id, int page, int size);

	/**
	 * @param actor 负责人
	 * @param id 词条标识，新增时传空串
	 * @param version 预期工作版本
	 * @param definition 工作内容
	 * @return 保存后的工作版本
	 */
	WikiDetailDTO save(AuthenticatedIdentity actor, String id, long version, WikiDefinitionDTO definition);

	/**
	 * @param actor 负责人
	 * @param id 词条标识
	 * @param version 预期工作版本
	 * @param command 审核或发布操作
	 * @param comment 操作意见
	 * @return 处理后的详情
	 */
	WikiDetailDTO transition(AuthenticatedIdentity actor, String id, long version, WikiCommand command, String comment);

	/**
	 * @param actor 负责人
	 * @param id 词条标识
	 * @param version 预期工作版本
	 */
	void delete(AuthenticatedIdentity actor, String id, long version);

	/**
	 * 按生效版本的标题搜索，不能通过命中数反查来源原件。
	 * @param actor 当前执行人
	 * @param query 标题关键词
	 * @param versions 允许的「词条标识:发布序号」，空集合不授权，个人调用传 null
	 * @param page 从一开始的页码
	 * @param size 单页条数
	 * @return 已核验来源和相关资源的正式知识摘要
	 */
	AccessPage<WikiSummaryDTO> searchTitles(AuthenticatedIdentity actor, String query, Set<String> versions, int page,
			int size);

}
