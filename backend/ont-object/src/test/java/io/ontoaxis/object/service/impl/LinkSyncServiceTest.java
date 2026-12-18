package io.ontoaxis.object.service.impl;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetReadDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.LinkDefinitionDTO;
import io.ontoaxis.object.dto.LinkMappingDTO;
import io.ontoaxis.object.dto.LinkStageDTO;
import io.ontoaxis.object.dto.LinkSyncRunDTO;
import io.ontoaxis.object.dto.LinkSyncStartDTO;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.repository.impl.JooqLinkInstanceRepository;
import io.ontoaxis.object.repository.impl.JooqLinkSyncRepository;
import io.ontoaxis.object.repository.impl.JooqLinkTypeRepository;
import io.ontoaxis.object.service.ObjectSyncAuthorization;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
			mock(JooqLinkInstanceRepository.class));

	private final LinkSyncRunDTO run = new LinkSyncRunDTO(id, type, 2, "RUNNING", false, 0, 0, 0, List.of(),
			Instant.now(), null, null);

	private final LinkDefinitionDTO definition = new LinkDefinitionDTO("links", "订单", "客户", "", "left", "right",
			"DATASET", "MANY_TO_MANY", "source", "target", dataset, 3, Map.of("kind", "label"));

	private final LinkSyncStartDTO start = new LinkSyncStartDTO(run, definition, readId);

	/** 固定一次读取请求和两端整数业务键。 */
	@BeforeEach
	void setup() {
		var key = new ObjectPropertyDTO("id", "标识", "INTEGER", true, List.of(), "", 0, 0, "", "", "NUMBER", true,
				"DATASET", "id", "");
		when(linkSyncTransactionService.begin(actor, type, 2, id, false)).thenReturn(start);
		when(linkMappingService.resolve(actor, definition))
			.thenReturn(new LinkMappingDTO(key, key, List.of("target", "label", "source")));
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
				Instant.now(), null);
		when(linkSyncTransactionService.commit(actor, start, 2)).thenReturn(completed);
		assertThat(service.sync(actor, type, 2, id, false)).isEqualTo(completed);
		verify(linkSyncTransactionService, never()).fail(any(), any(), any());
		verify(linkSyncTransactionService).stage(actor, run, List.of(new LinkStageDTO("1", "3", Map.of("kind", "转发"))),
				0);
		verify(linkSyncTransactionService).stage(actor, run, List.of(new LinkStageDTO("2", "4", Map.of("kind", "回流"))),
				1);
		verify(linkSyncTransactionService).commit(actor, start, 2);
	}

	/** 截断和质量失败均不得判断旧边失效。 */
	@Test
	void truncatedRead() {
		read(false);
		service.sync(actor, type, 2, id, false);
		verify(linkSyncTransactionService).fail(eq(actor), eq(run), any());
		verify(linkSyncTransactionService, never()).commit(any(), any(), anyInt());
	}

	/** 权限被撤销时终止已暂存的任务。 */
	@Test
	void revokedBeforeCommit() {
		read(true);
		doThrow(new BusinessException(403, "DENIED", "权限失效")).when(objectSyncAuthorization).requireLinkExecution(actor);
		assertThatThrownBy(() -> service.sync(actor, type, 2, id, false)).isInstanceOf(BusinessException.class)
			.hasMessageContaining("权限失效");
		verify(linkSyncTransactionService).fail(eq(actor), eq(run), any());
		verify(linkSyncTransactionService, never()).commit(any(), any(), anyInt());
	}

}
