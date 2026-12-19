package io.ontoaxis.aip.service.impl;

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import io.ontoaxis.aip.dto.EvalModelDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.llm.service.TextModelGateway;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.service.LogicDraftValidator;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 只生成可审核的函数定义。生成时不调用函数，不创建草稿或发布版本。 保存、测试和发布分别由 Logic 原有入口处理。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class EvalFunctionSuggestionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(EvalFunctionSuggestionService.class);

	private static final String PROMPT = """
			你是评估函数设计者。按照 instructions 设计确定性评分规则。只输出单个 JSON 对象，不要代码、Markdown 或额外字段。
			函数有 actual 实测值与 expected 参考值，类型均由 inputType 指定，不返回输入定义。最后一步必须依赖 actual 并返回 outputType。
			code 和步骤名均为字母开头的英文标识符（可含数字下划线），最长64。步骤名不能重复。块数1到12。提供1到4组有代表性的合成测试，尽量覆盖通过和失败。
			仅使用以下运算：VALUE(x)，数字 ADD/SUBTRACT/MULTIPLY/DIVIDE/MIN/MAX/ROUND(数字,位数)，
			同类型比较 EQ/GT/GTE/LT/LTE，布尔 AND/OR/NOT，IF(条件,真值,假值)，文本 TRIM/UPPER/LOWER/CONCAT。
			参数 kind 只能为 REF（输入或已定义的步骤名）、NUMBER、BOOLEAN、STRING。value 和所有测试值一律用字符串，布尔值为 "true" 或 "false"。
			示例结构（示例规则不限制用户需求）：
			{"code":"CheckMatch","name":"相同","description":"比较内容","blocks":[{"name":"equal","operator":"EQ","arguments":[{"kind":"REF","value":"actual"},{"kind":"REF","value":"expected"}]}],"tests":[{"name":"相同","inputs":{"actual":"x","expected":"x"},"expected":"true"}]}
			""";

	private final AgentAccess access;

	private final TextModelGateway models;

	private final LogicDraftValidator validator;

	/**
	 * @param access 授权检查
	 * @param models 注册模型
	 * @param validator 发布时共用的定义校验
	 */
	public EvalFunctionSuggestionService(AgentAccess access, TextModelGateway models, LogicDraftValidator validator) {
		this.access = access;
		this.models = models;
		this.validator = validator;
	}

	/**
	 * @param actor 当前编辑人
	 * @param model 指定注册模型和配置版本
	 * @param instructions 允许外发的判分说明
	 * @param inputType 输入类型，默认文本
	 * @param outputType 指定的布尔或数值输出
	 * @param confirmed 是否确认外发
	 * @return 通过静态校验、尚未保存的 Logic 定义
	 */
	@Transactional(propagation = Propagation.NEVER)
	public LogicDefinitionDTO suggest(AuthenticatedIdentity actor, EvalModelDTO model, String instructions,
			String inputType, String outputType, boolean confirmed) {
		requireAuthor(actor);
		String input = inputType == null ? "STRING" : inputType;
		if (!confirmed || instructions == null || instructions.isBlank() || instructions.length() > 1200
				|| instructions.indexOf(0) >= 0 || !Set.of("STRING", "NUMBER").contains(input)
				|| !("BOOLEAN".equals(outputType) || "NUMBER".equals(outputType))) {
			LOG.warn("评估函数生成条件无效 confirmed={}", confirmed);
			throw EvalSuiteRules.invalid("请检查判分说明、输入输出类型并确认本次外发");
		}
		LOG.info("开始生成评估函数 version={} input={} output={}", model.providerVersion(), input, outputType);
		try {
			String reply = open(model)
				.apply(Map.of("instructions", instructions, "inputType", input, "outputType", outputType));
			requireAuthor(actor);
			open(model);
			LogicDefinitionDTO definition = EvalFunctionDraft.parse(reply, input, outputType);
			this.validator.validate(actor, definition);
			LOG.info("生成评估函数完成 blocks={} tests={}", definition.blocks().size(), definition.tests().size());
			return definition;
		}
		catch (BusinessException failure) {
			LOG.warn("生成评估函数失败 code={}", failure.code(), failure);
			throw failure;
		}
	}

	/** 签名、模型可用性及所属版本在模型返回后需仍然有效。 */
	private Function<Map<String, String>, String> open(EvalModelDTO model) {
		return this.models.open(model.providerId(), model.providerVersion(), model.model(), PROMPT);
	}

	/** 同时具备至少一种目标的编辑权限和创建函数的资格，发布时另行授权。 */
	private void requireAuthor(AuthenticatedIdentity actor) {
		Set<String> permissions = this.access.evaluationPermissions(actor);
		EvalSuiteRules.requireSuggestionAuthor(permissions);
		if (!permissions.containsAll(Set.of("logic:function:read", "logic:function:create")))
			throw new BusinessException(403, "EVAL_FUNCTION_DENIED", "需要 Logic 函数查看及创建权限");
	}

}
