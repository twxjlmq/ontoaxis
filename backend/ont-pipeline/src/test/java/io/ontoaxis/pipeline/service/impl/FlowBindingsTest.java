package io.ontoaxis.pipeline.service.impl;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 复用时保留源图，限制命名冲突和引用展开。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class FlowBindingsTest {

	private static final String GRAPH = """
			[
			 {"id":"source","kind":"TRANSFORM","x":0,"y":0,"inputs":["raw"],
			  "parameters":[{"name":"城市","type":"STRING","value":"上海"}],
			  "steps":[{"kind":"DERIVE","target":"city","expression":{"op":"PARAMETER","value":"城市"}}]},
			 {"id":"branch","kind":"TRANSFORM","x":0,"y":0,"inputs":["raw"],"steps":[
			  {"kind":"REUSE","field":"source"},
			  {"kind":"DERIVE","target":"copy","expression":{"op":"UPPER","args":[{"op":"REUSE","value":"source:city"}]}}]}
			]
			""";

	private static List<FlowNodeDTO> graph(String json) {
		return List.of(new JsonMapper().readValue(json, FlowNodeDTO[].class));
	}

	@Test
	void resolvesPathAndNestedReferenceFromSameVersion() {
		var original = graph(GRAPH);
		var steps = FlowBindings.resolve(original).getLast().steps();
		assertThat(steps.getFirst().expression().op()).isEqualTo("STRING");
		assertThat(steps.getLast().expression().args().getFirst().value()).isEqualTo("上海");
		assertThat(original.getLast().steps().getFirst().kind()).isEqualTo("REUSE");
		assertThat(FlowBindings.resolve(graph(GRAPH.replace("上海", "北京")))
			.getLast()
			.steps()
			.getFirst()
			.expression()
			.value()).isEqualTo("北京");
	}

	@Test
	void upstreamPreviewIgnoresUnfinishedDownstreamReferences() {
		var edited = graph(GRAPH.replace("source:city", "source:missing"));
		assertThat(FlowBindings.resolve(edited, "source").getFirst().steps().getFirst().expression().value())
			.isEqualTo("上海");
		assertThatThrownBy(() -> FlowBindings.resolve(edited, "branch")).hasMessageContaining("共享列缺失");
		var extra = graph(GRAPH.replace("\"op\":\"PARAMETER\"",
				"\"op\":\"PARAMETER\",\"args\":[{\"op\":\"COLUMN\",\"value\":\"x\"}]"));
		assertThatThrownBy(() -> FlowBindings.resolve(extra)).hasMessageContaining("额外输入");
	}

	@Test
	void rejectsMissingOrDuplicateParameter() {
		assertThatThrownBy(() -> FlowBindings.resolve(graph(GRAPH.replace("\"name\":\"城市\"", "\"name\":\"地区\""))))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("未定义");
		var nodes = graph(GRAPH);
		assertThatThrownBy(() -> FlowBindings.resolve(List.of(nodes.getFirst(), nodes.getFirst())))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("重复");
	}

	@Test
	void boundsRecursiveReferencesAndStoredExpressions() {
		assertThatThrownBy(
				() -> FlowBindings.resolve(graph(GRAPH.replace("\"field\":\"source\"", "\"field\":\"branch\""))))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("循环");
		assertThatThrownBy(() -> FlowBindings.resolve(graph(GRAPH.replace("source:city", "branch:copy"))))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("循环");
		String nested = "{\"op\":\"UPPER\",\"args\":[".repeat(11) + "{\"op\":\"STRING\",\"value\":\"x\"}"
				+ "]}".repeat(11);
		assertThatThrownBy(() -> FlowBindings
			.checkSize(graph(GRAPH.replace("{\"op\":\"REUSE\",\"value\":\"source:city\"}", nested))))
			.isInstanceOf(BusinessException.class)
			.hasMessageContaining("10");
	}

}
