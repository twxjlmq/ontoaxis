package io.ontoaxis.pipeline.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;
import io.ontoaxis.pipeline.compiler.CompiledFlow;
import io.ontoaxis.pipeline.dto.FlowFaultDTO;
import io.ontoaxis.pipeline.dto.FlowPreviewDTO;

/**
 * 同步传递已剥离内部列的输出行，回调完成后才继续接收下一批。 质量计数由同一条 SQL 的窗口产生，跨批只记一次。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class FlowBatchReceiver implements Consumer<List<List<String>>> {

	private final CompiledFlow flow;

	private final Instant started;

	private final Consumer<List<List<String>>> consumer;

	private List<FlowFaultDTO> faults;

	private boolean rejected;

	private int count;

	private int hits;

	FlowBatchReceiver(CompiledFlow flow, Instant started, Consumer<List<List<String>>> consumer) {
		this.flow = flow;
		this.started = started;
		this.consumer = consumer;
	}

	@Override
	public void accept(List<List<String>> rows) {
		if (rows.isEmpty())
			return;
		FlowRead batch = FlowRead.collect(this.flow, new QueryResultDTO(rows, false), this.started);
		if (this.faults == null) {
			this.faults = batch.faults();
			this.rejected = batch.rejected();
		}
		else if (!this.faults.equals(batch.faults()) || this.rejected != batch.rejected()) {
			throw new BusinessException(422, "INCONSISTENT_QUALITY", "同一查询内的质量计数不一致，请重新执行");
		}
		if (!this.rejected && batch.count() > 0) {
			this.consumer.accept(batch.preview().rows());
			this.count += batch.count();
		}
		this.hits += batch.preview().hits();
	}

	/**
	 * @return 流结束后的摘要，绝不拼接批次或重放回调
	 */
	FlowRead finish(boolean truncated) {
		List<FlowFaultDTO> issues = this.faults == null ? List.of() : this.faults;
		FlowPreviewDTO summary = new FlowPreviewDTO(this.flow.fields(), this.flow.sql(), List.of(), truncated,
				this.started, issues.stream().map(FlowFaultDTO::reason).toList(), List.of(), List.of(), this.hits);
		return new FlowRead(summary, issues, this.rejected, this.count);
	}

}
