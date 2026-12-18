package io.ontoaxis.object.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetReadDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectSyncRunDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import io.ontoaxis.object.dto.ObjectTypeSummaryDTO;
import io.ontoaxis.object.repository.impl.JooqObjectSyncRepository;
import io.ontoaxis.object.repository.impl.JooqObjectTypeRepository;
import io.ontoaxis.object.service.ObjectSyncAuthorization;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 隔离数据集读取与持久化，核验幂等、取消、跨批映射、完整性和发布前复核顺序。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ObjectSyncServiceTest {

	private final DatasetService datasets = mock(DatasetService.class);

	private final JooqObjectTypeRepository types = mock(JooqObjectTypeRepository.class);

	private final JooqObjectSyncRepository runs = mock(JooqObjectSyncRepository.class);

	private final ObjectSyncAuthorization authorization = mock(ObjectSyncAuthorization.class);

	private final ObjectSyncTransactionService transactions = new ObjectSyncTransactionService(types, runs);

	private final ObjectSyncService service = new ObjectSyncService(datasets, new ObjectMappingService(datasets),
			transactions, types, runs, authorization, new DataReadProperties(147_005, 87, 200_000, 2_000_000, 80, 90));

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "用户");

	private final String type = UUID.randomUUID().toString();

	private final String dataset = UUID.randomUUID().toString();

	private final String id = UUID.randomUUID().toString();

	private final String read = UUID.randomUUID().toString();

	private final ObjectTypeDefinitionDTO definition = new ObjectTypeDefinitionDTO("Customer", "客户", "", "key",
			List.of("key"), dataset, 3, List.of(new ObjectPropertyDTO("key", "客户编号", "INTEGER", true, List.of(), "", 0,
					0, "", "", "TEXT", false, "DATASET", "id", "")),
			"ACTIVE", "NORMAL", "客户", "lucide:boxes", "#2266AA", "", "", "");

	private final ObjectSyncRunDTO active = run("RUNNING");

	private ObjectSyncRunDTO run(String status) {
		return new ObjectSyncRunDTO(id, read, type, 1, dataset, 3, false, "", status, Instant.EPOCH, null, 0, 0, 0, 0,
				List.of(), null);
	}

	@BeforeEach
	void prepare() {
		var summary = mock(ObjectTypeSummaryDTO.class);
		when(summary.version()).thenReturn(1L);
		when(types.get(actor, type)).thenReturn(summary);
		when(types.definition(summary, 1)).thenReturn(definition);
		when(runs.lock(type, id)).thenReturn(active);
		when(runs.finish(eq(actor), eq(type), eq(id), any(), any())).thenAnswer(call -> run(call.getArgument(3)));
		when(datasets.columns(actor, dataset, 3)).thenReturn(List.of(new DatasetColumnDTO("id", "integer", "")));
	}

	private void twoBatches(String second, boolean complete) {
		when(datasets.readBatches(eq(actor), eq(dataset), any(), eq(87), any())).thenAnswer(call -> {
			assertThat(call.<io.ontoaxis.dataset.dto.DatasetQueryDTO>getArgument(2).limit()).isEqualTo(147_005);
			DatasetQueryDTO query = call.getArgument(2);
			assertThat(query.revision()).isEqualTo(3);
			assertThat(query.requestId()).isEqualTo(read);
			Consumer<List<List<String>>> receiver = call.getArgument(4);
			receiver.accept(List.of(List.of("001")));
			receiver.accept(List.of(List.of(second)));
			return new DatasetReadDTO(read, 2, complete, List.of());
		});
	}

	@Test
	void normalizesBatchesAndCommitsAfterCompleteRead() {
		twoBatches("2", true);
		assertThat(service.run(actor, type, 1, id, false, "").status()).isEqualTo("SUCCEEDED");
		verify(runs).stage(actor, id, "key", List.of(Map.of("key", "1")), 0);
		verify(runs).stage(actor, id, "key", List.of(Map.of("key", "2")), 1);
		verify(authorization).requireExecution(actor);
		verify(runs).publish(actor, active, definition, 2);
	}

	@Test
	void truncationDoesNotInferDeletionOrPublishStaging() {
		twoBatches("2", false);
		assertThat(service.run(actor, type, 1, id, false, "").status()).isEqualTo("FAILED");
		verify(runs, never()).publish(any(), any(), any(), anyInt());
	}

	@Test
	void mappingErrorUsesAbsoluteRowWithoutSourceValue() {
		twoBatches("sensitive-value", true);
		assertThat(service.run(actor, type, 1, id, false, "").status()).isEqualTo("FAILED");
		verify(runs).finish(eq(actor), eq(type), eq(id), eq("FAILED"), argThat(
				issues -> issues.getFirst().contains("第 2 行") && !issues.getFirst().contains("sensitive-value")));
		verify(runs, never()).publish(any(), any(), any(), anyInt());
	}

	@Test
	void authorizationRevocationPreventsPublicationAndCleansStaging() {
		twoBatches("2", true);
		doThrow(new BusinessException(403, "DENIED", "授权已失效")).when(authorization).requireExecution(actor);
		assertThatThrownBy(() -> service.run(actor, type, 1, id, false, "")).hasMessage("授权已失效");
		verify(runs).finish(actor, type, id, "FAILED", List.of("授权已失效"));
		verify(runs, never()).publish(any(), any(), any(), anyInt());
	}

	@Test
	void cancellationStopsIndependentReadAndRejectsLateBatch() {
		var cancelled = run("CANCELLED");
		assertThat(service.cancel(actor, type, id)).isEqualTo(cancelled);
		verify(datasets).cancel(actor, dataset, read);
		when(runs.lock(type, id)).thenReturn(cancelled);
		assertThatThrownBy(() -> transactions.stage(actor, active, "key", List.of(Map.of("key", "1")), 0))
			.hasMessage("同步已结束");
		assertThat(transactions.commit(actor, active, definition, 1)).isEqualTo(cancelled);
		verify(runs, never()).stage(any(), any(), any(), any(), anyInt());
		verify(runs, never()).publish(any(), any(), any(), anyInt());
	}

	@Test
	void recoversStaleRunBeforeManualRetryEvenWithoutScheduler() {
		String interrupted = UUID.randomUUID().toString();
		when(runs.recoverInterrupted(type)).thenReturn(1);
		when(runs.find(type, interrupted)).thenReturn(Optional.of(run("FAILED")));
		assertThat(transactions.begin(actor, type, 1, id, false, interrupted).definition()).isEqualTo(definition);
		var order = org.mockito.Mockito.inOrder(types, runs);
		order.verify(types).lockStatus(actor, type);
		order.verify(runs).recoverInterrupted(type);
		order.verify(runs).find(type, interrupted);
		order.verify(runs).start(actor, type, 1, definition, id, false, interrupted);
	}

	@Test
	void replaysExactRequestOnlyAndRejectsRetryOfSuccess() {
		var success = run("SUCCEEDED");
		when(runs.find(type, id)).thenReturn(Optional.of(success));
		assertThat(service.run(actor, type, 1, id, false, "")).isEqualTo(success);
		assertThatThrownBy(() -> service.run(actor, type, 1, id, true, "")).hasMessageContaining("同步参数");
		assertThatThrownBy(() -> service.run(actor, type, 1, UUID.randomUUID().toString(), false, id))
			.hasMessageContaining("仅可重试");
		verifyNoInteractions(datasets);
	}

}
