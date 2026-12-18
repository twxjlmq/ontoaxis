package io.ontoaxis.logic.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.logic.dto.LogicAssertionDTO;
import io.ontoaxis.logic.dto.LogicDefinitionDTO;
import io.ontoaxis.logic.dto.LogicDetailDTO;
import io.ontoaxis.logic.dto.LogicEvaluationDTO;
import io.ontoaxis.logic.dto.LogicResultDTO;
import io.ontoaxis.logic.dto.LogicRunDTO;
import io.ontoaxis.logic.enums.LogicCaller;
import io.ontoaxis.logic.security.LogicExecutionAccess;
import io.ontoaxis.logic.service.FunctionRegistry;

import org.springframework.stereotype.Service;

/**
 * 只读计算共用同一解释器。定义读取结束后才开始计算，调用方不能将草稿冒充发布版本。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class DefaultFunctionRegistry implements FunctionRegistry {

	private static final SafeLogger LOG = SafeLogger.getLogger(DefaultFunctionRegistry.class);

	private final LogicCatalogService logicCatalogService;

	private final LogicExecutionAccess logicExecutionAccess;

	private final LogicEngine logicEngine;

	private final LogicRunService logicRunService;

	/**
	 * @param logicCatalogService 不可变版本与草稿读取
	 * @param logicExecutionAccess 实时执行资格
	 * @param logicEngine 受控计算
	 * @param logicRunService 运行历史
	 */
	public DefaultFunctionRegistry(LogicCatalogService logicCatalogService, LogicExecutionAccess logicExecutionAccess,
			LogicEngine logicEngine, LogicRunService logicRunService) {
		this.logicCatalogService = logicCatalogService;
		this.logicExecutionAccess = logicExecutionAccess;
		this.logicEngine = logicEngine;
		this.logicRunService = logicRunService;
	}

	@Override
	public String validateInputs(AuthenticatedIdentity actor, String id, long release, Set<String> names,
			Map<String, String> constants) {
		if (release < 1)
			throw new BusinessException(422, "LOGIC_RELEASE_REQUIRED", "请选择已发布的函数版本");
		this.logicExecutionAccess.requireExecution(actor);
		LogicDefinitionDTO definition = this.logicCatalogService.detail(actor, id, release).definition();
		this.logicEngine.validateInputs(definition, names, constants);
		return definition.outputType();
	}

	@Override
	public LogicResultDTO execute(AuthenticatedIdentity actor, String id, long release, Map<String, String> inputs,
			LogicCaller caller) {
		if (release < 1 || caller == null)
			throw new BusinessException(422, "LOGIC_RELEASE_REQUIRED", "请选择已发布的函数版本并指定调用来源");
		String policy = this.logicExecutionAccess.requireExecution(actor);
		LogicDetailDTO fixed = this.logicCatalogService.detail(actor, id, release);
		return run(actor, policy, fixed, "EXECUTE", caller, release, inputs);
	}

	/**
	 * @param actor 发起人
	 * @param id 函数标识
	 * @param version 编辑器打开时的草稿版本
	 * @param definition 当前编辑内容
	 * @param inputs 输入值
	 * @return 试算结果和每个计算步骤
	 */
	public LogicResultDTO preview(AuthenticatedIdentity actor, String id, long version, LogicDefinitionDTO definition,
			Map<String, String> inputs) {
		String policy = this.logicExecutionAccess.requireExecution(actor);
		LogicDetailDTO current = this.logicCatalogService.current(actor, id, version);
		return run(actor, policy, new LogicDetailDTO(current.summary(), definition), "PREVIEW", LogicCaller.LOGIC, 0,
				inputs);
	}

	/**
	 * @param actor 发起人
	 * @param id 函数标识
	 * @param version 编辑器打开时的草稿版本
	 * @param definition 携带样例和预期结果的当前定义
	 * @return 逐个断言的结果
	 */
	public LogicResultDTO test(AuthenticatedIdentity actor, String id, long version, LogicDefinitionDTO definition) {
		String policy = this.logicExecutionAccess.requireExecution(actor);
		LogicDetailDTO current = this.logicCatalogService.current(actor, id, version);
		return run(actor, policy, new LogicDetailDTO(current.summary(), definition), "TEST", LogicCaller.LOGIC, 0,
				Map.of());
	}

	/**
	 * 输入和步骤值只用于本次返回，失败历史只使用稳定的错误分类。
	 * @param actor 执行主体
	 * @param policy 生效策略指纹
	 * @param function 可信版本元数据及此次计算内容
	 * @param mode 运行方式
	 * @param caller 可信调用方
	 * @param release 固定发布号，草稿为零
	 * @param inputs 实参
	 * @return 执行摘要和计算结果
	 */
	private LogicResultDTO run(AuthenticatedIdentity actor, String policy, LogicDetailDTO function, String mode,
			LogicCaller caller, long release, Map<String, String> inputs) {
		String runId = UUID.randomUUID().toString();
		String id = function.summary().id();
		long version = function.summary().version();
		LOG.debug("开始函数计算 runId={} functionId={} release={} caller={} mode={}", runId, id, release, caller, mode);
		long start = System.nanoTime();
		List<LogicAssertionDTO> assertions = List.of();
		LogicEvaluationDTO result = new LogicEvaluationDTO("", List.of());
		try {
			if ("TEST".equals(mode)) {
				if (function.definition().tests().isEmpty())
					throw new BusinessException(422, "LOGIC_NO_TESTS", "请先添加测试用例");
				assertions = this.logicEngine.test(function.definition());
			}
			else {
				result = this.logicEngine.evaluate(function.definition(), inputs, "PREVIEW".equals(mode));
			}
		}
		catch (RuntimeException failure) {
			String status = "FAILED";
			String message = "计算异常，请按运行标识排查";
			if (failure instanceof BusinessException business) {
				if ("LOGIC_TIMEOUT".equals(business.code()))
					status = "TIMED_OUT";
				message = safeMessage(business);
				LOG.warn("函数计算未完成 runId={} functionId={} code={}", runId, id, business.code(), business);
			}
			else {
				LOG.error("函数执行异常 runId={} functionId={}", runId, id, failure);
			}
			try {
				this.logicRunService.append(actor, policy, new LogicRunDTO(runId, id, version, release, mode,
						caller.name(), status, message, elapsed(start), null));
			}
			catch (RuntimeException secondary) {
				failure.addSuppressed(secondary);
				LOG.error("函数失败历史登记异常 runId={}", runId, secondary);
			}
			throw failure;
		}
		long failed = assertions.stream().filter(item -> !item.passed()).count();
		String summary = "TEST".equals(mode) ? "通过 " + (assertions.size() - failed) + " / " + assertions.size()
				: "运行成功";
		LogicRunDTO run = this.logicRunService.append(actor, policy, new LogicRunDTO(runId, id, version, release, mode,
				caller.name(), failed == 0 ? "SUCCEEDED" : "FAILED", summary, elapsed(start), null));
		LOG.info("函数计算完成 runId={} functionId={} status={} elapsedUs={}", runId, id, run.status(), run.elapsedUs());
		return new LogicResultDTO(run, result.value(), result.steps(), assertions);
	}

	/**
	 * @param start 单调时钟起点
	 * @return 已消耗的微秒数
	 */
	private long elapsed(long start) {
		return TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - start);
	}

	/**
	 * @param failure 不含业务值的受控异常
	 * @return 供运行历史展示的错误摘要
	 */
	private String safeMessage(BusinessException failure) {
		return switch (failure.code()) {
			case "LOGIC_TIMEOUT" -> "函数计算超时";
			case "LOGIC_LIMIT" -> "超过计算资源限制";
			case "LOGIC_DEPTH" -> "步骤依赖超过深度限制";
			// 仅保留计算引擎生成的固定提示及步骤序号，不写入底层异常或参数。
			case "LOGIC_INVALID", "LOGIC_CALCULATION" ->
				failure.getMessage().substring(0, Math.min(256, failure.getMessage().length()));
			case "LOGIC_NO_TESTS" -> "请先添加测试用例";
			default -> "计算失败，请检查输入和计算规则";
		};
	}

}
