package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.dto.ExecutionStartDTO;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.service.ExecutionRecorder;
import io.ontoaxis.core.trace.ExecutionTracer;
import io.ontoaxis.object.dto.ActionRequestDTO;
import io.ontoaxis.object.dto.ActionRunDTO;
import io.ontoaxis.object.repository.impl.JooqActionRunRepository;
import io.ontoaxis.object.security.CurrentObjectAuthorization;
import io.ontoaxis.object.service.ActionApprovalGate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 审批回调与网络重试均使用原请求，明确区分可恢复中断与业务拒绝。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class DefaultActionExecutionServiceTest {

	private final String action = UUID.randomUUID().toString();

	private final String id = UUID.randomUUID().toString();

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "发起人");

	private final CurrentObjectAuthorization authorization = mock(CurrentObjectAuthorization.class);

	private final JooqActionRunRepository runs = mock(JooqActionRunRepository.class);

	private final ActionTransactionService transactions = mock(ActionTransactionService.class);

	private final ActionApprovalGate approvals = mock(ActionApprovalGate.class);

	private final DefaultActionExecutionService service = new DefaultActionExecutionService(runs, authorization,
			transactions, approvals, new ExecutionTracer(List.of()));

	/** 重放前复核执行权限，已完成的请求无需再次验证审批人资格或执行命令。 */
	@Test
	void completedReplay() {
		var request = new ActionRequestDTO(id, 3, "", 0, "", 0, "", 0, Map.of());
		var original = run("SUCCEEDED");
		when(runs.replay(actor, action, request)).thenReturn(Optional.of(original));
		when(runs.loadActionRun(actor, id, false)).thenReturn(original);
		assertThat(service.execute(actor, action, request)).isSameAs(original);
		assertThat(service.resume(actor, id)).isSameAs(original);
		verify(authorization).requireActionExecution(actor);
		doThrow(new BusinessException(403, "DENIED", "已撤权")).when(authorization).requireActionExecution(actor);
		assertThatThrownBy(() -> service.execute(actor, action, request)).isInstanceOf(BusinessException.class)
			.hasMessage("已撤权");
		verify(runs).replay(actor, action, request);
		verifyNoInteractions(transactions, approvals);
	}

	/** 没有服务端审批凭证的回调不能触发变更。 */
	@Test
	void pendingDecision() {
		var pending = run("PENDING");
		when(runs.loadActionRun(actor, id, false)).thenReturn(pending);
		when(approvals.decision(actor, id)).thenReturn("PENDING");
		assertThat(service.resume(actor, id)).isSameAs(pending);
		verifyNoInteractions(transactions, authorization);
	}

	/** 自动化恢复必须重新校验授权且比对完整请求，不能把同标识的其他参数当作己方执行结果。 */
	@Test
	void automatedReplayChecksRequest() {
		var request = new ActionRequestDTO(id, 3, "", 0, "", 0, "", 0, Map.of("amount", "20"));
		var conflict = new BusinessException(409, "ACTION_REQUEST_CONFLICT", "请求标识已被使用");
		when(runs.replay(actor, action, request)).thenThrow(conflict);
		assertThatThrownBy(() -> service.submitAutomated(actor, action, request)).isSameAs(conflict);
		doThrow(new BusinessException(403, "DENIED", "已撤权")).when(authorization).requireActionExecution(actor);
		assertThatThrownBy(() -> service.submitAutomated(actor, action, request)).isInstanceOf(BusinessException.class)
			.hasMessage("已撤权");
		verifyNoInteractions(transactions, approvals);
	}

	/** 审核回调跨线程后只用原动作提交时持久化的位置，重复回调不再生成执行段。 */
	@Test
	void approvedActionContinuesOriginalTrace() {
		var recorder = mock(ExecutionRecorder.class);
		var traced = new DefaultActionExecutionService(runs, authorization, transactions, approvals,
				new ExecutionTracer(List.of(recorder)));
		var parent = new ExecutionParentDTO("trace", "submission");
		var resumed = new ExecutionParentDTO("trace", "approved");
		var start = new ExecutionStartDTO(actor, "ACTION", action, 3, id, "", parent);
		var completed = run("SUCCEEDED");
		when(recorder.start(start)).thenReturn(resumed);
		when(runs.loadActionRun(actor, id, false)).thenReturn(run("PENDING"), completed);
		when(approvals.decision(actor, id)).thenReturn("APPROVED");
		when(runs.executionParent(actor, id)).thenReturn(parent);
		when(transactions.resume(actor, id, "APPROVED")).thenAnswer(invocation -> {
			assertThat(ExecutionTracer.current(actor)).isEqualTo(resumed);
			return completed;
		});
		assertThat(traced.resume(actor, id)).isSameAs(completed);
		assertThat(traced.resume(actor, id)).isSameAs(completed);
		assertThat(ExecutionTracer.current(actor)).isNull();
		verify(recorder).start(start);
		verify(recorder).finish(eq(start), eq(resumed), anyLong(), eq(""), any(), any());
		verify(transactions).resume(actor, id, "APPROVED");
	}

	/** 过审后原发起人已经被撤权，终态为失败。 */
	@Test
	void revokedApplicant() {
		var failed = run("FAILED");
		when(runs.loadActionRun(actor, id, false)).thenReturn(run("PENDING"));
		when(approvals.decision(actor, id)).thenReturn("APPROVED");
		doThrow(new BusinessException(403, "DENIED", "已撤权")).when(authorization).requireActionExecution(actor);
		when(transactions.refused(actor, id, "已撤权")).thenReturn(failed);
		assertThat(service.resume(actor, id)).isSameAs(failed);
	}

	/** 依赖不可用时保留可重试的待审记录。 */
	@Test
	void transientFailure() {
		when(runs.loadActionRun(actor, id, false)).thenReturn(run("PENDING"));
		when(approvals.decision(actor, id)).thenReturn("APPROVED");
		doThrow(new BusinessException(503, "UNAVAILABLE", "授权暂不可用")).when(authorization).requireActionExecution(actor);
		assertThatThrownBy(() -> service.resume(actor, id)).isInstanceOf(BusinessException.class).hasMessage("授权暂不可用");
		verifyNoInteractions(transactions);
	}

	private ActionRunDTO run(String status) {
		return new ActionRunDTO(id, action, "修改订单", 3, status, "", null, null);
	}

}
