package io.ontoaxis.wiki.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.wiki.dto.WikiCandidateDTO;
import io.ontoaxis.wiki.dto.WikiCandidateResultDTO;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiOriginDTO;
import io.ontoaxis.wiki.dto.WikiSourceDTO;
import io.ontoaxis.wiki.enums.WikiSourceKind;
import io.ontoaxis.wiki.repository.impl.JooqWikiRepository;
import io.ontoaxis.wiki.service.WikiService;

import org.springframework.stereotype.Service;

/**
 * 用户选取资料后手工整理或明确授权一次提炼。模型仅生成正文，权限、状态及引用由服务端决定。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class WikiCandidateService {

	private static final SafeLogger LOG = SafeLogger.getLogger(WikiCandidateService.class);

	private static final String PROMPT = "请将资料与补充整理为简洁中文知识草稿。仅输出 Markdown 正文，标明适用范围、证据和不确定性。"
			+ "模型答复不得当作已确认事实，禁止推断处理已成功。案例应区分问题、事实、诊断、动作、实际结果与局限。不要输出凭据和个人敏感信息。";

	private final JooqWikiRepository jooqWikiRepository;

	private final WikiService wikiService;

	private final TextModelGateway textModelGateway;

	/**
	 * @param jooqWikiRepository 来源查重
	 * @param wikiService 来源复核和草稿提交
	 * @param textModelGateway 已注册的模型
	 */
	public WikiCandidateService(JooqWikiRepository jooqWikiRepository, WikiService wikiService,
			TextModelGateway textModelGateway) {
		this.jooqWikiRepository = jooqWikiRepository;
		this.wikiService = wikiService;
		this.textModelGateway = textModelGateway;
	}

	/**
	 * @param actor 当前用户
	 * @param kind 来源类型
	 * @param sourceId 原业务记录标识
	 * @param text 手工输入材料
	 * @return 用户将要使用的实际材料
	 */
	public WikiSourceDTO source(AuthenticatedIdentity actor, String kind, String sourceId, String text) {
		WikiValidation.text(text, 12000);
		if (WikiSourceKind.TEXT.name().equals(kind)) {
			if (!sourceId.isEmpty() || text.isBlank())
				throw WikiValidation.invalid("请仅填写粘贴资料");
			return new WikiSourceDTO(text, 0, List.of());
		}
		if (!text.isEmpty() || !List.of("CHAT", "ACTION", "LOGIC").contains(kind))
			throw WikiValidation.invalid("请选择单一有效来源");
		var source = this.wikiService.source(actor, kind, UuidIdentifier.normalize(sourceId));
		WikiValidation.text(source.excerpt(), 12000);
		if (source.excerpt().isBlank() || source.version() < 1)
			throw WikiValidation.invalid("请选择已完成且有内容的来源");
		return source;
	}

	/**
	 * 在外部调用前检查授权、来源、重复和冲突。调用完成后在独立写事务中再次复核。
	 * @param actor 当前用户
	 * @param request 已选择材料及模型
	 * @return 已有词条或新草稿
	 */
	public WikiCandidateResultDTO candidate(AuthenticatedIdentity actor, WikiCandidateDTO request) {
		var source = source(actor, request.kind(), request.sourceId(), request.text());
		if (source.version() != request.sourceVersion())
			throw new BusinessException(409, "WIKI_SOURCE_CHANGED", "来源版本已变化，请重新预览");
		boolean model = !request.model().isEmpty();
		if (model != request.confirmed() || model == request.providerId().isEmpty()
				|| model != (request.providerVersion() > 0))
			throw WikiValidation.invalid("请核对模型、配置版本和本次外发授权");
		WikiValidation.text(request.notes(), 4000);
		var origin = new WikiOriginDTO(request.kind(),
				"TEXT".equals(request.kind()) ? fingerprint(request.text())
						: UuidIdentifier.normalize(request.sourceId()),
				source.version(), UUID.randomUUID().toString(), request.providerId(), request.model(),
				request.providerVersion(), model ? 1 : 0, Instant.now());
		var existing = this.jooqWikiRepository.duplicate(actor, origin);
		if (existing.isPresent()) {
			LOG.debug("复用知识来源 kind={} batchId={}", origin.kind(), origin.batchId());
			return new WikiCandidateResultDTO(this.wikiService.detail(actor, existing.get(), 0), true);
		}
		this.wikiService.checkTitle(actor, request.title());
		String body = model ? generate(request, source, origin.batchId())
				: source.excerpt() + (request.notes().isBlank() ? "" : "\n\n用户补充\n\n" + request.notes());
		String label = switch (WikiSourceKind.valueOf(request.kind())) {
			case TEXT -> "粘贴资料";
			case CHAT -> "会话消息";
			case ACTION -> "动作执行记录";
			case LOGIC -> "函数运行记录";
		};
		var definition = new WikiDefinitionDTO(request.title().strip(), request.topic().strip(), request.category(),
				body, List.of(), "", label + (model ? "（模型提炼，待核实）" : "（人工整理）"), "", "", List.of());
		return this.wikiService.store(actor, definition, origin, source);
	}

	/**
	 * @param request 显式授权的模型和补充内容
	 * @param source 用户已预览的摘录
	 * @param batchId 本次提炼批次
	 * @return 不可信的普通正文
	 */
	private String generate(WikiCandidateDTO request, WikiSourceDTO source, String batchId) {
		LOG.debug("开始提炼知识 kind={} providerVersion={} batchId={}", request.kind(), request.providerVersion(), batchId);
		try {
			var result = this.textModelGateway
				.open(request.providerId(), request.providerVersion(), request.model(), PROMPT)
				.apply(Map.of("资料", source.excerpt(), "补充", request.notes(), "标题", request.title(), "主题",
						request.topic(), "类别", request.category()));
			if (result == null || result.isBlank() || result.length() > 8192 || result.indexOf(0) >= 0)
				throw new BusinessException(502, "MODEL_INVALID", "模型未返回可用的草稿正文");
			return result;
		}
		catch (BusinessException ex) {
			if ("MODEL_INVALID".equals(ex.code()))
				LOG.warn("提炼知识失败 stage=model kind={} batchId={} code={}", request.kind(), batchId, ex.code(), ex);
			else
				LOG.debug("提炼知识未完成 stage=model kind={} batchId={} code={}", request.kind(), batchId, ex.code());
			throw ex;
		}
	}

	/**
	 * @param text 粘贴材料
	 * @return 去除首尾空白后用于同一负责人内查重的指纹
	 */
	private String fingerprint(String text) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(text.strip().getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("缺少 SHA-256 支持", exception);
		}
	}

}
