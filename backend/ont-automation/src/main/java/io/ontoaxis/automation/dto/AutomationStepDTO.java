package io.ontoaxis.automation.dto;

import java.util.List;
import java.util.Map;

/**
 * 可编排效果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record AutomationStepDTO(String key, String name, String kind, String refId, long version,
		Map<String, String> bindings, boolean requireTrue, String text, List<String> reviewers, String condition,
		String expected, boolean agentConfirmed) {
	/** 保存不可变参数与审核顺序。 */
	public AutomationStepDTO {
		bindings = Map.copyOf(bindings);
		reviewers = List.copyOf(reviewers);
	}
}
