package io.ontoaxis.aip.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 跨助手函数边界的轨迹层次、错误和 Token 用量。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class AiLogicTraceTest {

	/** 子请求失败时，父轨迹仍应有该请求的用量和错误。 */
	@Test
	void preservesNestedFailureAndUsage() {
		var parent = new AgentRunTrace();
		assertThatThrownBy(() -> parent.call("AI_LOGIC", "函数",
				root -> parent.call("AGENT", "summary", node -> parent.invokeAssistant(() -> {
					var child = AgentRunTrace.assistant();
					return child.call("AGENT", "助手", agent -> child.call("MODEL", "test", request -> {
						request.inputs = java.util.List.of("customer");
						request.page = 2;
						request.output = "内部摘要";
						child.usage(12, 5);
						throw new BusinessException(422, "AGENT_REPLY", "不应记录原文");
					}));
				}))))
			.isInstanceOf(BusinessException.class);
		var spans = parent.snapshot();
		assertThat(spans).hasSize(4);
		for (int index = 0; index < spans.size(); index++) {
			var span = spans.get(index);
			assertThat(span.parentId()).isEqualTo(index);
			assertThat(span.id()).isEqualTo(index + 1);
			assertThat(span.errorCode()).isEqualTo("AGENT_REPLY");
			assertThat(span.output()).isEmpty();
			assertThat(span.startMs() + span.elapsedMs()).isLessThanOrEqualTo(spans.getFirst().elapsedMs());
		}
		assertThat(spans.getLast().name()).doesNotContain("test");
		assertThat(spans.getLast().inputs()).isEmpty();
		assertThat(spans.getLast().page()).isZero();
		assertThat(spans.getLast().inputTokens()).isEqualTo(12);
		assertThat(spans.getLast().outputTokens()).isEqualTo(5);
		assertThat(AgentRunTrace.assistant().snapshot()).isEmpty();
	}

}
