package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.dto.DatasetReadDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.ontoaxis.object.dto.LinkMappingDTO;
import io.ontoaxis.object.dto.LinkStageDTO;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import io.ontoaxis.object.dto.LinkSyncStartDTO;
import io.ontoaxis.object.dto.LinkTypeDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.repository.impl.JooqLinkInstanceRepository;
import io.ontoaxis.object.repository.impl.JooqLinkMatchingRepository;
import io.ontoaxis.object.repository.impl.JooqLinkSyncRepository;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import io.ontoaxis.object.service.ObjectSyncAuthorization;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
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
import static org.mockito.Mockito.when;

/**
 * 关联同步的跨批读取、动态限额、完整性与提交前授权边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class LinkSyncServiceTest {

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "owner");

	private final String type = UUID.randomUUID().toString();

	private final String id = UUID.randomUUID().toString();

	private final String readId = UUID.randomUUID().toString();

	private final String dataset = UUID.randomUUID().toString();

	private final DatasetService datasetService = mock(DatasetService.class);

	private final ObjectSyncAuthorization objectSyncAuthorization = mock(ObjectSyncAuthorization.class);

	private final LinkSyncTransactionService linkSyncTransactionService = mock(LinkSyncTransactionService.class);

	private final LinkMappingService linkMappingService = mock(LinkMappingService.class);

	private final LinkSyncService service = new LinkSyncService(linkSyncTransactionService, linkMappingService,
			datasetService, objectSyncAuthorization, new DataReadProperties(145011, 73, 200000, 2000000, 80, 90),
			mock(JooqLinkTypeRepository.class), mock(JooqLinkSyncRepository.class),
			mock(JooqLinkInstanceRepository.class), mock(ObjectSecurityService.class));

	private final LinkSyncRunDTO run = new LinkSyncRunDTO(id, type, 2, "RUNNING", false, 0, 0, 0, List.of(),
			Instant.now(), null, "", "", null);

	private final LinkDefinitionDTO definition = new LinkDefinitionDTO("links", "订单", "客户", "", "left", "right",
			"DATASET", "MANY_TO_MANY", "source", "target", dataset, 3, Map.of("kind", "label"));

	private final LinkSyncStartDTO start = new LinkSyncStartDTO(run, definition, readId, "");

	/** 固定一次读取请求和两端整数业务键。 */
	@BeforeEach
	void setup() {
		var key = new ObjectPropertyDTO("id", "标识", "INTEGER", true, List.of(), "", 0, 0, "", "", "NUMBER", true,
				"DATASET", "id", "");
		when(linkSyncTransactionService.begin(actor, type, 2, id, false, "", "")).thenReturn(start);
		when(linkMappingService.resolve(actor, definition))
			.thenReturn(new LinkMappingDTO(key, key, List.of(new DatasetColumnDTO("target", "BIGINT", ""),
					new DatasetColumnDTO("label", "VARCHAR", ""), new DatasetColumnDTO("source", "BIGINT", ""))));
	}

	/**
	 * 两批逆序列验证按列名匹配及业务键规范化。
	 * @param complete 是否完整
	 */
	private void read(boolean complete) {
		when(datasetService.readBatches(eq(actor), eq(dataset), any(), eq(73), any())).thenAnswer(call -> {
			DatasetQueryDTO query = call.getArgument(2);
			assertThat(query.limit()).isEqualTo(145011);
			assertThat(query.revision()).isEqualTo(3);
			assertThat(query.requestId()).isEqualTo(readId);
			Consumer<List<List<String>>> receive = call.getArgument(4);
			receive.accept(List.of(List.of("003", "转发", "01")));
			receive.accept(List.of(List.of("004", "回流", "02")));
			return new DatasetReadDTO(readId, 2, complete, List.of());
		});
	}

	/** 按发布列序映射，结束读取才触发提交。 */
	@Test
	void configuredBatches() {
		read(true);
		var completed = new LinkSyncRunDTO(id, type, 2, "SUCCEEDED", false, 2, 2, 0, List.of(), Instant.now(),
				Instant.now(), "", "", null);
		when(linkSyncTransactionService.commit(actor, start, 2, "")).thenReturn(completed);
		assertThat(service.sync(actor, type, 2, id, false, "")).isEqualTo(completed);
		verify(linkSyncTransactionService, never()).fail(any(), any(), any());
		verify(linkSyncTransactionService).stage(actor, run, List.of(new LinkStageDTO("1", "3", Map.of("kind", "转发"))),
				0);
		verify(linkSyncTransactionService).stage(actor, run, List.of(new LinkStageDTO("2", "4", Map.of("kind", "回流"))),
				1);
		verify(linkSyncTransactionService).commit(actor, start, 2, "");
	}

	/** 全量差异试算不得被数据集当作正式读取。 */
	@Test
	void previewPassesModeToDatasetRead() {
		var item = new LinkSyncRunDTO(id, type, 2, "RUNNING", true, 0, 0, 0, List.of(), Instant.now(), null, "", "",
				null);
		var preview = new LinkSyncStartDTO(item, definition, readId, "");
		when(linkSyncTransactionService.begin(actor, type, 2, id, true, "", "")).thenReturn(preview);
		when(linkSyncTransactionService.commit(actor, preview, 2, "")).thenReturn(item);
		read(true);
		service.sync(actor, type, 2, id, true, "");
		verify(datasetService).readBatches(eq(actor), eq(dataset),
				argThat(query -> query.preview() && !query.incremental() && query.field().isEmpty()), eq(73), any());
	}

	/** 截断和质量失败均不得判断旧边失效。 */
	@Test
	void truncatedRead() {
		read(false);
		service.sync(actor, type, 2, id, false, "");
		verify(linkSyncTransactionService).fail(eq(actor), eq(run), any());
		verify(linkSyncTransactionService, never()).commit(any(), any(), anyInt(), any());
	}

	/** 权限被撤销时终止已暂存的任务。 */
	@Test
	void revokedBeforeCommit() {
		read(true);
		doThrow(new BusinessException(403, "DENIED", "权限失效")).when(objectSyncAuthorization).requireLinkExecution(actor);
		assertThatThrownBy(() -> service.sync(actor, type, 2, id, false, "")).isInstanceOf(BusinessException.class)
			.hasMessageContaining("权限失效");
		verify(linkSyncTransactionService).fail(eq(actor), eq(run), any());
		verify(linkSyncTransactionService, never()).commit(any(), any(), anyInt(), any());
	}

	/** 运行号绑定原同步模式及游标列，重放时不能变更读取范围。 */
	@Test
	void bindsCursorFieldToRequestId() {
		var types = mock(JooqLinkTypeRepository.class);
		var runs = mock(JooqLinkSyncRepository.class);
		var transactions = transactions(types, runs);
		var existing = incremental("3").run();
		when(runs.find(type, id)).thenReturn(Optional.of(existing));
		assertThat(transactions.begin(actor, type, 2, id, false, "target").run()).isEqualTo(existing);
		assertThatThrownBy(() -> transactions.begin(actor, type, 2, id, false, "source"))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("增量列");
		assertThatThrownBy(() -> transactions.begin(actor, type, 2, id, false, ""))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("增量列");
	}

	/** 外键匹配只消费本地对象，不能通过指定列切换到增量。 */
	@Test
	void rejectsCursorForForeignKey() {
		var types = mock(JooqLinkTypeRepository.class);
		var runs = mock(JooqLinkSyncRepository.class);
		var foreign = new LinkDefinitionDTO("links", "订单", "客户", "", "left", "right", "FOREIGN_KEY", "MANY_TO_ONE",
				"owner", "id", "", 0, Map.of());
		when(types.loadLinkType(actor, type, true)).thenReturn(new LinkTypeDTO(type, 2, "订单", "客户", foreign, null));
		assertThatThrownBy(() -> transactions(types, runs).begin(actor, type, 2, id, false, "source"))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("多对多");
		verify(runs, never()).lowerBound(any(), eq(2L), any());
	}

	/** 新运行绑定原失败记录，使用最近提交边界。相同请求号不能改变或移除重试来源。 */
	@Test
	void retriesFailedRunAndBindsOriginToRequest() {
		var types = mock(JooqLinkTypeRepository.class);
		var runs = mock(JooqLinkSyncRepository.class);
		var transactions = transactions(types, runs);
		String origin = UUID.randomUUID().toString();
		var failed = new LinkSyncRunDTO(origin, type, 2, "FAILED", false, 0, 0, 0, List.of("读取失败"), Instant.now(),
				Instant.now(), "target", "", null);
		var retry = new LinkSyncRunDTO(id, type, 2, "RUNNING", false, origin, 0, 0, 0, List.of(), Instant.now(), null,
				"target", "", null);
		when(types.loadLinkType(actor, type, true)).thenReturn(new LinkTypeDTO(type, 2, "订单", "客户", definition, null));
		when(runs.find(type, origin)).thenReturn(Optional.of(failed));
		when(runs.find(type, id)).thenReturn(Optional.empty()).thenReturn(Optional.of(retry));
		when(runs.lowerBound(type, 2, "target")).thenReturn("7");
		var started = transactions.begin(actor, type, 2, id, false, origin, "target");
		assertThat(started.lowerBound()).isEqualTo("7");
		assertThat(started.run().retryOf()).isEqualTo(origin);
		assertThat(transactions.begin(actor, type, 2, id, false, origin, "target").definition()).isNull();
		assertThatThrownBy(() -> transactions.begin(actor, type, 2, id, false, "", "target"))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> transactions.begin(actor, type, 2, id, false, readId, "target"))
			.isInstanceOf(BusinessException.class);
		verify(runs).start(actor, type, 2, id, false, started.readId(), origin, "target", "7");
	}

	/** 其他类型、版本、试算模式、列、未失败运行及自引用均不能作为重试来源。 */
	@Test
	void rejectsMismatchedRetryOrigins() {
		var types = mock(JooqLinkTypeRepository.class);
		var runs = mock(JooqLinkSyncRepository.class);
		var transactions = transactions(types, runs);
		when(types.loadLinkType(actor, type, true)).thenReturn(new LinkTypeDTO(type, 2, "订单", "客户", definition, null));
		String origin = UUID.randomUUID().toString();
		assertThatThrownBy(() -> transactions.begin(actor, type, 2, id, false, id, "target"))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> transactions.begin(actor, type, 2, id, false, origin, "target"))
			.isInstanceOf(BusinessException.class);
		for (String status : List.of("RUNNING", "SUCCEEDED", "OLD_VERSION", "PREVIEW", "OTHER_FIELD")) {
			var prior = new LinkSyncRunDTO(origin, type, status.equals("OLD_VERSION") ? 1 : 2,
					status.equals("RUNNING") || status.equals("SUCCEEDED") ? status : "FAILED",
					status.equals("PREVIEW"), 0, 0, 0, List.of(), Instant.now(), Instant.now(),
					status.equals("OTHER_FIELD") ? "source" : "target", "", null);
			when(runs.find(type, origin)).thenReturn(Optional.of(prior));
			assertThatThrownBy(() -> transactions.begin(actor, type, 2, id, false, origin, "target"))
				.isInstanceOf(BusinessException.class)
				.hasMessageContaining("失败运行");
		}
		verify(runs, never()).lowerBound(any(), eq(2L), any());
	}

	private LinkSyncTransactionService transactions(JooqLinkTypeRepository types, JooqLinkSyncRepository runs) {
		return new LinkSyncTransactionService(types, runs, mock(JooqLinkMatchingRepository.class),
				new DataReadProperties(145011, 73, 200000, 2000000, 80, 90), linkMappingService);
	}

	/** 相同字段续读时携带已提交边界，只在完整校验后传递所有批次的最大值。 */
	@Test
	void resumesAtCommittedBoundary() {
		var incremental = incremental("3");
		read(true);
		var completed = new LinkSyncRunDTO(id, type, 2, "SUCCEEDED", false, 2, 1, 0, List.of(), Instant.now(),
				Instant.now(), "target", "4", null);
		when(linkSyncTransactionService.commit(actor, incremental, 2, "4")).thenReturn(completed);
		assertThat(service.sync(actor, type, 2, id, false, "target")).isEqualTo(completed);
		verify(datasetService).readBatches(eq(actor), eq(dataset),
				eq(DatasetQueryDTO.incremental(3, "target", "3", 145011, readId)), eq(73), any());
		verify(linkSyncTransactionService).commit(actor, incremental, 2, "4");
	}

	/** 下界之外的行在任何暂存前终止，防止错误窗口被当作成功进度。 */
	@Test
	void rejectsOutOfWindowRows() {
		var incremental = incremental("4");
		read(true);
		service.sync(actor, type, 2, id, false, "target");
		verify(linkSyncTransactionService).fail(eq(actor), eq(incremental.run()), any());
		verify(linkSyncTransactionService, never()).stage(any(), any(), any(), anyInt());
		verify(linkSyncTransactionService, never()).commit(any(), any(), anyInt(), any());
	}

	/** 空窗口保留前次进度，不清空游标。 */
	@Test
	void keepsBoundaryForEmptyWindow() {
		var incremental = incremental("9");
		when(datasetService.readBatches(eq(actor), eq(dataset), any(), eq(73), any()))
			.thenReturn(new DatasetReadDTO(readId, 0, true, List.of()));
		when(linkSyncTransactionService.commit(actor, incremental, 0, "9")).thenReturn(incremental.run());
		service.sync(actor, type, 2, id, false, "target");
		verify(linkSyncTransactionService).commit(actor, incremental, 0, "9");
	}

	private LinkSyncStartDTO incremental(String bound) {
		var item = new LinkSyncRunDTO(id, type, 2, "RUNNING", false, 0, 0, 0, List.of(), Instant.now(), null, "target",
				"", null);
		var incremental = new LinkSyncStartDTO(item, definition, readId, bound);
		when(linkSyncTransactionService.begin(actor, type, 2, id, false, "", "target")).thenReturn(incremental);
		return incremental;
	}

}
