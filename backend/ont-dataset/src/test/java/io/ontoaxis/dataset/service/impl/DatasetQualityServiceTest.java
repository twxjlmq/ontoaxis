package io.ontoaxis.dataset.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import io.ontoaxis.core.config.DataReadProperties;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetDefinitionDTO;
import io.ontoaxis.dataset.dto.DatasetFieldDTO;
import io.ontoaxis.dataset.dto.DatasetQualityRuleDTO;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetSummaryDTO;
import io.ontoaxis.dataset.repository.DatasetRepository;
import io.ontoaxis.dataset.repository.impl.JooqDatasetQualityRepository;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import io.ontoaxis.pipeline.dto.PipelineResultDTO;
import io.ontoaxis.pipeline.service.PipelineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 覆盖批次读取、基线阈值和报告边界，外部查询和持久化使用测试替身。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class DatasetQualityServiceTest {

	private final DatasetRepository datasets = mock(DatasetRepository.class);

	private final PipelineService pipelines = mock(PipelineService.class);

	private final JooqDatasetQualityRepository reports = mock(JooqDatasetQualityRepository.class);

	private final DatasetQualityService quality = new DatasetQualityService(datasets, reports);

	private final DefaultDatasetService reads = new DefaultDatasetService(datasets, pipelines,
			new DataReadProperties(20, 2, 200, 500, 10, 30), quality);

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "owner");

	private final String id = UUID.randomUUID().toString();

	private final String run = UUID.randomUUID().toString();

	private final DatasetQualityRuleDTO rule = new DatasetQualityRuleDTO(2, 3, 4, 9, 10);

	private final DatasetQueryDTO query = new DatasetQueryDTO(2, "", "", 10, run, "");

	private final PipelinePlanDTO plan = new PipelinePlanDTO("flow", 1, "orders", List.of(), "", List.of(), List.of(),
			"output");

	@BeforeEach
	void prepare() {
		when(datasets.get(actor, id))
			.thenReturn(new DatasetSummaryDTO(id, "orders", "", "", "", "owner", 2, 2, 2, "output", null));
		when(datasets.definition(id, 2)).thenReturn(new DatasetDefinitionDTO("orders", "", "", "", plan,
				List.of(new DatasetFieldDTO("key", "", "", "", true, true))));
	}

	@Test
	void fullThresholdsRespectInclusiveBoundsAndPercentWithoutOverflow() {
		var check = new DatasetQualityService.Check(id, run, Instant.now(), true, rule);
		assertThat(DatasetQualityService.evaluate(check, 4, false, 0, "", Optional.empty()).status())
			.isEqualTo("PASSED");
		assertThat(DatasetQualityService.evaluate(check, 9, false, 0, "", Optional.of(10)).status())
			.isEqualTo("PASSED");
		assertThat(DatasetQualityService.evaluate(check, 8, false, 0, "", Optional.of(10)).reason()).contains("10%");
		assertThat(DatasetQualityService.evaluate(check, 9, false, 0, "", Optional.of(0)).status())
			.isEqualTo("WARNING");
		assertThat(DatasetQualityService.evaluate(check, 10, false, 0, "", Optional.empty()).reason()).contains("上限");
		var large = new DatasetQualityService.Check(id, run, Instant.now(), true,
				new DatasetQualityRuleDTO(2, 3, 0, 0, 50));
		assertThat(
				DatasetQualityService.evaluate(large, 2_000_000_000, false, 0, "", Optional.of(1_000_000_000)).status())
			.isEqualTo("WARNING");
	}

	@Test
	void ruleIsReadOnlyOnceBeforeDeliveryAndAdvisoriesDoNotBlockConsumers() {
		when(reports.rule(actor, id, 2)).thenReturn(rule, new DatasetQualityRuleDTO(2, 4, 0, 0, 0));
		when(pipelines.executeBatches(eq(actor), eq(plan), eq(""), eq(""), eq(2), eq(10), any())).thenAnswer(call -> {
			Consumer<List<List<String>>> receiver = call.getArgument(6);
			receiver.accept(List.of(List.of("private-value")));
			return new PipelineResultDTO(List.of(), false, List.of());
		});
		var result = reads.readBatches(actor, id, query, 2, rows -> verify(reports).rule(actor, id, 2));
		assertThat(result.complete()).isTrue();
		verify(reports).rule(actor, id, 2);
		verify(reports).complete(eq(id),
				argThat(report -> report.status().equals("WARNING") && report.ruleVersion() == 3
						&& report.rowCount() == 1 && report.reason().contains("下限")
						&& !report.reason().contains("private-value")),
				eq(true), eq(false), eq(""), eq(0));
	}

	@Test
	void incrementalAndFilteredReadsSkipFullThresholdsButPreservePipelineIssues() {
		when(reports.rule(actor, id, 2)).thenReturn(rule);
		when(pipelines.executeIncremental(eq(actor), eq(plan), eq("key"), eq(""), eq(2), eq(10), any()))
			.thenReturn(new PipelineResultDTO(List.of(), false, List.of()));
		reads.readBatches(actor, id, DatasetQueryDTO.incremental(2, "key", "", 10, run), 2, rows -> {
		});
		verify(reports).complete(eq(id), argThat(report -> report.status().equals("PASSED")), eq(false), eq(false),
				eq(""), eq(0));
		when(pipelines.executeBatches(eq(actor), eq(plan), eq("key"), eq("x"), eq(2), eq(10), any()))
			.thenReturn(new PipelineResultDTO(List.of(), false, List.of("private-value")));
		var filtered = new DatasetQueryDTO(2, "key", "x", 10, UUID.randomUUID().toString(), "");
		assertThat(reads.readBatches(actor, id, filtered, 2, rows -> {
		}).complete()).isFalse();
		verify(reports).complete(eq(id),
				argThat(report -> report.status().equals("WARNING") && !report.reason().contains("private-value")),
				eq(false), eq(false), eq(""), eq(1));
		verify(reports, never()).baseline(id, 2);
	}

	@Test
	void duplicatesAcrossBatchesFailWithDeliveredCount() {
		when(reports.rule(actor, id, 2)).thenReturn(rule);
		when(pipelines.executeBatches(eq(actor), eq(plan), eq(""), eq(""), eq(2), eq(10), any())).thenAnswer(call -> {
			Consumer<List<List<String>>> receiver = call.getArgument(6);
			receiver.accept(List.of(List.of("same-key")));
			receiver.accept(List.of(List.of("same-key")));
			return new PipelineResultDTO(List.of(), false, List.of());
		});
		assertThatThrownBy(() -> reads.readBatches(actor, id, query, 2, rows -> {
		})).isInstanceOf(BusinessException.class);
		verify(reports).complete(eq(id), argThat(report -> report.status().equals("FAILED") && report.rowCount() == 1),
				eq(true), eq(false), eq("DUPLICATE_VALUE"), eq(0));
	}

	@Test
	void truncationFailsInspectionWithoutBaseline() {
		when(reports.rule(actor, id, 2)).thenReturn(rule);
		when(pipelines.executeBatches(eq(actor), eq(plan), eq(""), eq(""), eq(2), eq(10), any()))
			.thenReturn(new PipelineResultDTO(List.of(), true, List.of()));
		assertThat(reads.readBatches(actor, id, query, 2, rows -> {
		}).complete()).isFalse();
		verify(reports).complete(eq(id), argThat(report -> report.status().equals("FAILED")), eq(true), eq(true),
				eq(""), eq(0));
		verify(reports, never()).baseline(id, 2);
	}

	@Test
	void previewAndExportNeverInspectQualityRules() {
		when(pipelines.execute(eq(actor), eq(plan), any()))
			.thenReturn(new PipelineResultDTO(List.of(), false, List.of()));
		reads.read(actor, id, query);
		reads.export(actor, id, new DatasetQueryDTO(2, "", "", 10, UUID.randomUUID().toString(), ""));
		verifyNoInteractions(reports);
	}

	@Test
	void fullSyncPreviewNeverBecomesAQualityBaseline() {
		var preview = DatasetQueryDTO.sync(2, "", "", 10, run, true);
		when(pipelines.executeBatches(eq(actor), eq(plan), eq(""), eq(""), eq(2), eq(10), any()))
			.thenReturn(new PipelineResultDTO(List.of(), false, List.of()));
		assertThat(reads.readBatches(actor, id, preview, 2, rows -> {
		}).complete()).isTrue();
		verify(datasets).start(eq(actor), eq(id), eq(2L), eq(run), eq("PREVIEW"), any(), any(), eq(""));
		verifyNoInteractions(reports);
	}

	@Test
	void incrementalPreviewStillChecksUniqueKeysWithoutPublishingAnAlert() {
		var preview = DatasetQueryDTO.sync(2, "key", "1", 10, run, true);
		when(pipelines.executeIncremental(eq(actor), eq(plan), eq("key"), eq("1"), eq(2), eq(10), any()))
			.thenAnswer(call -> {
				Consumer<List<List<String>>> receiver = call.getArgument(6);
				receiver.accept(List.of(List.of("2"), List.of("2")));
				return new PipelineResultDTO(List.of(), false, List.of());
			});
		assertThatThrownBy(() -> reads.readBatches(actor, id, preview, 2, rows -> {
		})).isInstanceOf(BusinessException.class).hasMessageContaining("重复键");
		verify(datasets).finish(run, "FAILED", 0, false, "DUPLICATE_VALUE");
		verifyNoInteractions(reports);
	}

	@Test
	void cancellationDoesNotCreateAnEvent() {
		when(reports.rule(actor, id, 2)).thenReturn(rule);
		when(pipelines.executeBatches(eq(actor), eq(plan), eq(""), eq(""), eq(2), eq(10), any()))
			.thenThrow(new BusinessException(409, "QUERY_CANCELLED", "已取消"));
		assertThatThrownBy(() -> reads.readBatches(actor, id, query, 2, rows -> {
		})).isInstanceOf(BusinessException.class);
		verify(datasets).finish(run, "CANCELLED", 0, false, "QUERY_CANCELLED");
		verify(datasets, never()).lockActive(actor, id);
	}

	@Test
	void staleOrInvalidRulesCannotOverwriteARevision() {
		when(reports.rule(actor, id, 2)).thenReturn(rule);
		assertThatThrownBy(() -> quality.save(actor, id, new DatasetQualityRuleDTO(2, 0, 0, 0, 0)))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("已变更");
		assertThatThrownBy(() -> quality.save(actor, id, new DatasetQualityRuleDTO(2, 3, 3, 2, 10)))
			.isInstanceOf(BusinessException.class);
		assertThatThrownBy(() -> quality.save(actor, id, new DatasetQualityRuleDTO(2, 3, 0, 0, 101)))
			.isInstanceOf(BusinessException.class);
		verify(reports, never()).save(any(), any(), any());
	}

}
