package io.ontoaxis.pipeline.compiler;

import java.util.List;

import io.ontoaxis.pipeline.dto.FlowFieldDTO;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 数据集增量下界须按输出类型绑定，并保留空值行供同步端中止。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class CompiledWindowTest {

	/** 首轮无谓词，以后包含与上次相等的游标。 */
	@Test
	void bindsLowerBound() {
		var flow = new CompiledFlow(List.of(new FlowFieldDTO("seq", "BIGINT", "")), "", "SELECT seq FROM data",
				List.of(), List.of(), List.of(), List.of(), false, null);
		assertThat(flow.window("seq", "")).isSameAs(flow);
		var query = flow.window("seq", "100");
		assertThat(query.parameters()).containsExactly("100");
		assertThat(query.readSql()).contains(">=", "IS NULL").doesNotContain("100");
		assertThatThrownBy(() -> flow.window("unknown", "1")).isInstanceOf(RuntimeException.class);
		assertThatThrownBy(() -> flow.window("seq", "3.5")).isInstanceOf(RuntimeException.class);
	}

}
