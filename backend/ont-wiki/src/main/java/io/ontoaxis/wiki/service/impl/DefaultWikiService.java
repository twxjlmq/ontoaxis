package io.ontoaxis.wiki.service.impl;

import java.util.Set;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.pagination.PageRequest;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiEmbeddingDTO;
import io.ontoaxis.wiki.dto.WikiChunkDTO;
import io.ontoaxis.wiki.dto.WikiScoreDTO;
import io.ontoaxis.wiki.dto.WikiSnippetDTO;
import io.ontoaxis.wiki.dto.WikiSourceDTO;
import io.ontoaxis.wiki.dto.WikiOriginDTO;
import io.ontoaxis.wiki.dto.WikiCandidateResultDTO;
import io.ontoaxis.wiki.service.WikiSourceReader;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;
import io.ontoaxis.wiki.dto.WikiSearchDTO;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import io.ontoaxis.wiki.enums.WikiCategory;
import io.ontoaxis.wiki.enums.WikiCommand;
import io.ontoaxis.wiki.enums.WikiStatus;
import io.ontoaxis.wiki.repository.impl.JooqWikiRepository;
import io.ontoaxis.wiki.security.WikiAccess;
import io.ontoaxis.wiki.service.WikiReferenceResolver;
import io.ontoaxis.wiki.service.WikiService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 知识条目工作版本与生效版本分离。审核中的修订不覆盖旧发布，授权变化实时作用于所有读取路径。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultWikiService implements WikiService {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultWikiService.class);

	private final JooqWikiRepository jooqWikiRepository;

	private final WikiAccess wikiAccess;

	private final WikiReferenceResolver wikiReferenceResolver;

	private final WikiSourceReader wikiSourceReader;

	/**
	 * @param jooqWikiRepository 词条和发布快照
	 * @param wikiAccess 请求授权
	 * @param wikiReferenceResolver 业务引用可见性
	 * @param wikiSourceReader 业务来源可见性
	 */
	public DefaultWikiService(JooqWikiRepository jooqWikiRepository, WikiAccess wikiAccess,
			WikiReferenceResolver wikiReferenceResolver, WikiSourceReader wikiSourceReader) {
		this.jooqWikiRepository = jooqWikiRepository;
		this.wikiAccess = wikiAccess;
		this.wikiReferenceResolver = wikiReferenceResolver;
		this.wikiSourceReader = wikiSourceReader;
	}

	@Override
	@Transactional(readOnly = true)
	public Map<String, WikiSnippetDTO> snippets(AuthenticatedIdentity actor, List<WikiScoreDTO> selected, String term) {
		this.wikiAccess.requireRead(actor);
		if (selected.isEmpty())
			return Map.of();
		if (selected.size() > 10)
			throw WikiValidation.invalid("最多读取十条知识摘录");
		return this.jooqWikiRepository.snippets(actor, selected, term, visibility(actor));
	}

	@Override
	@Transactional(readOnly = true)
	public List<WikiScoreDTO> candidates(AuthenticatedIdentity actor, String query, WikiEmbeddingDTO embedding) {
		if (embedding == null)
			this.wikiAccess.requireRead(actor);
		else
			this.wikiAccess.requireModel(actor, false);
		return this.jooqWikiRepository.candidates(actor, query, embedding, visibility(actor));
	}

	@Override
	@Transactional
	public void index(AuthenticatedIdentity actor, String id, long release, List<WikiChunkDTO> chunks) {
		this.wikiAccess.requireModel(actor, true);
		citation(actor, id, release);
		this.jooqWikiRepository.index(actor, id, release, chunks);
	}

	@Override
	@Transactional(readOnly = true)
	public List<WikiDetailDTO> search(AuthenticatedIdentity actor, String q, int limit) {
		this.wikiAccess.requireRead(actor);
		if (limit < 1 || limit > 20)
			throw WikiValidation.invalid("知识召回条数应为 1 至 20");
		var results = list(actor, new WikiSearchDTO(q, "", "", "", null, true), 1, limit);
		return results.items().stream().map(item -> {
			WikiDetailDTO detail = this.jooqWikiRepository.detail(actor, item.id(), item.release(), true);
			return visible(actor, detail);
		}).toList();
	}

	@Override
	public WikiDetailDTO citation(AuthenticatedIdentity actor, String id, long release) {
		this.wikiAccess.requireRead(actor);
		if (release < 1)
			throw WikiValidation.invalid("请指定引用版本");
		return visible(actor, this.jooqWikiRepository.detail(actor, id, release, true));
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<WikiSummaryDTO> list(AuthenticatedIdentity actor, WikiSearchDTO request, int page, int size) {
		PageRequest.validateSearch(request.q(), page, size);
		WikiValidation.text(request.q(), 128);
		WikiValidation.text(request.topic(), 100);
		try {
			if (!request.category().isEmpty())
				WikiCategory.valueOf(request.category());
			if (!request.status().isEmpty())
				WikiStatus.valueOf(request.status());
		}
		catch (IllegalArgumentException exception) {
			throw new BusinessException(400, "WIKI_FILTER", "知识类型或状态无效", exception);
		}
		if (request.reference() != null)
			WikiValidation.reference(request.reference());
		LOG.trace("查询知识 published={} page={} size={}", request.published(), page, size);
		return this.jooqWikiRepository.list(actor, request, "", page, size, visibility(actor));
	}

	@Override
	@Transactional(readOnly = true)
	public List<String> topics(AuthenticatedIdentity actor) {
		return this.jooqWikiRepository.topics(actor, visibility(actor));
	}

	@Override
	public WikiDetailDTO detail(AuthenticatedIdentity actor, String id, long release) {
		if (release < 0)
			throw WikiValidation.invalid("发布序号不能为负数");
		return visible(actor, this.jooqWikiRepository.detail(actor, id, release, false));
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<WikiSummaryDTO> history(AuthenticatedIdentity actor, String id, int page, int size) {
		PageRequest.validateSearch("", page, size);
		return this.jooqWikiRepository.list(actor, new WikiSearchDTO("", "", "", "", null, false), id, page, size,
				visibility(actor));
	}

	@Override
	@Transactional
	public WikiDetailDTO save(AuthenticatedIdentity actor, String id, long version, WikiDefinitionDTO definition) {
		WikiValidation.definition(definition);
		if (!visibility(actor).test(null, definition.references()))
			throw WikiValidation.invalid("相关资源不可访问，请重新选择");
		if (id.isEmpty()) {
			if (version != 0)
				throw WikiValidation.invalid("新增知识的工作版本须为零");
			id = this.jooqWikiRepository.insert(actor, definition);
		}
		else {
			var item = expected(actor, id, version);
			if ("PENDING".equals(item.summary().status()))
				throw WikiValidation.invalid("审核中不能编辑");
			if (definition.equals(item.definition()) && !"RETIRED".equals(item.summary().status()))
				return item;
			this.jooqWikiRepository.update(actor, item.summary(), definition, "DRAFT", "UPDATE", "");
		}
		LOG.info("保存知识 articleId={} version={}", id, version + 1);
		return detail(actor, id, 0);
	}

	@Override
	@Transactional
	public WikiDetailDTO transition(AuthenticatedIdentity actor, String id, long version, WikiCommand command,
			String comment) {
		WikiValidation.text(comment, 500);
		var current = expected(actor, id, version);
		var entry = current.summary();
		String status = entry.status();
		String target = switch (command) {
			case SUBMIT -> {
				if (!"DRAFT".equals(status))
					throw WikiValidation.invalid("只能提交草稿");
				if (current.definition().body().isBlank() || current.definition().source().isBlank())
					throw WikiValidation.invalid("请填写正文和来源再提交审核");
				yield "PENDING";
			}
			case REJECT -> {
				if (!"PENDING".equals(status) || comment.isBlank())
					throw WikiValidation.invalid("请为待审核知识填写驳回理由");
				yield "DRAFT";
			}
			case PUBLISH -> {
				if (!"PENDING".equals(status))
					throw WikiValidation.invalid("请先提交审核");
				yield "PUBLISHED";
			}
			case RETIRE -> {
				if (entry.release() < 1 || "RETIRED".equals(status) || "PENDING".equals(status))
					throw WikiValidation.invalid("请选择已发布的知识");
				yield "RETIRED";
			}
		};
		if (command == WikiCommand.SUBMIT || command == WikiCommand.PUBLISH) {
			this.jooqWikiRepository.lockScope(actor);
			this.jooqWikiRepository.checkTitle(actor, id, current.definition().title(), visibility(actor));
		}
		this.jooqWikiRepository.update(actor, entry, current.definition(), target, command.name(), comment);
		LOG.info("知识状态变更 articleId={} operation={} version={}", id, command, version + 1);
		return detail(actor, id, 0);
	}

	@Override
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		var item = expected(actor, id, version);
		var summary = item.summary();
		if ("PENDING".equals(summary.status()) || (summary.release() > 0 && !"RETIRED".equals(summary.status())))
			throw WikiValidation.invalid("请先结束审核或废止已发布知识");
		this.jooqWikiRepository.update(actor, summary, item.definition(), summary.status(), "DELETE", "");
		LOG.info("删除知识 articleId={} version={}", id, version);
	}

	/**
	 * @param actor 操作人
	 * @param id 词条标识
	 * @param version 预期版本
	 * @return 当前可见的工作定义
	 */
	private WikiDetailDTO expected(AuthenticatedIdentity actor, String id, long version) {
		var item = detail(actor, id, 0);
		if (item.summary().version() != version) {
			LOG.debug("知识版本不匹配 articleId={} version={}", id, version);
			throw new BusinessException(409, "WIKI_CONFLICT", "词条已变更，请刷新后重试");
		}
		return item;
	}

	/**
	 * @param actor 操作人
	 * @param item 当前定义或历史版本
	 * @return 全部引用仍然可访问的内容
	 */
	private WikiDetailDTO visible(AuthenticatedIdentity actor, WikiDetailDTO item) {
		if (!visibility(actor).test(item.origin(), item.definition().references())) {
			LOG.debug("知识依赖不可见 articleId={}", item.summary().id());
			throw new BusinessException(404, "WIKI_MISSING", "词条或版本不存在或不可用");
		}
		return item;
	}

	/**
	 * @param actor 当前访问者
	 * @return 同一次查询去重相同引用，不在多个请求之间共享
	 */
	private BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visibility(AuthenticatedIdentity actor) {
		Map<WikiReferenceDTO, Boolean> cache = new HashMap<>();
		Map<WikiOriginDTO, Boolean> sources = new HashMap<>();
		Predicate<WikiReferenceDTO> resource = ref -> cache.computeIfAbsent(ref,
				key -> this.wikiReferenceResolver.canRead(actor, key));
		return (origin, refs) -> refs.stream().allMatch(resource)
				&& (origin == null || sources.computeIfAbsent(origin, key -> canReadSource(actor, key)));
	}

	/**
	 * @param actor 当前请求人
	 * @param origin 固定来源
	 * @return 原始授权及版本均仍有效
	 */
	private boolean canReadSource(AuthenticatedIdentity actor, WikiOriginDTO origin) {
		if ("TEXT".equals(origin.kind()))
			return true;
		try {
			return source(actor, origin.kind(), origin.sourceId()).version() == origin.sourceVersion();
		}
		catch (BusinessException denied) {
			if (denied.status() >= 500)
				throw denied;
			LOG.debug("知识来源不可用 kind={} reason={}", origin.kind(), denied.code());
			return false;
		}
	}

	@Override
	public void checkTitle(AuthenticatedIdentity actor, String title) {
		this.jooqWikiRepository.checkTitle(actor, "", title, visibility(actor));
	}

	@Override
	public WikiSourceDTO source(AuthenticatedIdentity actor, String kind, String sourceId) {
		var source = this.wikiSourceReader.read(actor, kind, sourceId);
		for (var ref : source.evidence()) {
			var item = this.jooqWikiRepository.detail(actor, ref.id(), ref.release(), true);
			if (item.origin() != null)
				throw WikiValidation.invalid("请选取原始依据，不能重复提炼已派生的知识");
			visible(actor, item);
		}
		return source;
	}

	@Override
	@Transactional
	public WikiCandidateResultDTO store(AuthenticatedIdentity actor, WikiDefinitionDTO definition, WikiOriginDTO origin,
			WikiSourceDTO source) {
		WikiValidation.definition(definition);
		if (!"TEXT".equals(origin.kind()) && !source.equals(source(actor, origin.kind(), origin.sourceId()))) {
			LOG.warn("提交知识草稿前来源已变化 kind={} batchId={}", origin.kind(), origin.batchId());
			throw new BusinessException(409, "WIKI_SOURCE_CHANGED", "来源内容已经变化，请重新预览");
		}
		this.jooqWikiRepository.lockScope(actor);
		var existing = this.jooqWikiRepository.duplicate(actor, origin);
		if (existing.isPresent())
			return new WikiCandidateResultDTO(detail(actor, existing.get(), 0), true);
		checkTitle(actor, definition.title());
		String id = this.jooqWikiRepository.insert(actor, definition);
		this.jooqWikiRepository.bind(actor, id, origin);
		LOG.info("知识草稿已生成 articleId={} kind={} batchId={}", id, origin.kind(), origin.batchId());
		return new WikiCandidateResultDTO(detail(actor, id, 0), false);
	}

	@Override
	@Transactional(readOnly = true)
	public AccessPage<WikiSummaryDTO> searchTitles(AuthenticatedIdentity actor, String query, Set<String> versions,
			int page, int size) {
		PageRequest.validateSearch(query, page, size);
		this.wikiAccess.requireRead(actor);
		WikiValidation.text(query, 128);
		return this.jooqWikiRepository.searchTitles(actor, query.strip(), versions, page, size, visibility(actor));
	}

}
