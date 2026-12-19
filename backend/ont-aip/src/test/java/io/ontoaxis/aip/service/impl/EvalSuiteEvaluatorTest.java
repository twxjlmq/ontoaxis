package io.ontoaxis.aip.service.impl;

import java.util.List;
import java.util.Map;

import io.ontoaxis.aip.dto.AgentAnswerDTO;
import io.ontoaxis.aip.dto.AgentFunctionDTO;
import io.ontoaxis.aip.dto.EvalCaseDTO;
import io.ontoaxis.aip.dto.EvalGraderDTO;
import io.ontoaxis.aip.dto.EvalMetricDTO;
import io.ontoaxis.aip.dto.EvalTargetDTO;
import io.ontoaxis.aip.security.AgentAccess;
import io.ontoaxis.aip.service.AgentFunctionGateway;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 覆盖两个独立裁判之间撤权的边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class EvalSuiteEvaluatorTest {

	@Test
	void revokingTargetStopsSecondJudge() {
		var actor = new AuthenticatedIdentity("issuer", "user", "user");
		var target = new EvalTargetDTO("助手", "AGENT", "agent", 2, Map.of("question", "issue"));
		var item = new EvalCaseDTO("样例", Map.of("issue", "订单"), null);
		var agents = mock(AgentFunctionGateway.class);
		var graders = mock(EvalGraderService.class);
		var evaluator = new EvalSuiteEvaluator(mock(AgentAccess.class), mock(AiLogicService.class),
				mock(AiLogicExecutor.class), mock(AiLogicRunService.class), mock(AiLogicTraceService.class), agents,
				mock(AgentRunStorageService.class), graders);
		when(agents.invoke(eq(actor), eq("agent"), any()))
			.thenReturn(new AgentAnswerDTO("id", "answer", List.of(), List.of(), List.of(), Map.of(), "", 0, Map.of()));
		var denied = new BusinessException(403, "AGENT_DENIED", "已撤权");
		when(agents.validateForAutomation(actor, "agent", 2)).thenReturn(new AgentFunctionDTO(2, true, List.of()))
			.thenThrow(denied);
		when(graders.grade(eq(actor), any(), eq("answer"), any()))
			.thenReturn(new AgentEvalCriteria.TextMatch(true, 1d));
		var checks = List.of(judge("相关性"), judge("准确性"));
		assertThatThrownBy(() -> evaluator.evaluate(actor, target, checks, item, 1, 1)).isSameAs(denied);
		verify(graders).grade(eq(actor), any(), eq("answer"), any());
		verify(agents).invoke(eq(actor), eq("agent"), any());
	}

	@Test
	void missingTraceCannotHideInitialFailure() {
		var actor = new AuthenticatedIdentity("issuer", "user", "user");
		var target = new EvalTargetDTO("助手", "AGENT", "agent", 2, Map.of("question", "issue"));
		var item = new EvalCaseDTO("样例", Map.of("issue", "订单"), null);
		var agents = mock(AgentFunctionGateway.class);
		var runs = mock(AgentRunStorageService.class);
		var evaluator = new EvalSuiteEvaluator(mock(AgentAccess.class), mock(AiLogicService.class),
				mock(AiLogicExecutor.class), mock(AiLogicRunService.class), mock(AiLogicTraceService.class), agents,
				runs, mock(EvalGraderService.class));
		var unavailable = new BusinessException(503, "MODEL_UNAVAILABLE", "依赖不可用");
		when(agents.invoke(eq(actor), eq("agent"), any())).thenThrow(unavailable);
		var denied = new BusinessException(403, "AGENT_DENIED", "已撤权");
		when(runs.trace(eq(actor), eq("agent"), any()))
			.thenThrow(new BusinessException(404, "AGENT_RUN_MISSING", "轨迹不存在"))
			.thenThrow(denied);
		var checks = List.of(judge("相关性"));
		assertThatThrownBy(() -> evaluator.evaluate(actor, target, checks, item, 1, 1)).isSameAs(unavailable);
		assertThatThrownBy(() -> evaluator.evaluate(actor, target, checks, item, 1, 2)).isSameAs(denied);
	}

	private EvalMetricDTO judge(String name) {
		var grader = new EvalGraderDTO("provider", 1, "model", name, Map.of(), "MIN");
		return new EvalMetricDTO(name, "", "JUDGE", "", false, false, null, grader, List.of(), true);
	}

}
