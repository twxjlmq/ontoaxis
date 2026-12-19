package io.ontoaxis.aip.repository.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import io.ontoaxis.core.dto.LineageInputDTO;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 血缘边只保留可读资源与固定标签。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class JooqAipLineageRepositoryTest {

	/** 资源读权限相互独立，未识别的工具类型即使存在标识也不加入图。 */
	@Test
	void filtersReferencesByKindAndReadScope() {
		String refs = """
				[{"kind":"CONTEXT_FUNCTION","id":"fn","version":"3","name":"敏感参数"},
				 {"kind":"SET","id":"set","version":"4"},
				 {"kind":"STATE","id":"variable"},
				 {"kind":"AGENT","id":"assistant","version":2}]
				""";
		var inputs = new ArrayList<LineageInputDTO>();
		JooqAipLineageRepository.addReferences(inputs, refs, Set.of("logic:function:read", "object:set:read"), "上游");
		assertThat(inputs).containsExactly(new LineageInputDTO("FUNCTION", "fn", 3, "上游"));
		inputs.clear();
		JooqAipLineageRepository.addReferences(inputs, refs,
				Set.of("object:type:read", "object:instance:read", "object:set:read", "aip:agent:read"), "上游");
		assertThat(inputs).containsExactly(new LineageInputDTO("SET", "set", 4, "上游"),
				new LineageInputDTO("AGENT", "assistant", 2, "上游"));
	}

	/** 只把模型标识和确实被读取的字段带入连线，配置版本零为有效版本。 */
	@Test
	void distinguishesModelsAndPropertyReads() {
		String refs = """
				[{"kind":"LLM","id":"provider","version":"0","model":"vendor/model","field":"secret"},
				{"kind":"OBJECT_READ","id":"type","version":"3","field":"status"},
				{"kind":"ACTION","id":"action","version":"2"}]
				""";
		var inputs = new ArrayList<LineageInputDTO>();
		JooqAipLineageRepository.addReferences(inputs, refs,
				Set.of("object:type:read", "object:instance:read", "system:llm-provider:execute"), "函数步骤");
		assertThat(inputs).containsExactly(new LineageInputDTO("MODEL", "provider/vendor/model", 0, "步骤模型"),
				new LineageInputDTO("OBJECT", "type", 3, "读取属性", List.of("status")));
	}

}
