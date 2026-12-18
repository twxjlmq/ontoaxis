package io.ontoaxis.pipeline.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;
import io.ontoaxis.pipeline.compiler.CompiledFlow;
import io.ontoaxis.pipeline.dto.FlowFaultDTO;
import io.ontoaxis.pipeline.dto.FlowPreviewDTO;

/**
 * 仅在本次请求中拆分输出列、对照列及质量标记。保留真实空值直至响应转换。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
record FlowRead(FlowPreviewDTO preview, List<FlowFaultDTO> faults, boolean rejected, int count) {

	/** 质量窗口先于 Trino 外层限行计算，隔离行不补齐，不将截断结果标记为完整。 */
	static FlowRead collect(CompiledFlow flow, QueryResultDTO result, Instant started) {
		int width = flow.fields().size();
		int beforeEnd = width + flow.before().size();
		int offset = beforeEnd + (flow.filter() ? 1 : 0);
		int expectedWidth = offset + 2 * flow.gates().size()
				+ (flow.inference() == null ? 0 : flow.inference().inputs().size());
		if (result.rows().stream().anyMatch(row -> row.size() != expectedWidth))
			throw new BusinessException(422, "FLOW_WIDTH_CHANGED", "查询结果与规则输出列数不一致");
		List<FlowFaultDTO> faults = new ArrayList<>();
		boolean reject = false;
		for (int i = 0; i < flow.gates().size() && !result.rows().isEmpty(); i++) {
			long count = Long.parseLong(result.rows().getFirst().get(offset + 2 * i + 1));
			if (count == 0)
				continue;
			CompiledFlow.Gate gate = flow.gates().get(i);
			String action = switch (gate.action()) {
				case "REJECT" -> "拒收";
				case "ISOLATE" -> "隔离";
				default -> "告警";
			};
			reject |= "REJECT".equals(gate.action());
			faults.add(new FlowFaultDTO(gate.nodeId(), "节点 " + gate.nodeId() + " · " + action + "，命中 " + count + " 行"));
		}
		List<List<String>> rows = new ArrayList<>();
		List<List<String>> before = new ArrayList<>();
		int hits = 0;
		for (List<String> row : result.rows()) {
			boolean keep = !flow.filter() || Boolean.parseBoolean(row.get(beforeEnd));
			boolean bad = false;
			for (int i = 0; i < flow.gates().size(); i++) {
				if (Boolean.parseBoolean(row.get(offset + 2 * i))) {
					bad = true;
					if ("ISOLATE".equals(flow.gates().get(i).action()))
						keep = false;
				}
			}
			if (reject)
				keep = false;
			if (!flow.before().isEmpty())
				before.add(row.subList(width, beforeEnd));
			if (keep)
				rows.add(flow.inference() == null ? row.subList(0, width) : flow.inference().apply(row, flow.fields()));
			boolean changed = !flow.before().isEmpty() && !row.subList(width, beforeEnd).equals(row.subList(0, width));
			if (bad || (flow.filter() ? keep : changed))
				hits++;
		}
		List<String> issues = faults.stream().map(FlowFaultDTO::reason).toList();
		return new FlowRead(new FlowPreviewDTO(flow.fields(), flow.sql(), rows, result.truncated(), started, issues,
				flow.before(), before, hits), faults, reject, rows.size());
	}
}
