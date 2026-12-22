package io.ontoaxis.pipeline.service.impl;

import java.util.List;

import io.ontoaxis.dataconnection.dto.RawInputDTO;
import io.ontoaxis.dataconnection.dto.SourceMetadataDTO;
import io.ontoaxis.pipeline.compiler.CompiledFlow;
import io.ontoaxis.pipeline.compiler.FlowCompiler;
import io.ontoaxis.pipeline.dto.FlowNodeDTO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 覆盖转换路径、端口、分支投影与参数次序。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class TransformCompilerTest {

	private static final JsonMapper MAPPER = new JsonMapper();

	private static final FlowNodeDTO SOURCE = node("""
			{"id":"s","kind":"SOURCE","sourceId":"sales","tableId":"orders","inputs":[]}
			""");

	private static FlowNodeDTO node(String json) {
		return MAPPER.readValue(json.replace("{\"id\":", "{\"x\":0,\"y\":0,\"id\":"), FlowNodeDTO.class);
	}

	private static FlowCompiler compiler() {
		return new FlowCompiler(n -> new RawInputDTO(n.sourceId(), n.tableId(), 0, "abc",
				"\"db\".\"public\".\"orders\"", List.of(new SourceMetadataDTO("id", "bigint"),
						new SourceMetadataDTO("status", "varchar"), new SourceMetadataDTO("amount", "bigint"))));
	}

	private static CompiledFlow path(String steps) {
		var transform = node("""
				{"id":"t","kind":"TRANSFORM","inputs":["s"],"steps":[%s]}
				""".formatted(steps));
		return compiler().compile(List.of(SOURCE, transform), "t", true);
	}

	@Test
	void compilesNestedExpressionsWithoutMisleadingBeforeValuesAfterIntermediateFilters() {
		var result = path("""
				{"kind":"DERIVE","target":"clean","expression":{"op":"UPPER","args":[
				   {"op":"TRIM","args":[{"op":"COLUMN","value":"status"}]}]}},
				{"kind":"FILTER","expression":{"op":"AND","args":[
				   {"op":"EQ","args":[{"op":"COLUMN","value":"clean"},{"op":"STRING","value":"A'B"}]},
				   {"op":"GT","args":[{"op":"COLUMN","value":"amount"},{"op":"NUMBER","value":"15"}]}]}},
				{"kind":"RENAME","field":"clean","target":"状态"},
				{"kind":"DROP","fields":["status"]},
				{"kind":"SELECT","fields":["状态","id"]}
				""");
		assertThat(result.parameters()).containsExactly("A'B", "15");
		assertThat(result.sql()).contains("UPPER(", "TRIM(", "WHERE ", "\"clean\"")
			.doesNotContain("__oa_before0", "A'B", "SELECT *");
		assertThat(result.fields()).extracting("name").containsExactly("状态", "id");
		assertThat(result.before()).isEmpty();
	}

	@Test
	void filterPreviewRetainsRejectedSamplesForComparison() {
		var result = path("""
				{"kind":"FILTER","expression":{"op":"IS_NULL","args":[{"op":"COLUMN","value":"status"}]}}
				""");
		assertThat(result.filter()).isTrue();
		assertThat(result.readSql()).contains("__oa_keep", "__oa_before0").doesNotContain(" WHERE ");
		assertThat(result.before()).hasSize(3);
	}

	@Test
	void sourceBudgetAppliesAcrossOutputs() {
		var nodes = new java.util.ArrayList<FlowNodeDTO>();
		for (int i = 0; i < 16; i++)
			nodes.add(node("""
					{"id":"s%d","kind":"SOURCE","inputs":[]}
					""".formatted(i)));
		var previous = "s0";
		for (int i = 1; i < 16; i++) {
			var join = "j" + i;
			nodes.add(node("""
					{"id":"%s","kind":"JOIN","inputs":["%s","s%d"],"mapping":[{"from":"id","to":"id"}]}
					""".formatted(join, previous, i)));
			previous = join;
		}
		nodes.add(node("""
				{"id":"out","kind":"OUTPUT","inputs":["%s"]}
				""".formatted(previous)));
		FlowCompiler.validateGraph(nodes);
		var tooMany = new java.util.ArrayList<FlowNodeDTO>();
		for (int i = 0; i <= 16; i++)
			tooMany.add(node("""
					{"id":"s%d","kind":"SOURCE","inputs":[]}
					""".formatted(i)));
		tooMany.add(node("""
				{"id":"out","kind":"OUTPUT","inputs":["s16"]}
				"""));
		assertThatThrownBy(() -> FlowCompiler.validateGraph(tooMany)).hasMessageContaining("16 个来源");
	}

	@Test
	void rejectsExpandedSourceScansOverLimit() {
		var nodes = new java.util.ArrayList<FlowNodeDTO>();
		nodes.add(SOURCE);
		var previous = "s";
		for (int i = 1; i <= 5; i++) {
			var split = "sp" + i;
			var union = "u" + i;
			nodes.add(node("""
					{"id":"%s","kind":"SPLIT","inputs":["%s"],"steps":[{"kind":"FILTER",
					 "expression":{"op":"NOT_NULL","args":[{"op":"COLUMN","value":"id"}]}}]}
					""".formatted(split, previous)));
			nodes.add(node("""
					{"id":"%s","kind":"UNION","inputs":["%s:true","%s:false"]}
					""".formatted(union, split, split)));
			previous = union;
		}
		nodes.add(node("""
				{"id":"out","kind":"OUTPUT","inputs":["%s"]}
				""".formatted(previous)));
		assertThatThrownBy(() -> compiler().compile(nodes, null, false)).hasMessageContaining("16 次");
	}

	@Test
	void branchesBindArgumentsInOrderAndCombineArrays() {
		var result = path("""
				{"kind":"DERIVE","target":"band","expression":{"op":"CASE","args":[
				 {"op":"IS_NULL","args":[{"op":"COLUMN","value":"status"}]},{"op":"STRING","value":"n/a"},
				 {"op":"EQ","args":[{"op":"COLUMN","value":"status"},{"op":"STRING","value":"ok"}]},
				 {"op":"STRING","value":"first"},{"op":"STRING","value":"second"}]}},
				{"kind":"DERIVE","target":"tags","expression":{"op":"ARRAY_CONCAT","args":[
				 {"op":"SPLIT","args":[{"op":"COLUMN","value":"band"},{"op":"STRING","value":","}]},
				 {"op":"SPLIT","args":[{"op":"COLUMN","value":"status"},{"op":"STRING","value":"|"}]}]}}
				""");
		assertThat(result.parameters()).containsExactly("n/a", "ok", "first", "second", ",", "|");
		assertThat(result.sql()).contains("CASE WHEN", "concat(split(");
		assertThat(result.fields().getLast().type()).isEqualTo("array(varchar)");
		assertThatThrownBy(() -> path("""
				{"kind":"DERIVE","target":"bad","expression":{"op":"CASE","args":[]}}
				""")).hasMessageContaining("默认值");
	}

	@Test
	void checksTypesDepthAndIntermediateStructure() {
		assertThatThrownBy(() -> path("""
				{"kind":"FILTER","expression":{"op":"COLUMN","value":"status"}}
				""")).hasMessageContaining("步骤 1").hasMessageContaining("布尔");
		assertThatThrownBy(() -> path("""
				{"kind":"DERIVE","target":"id","expression":{"op":"COLUMN","value":"status"}},
				{"kind":"DROP","fields":["id"]}
				""")).hasMessageContaining("重复");
		assertThatThrownBy(() -> path(
				"""
						{"kind":"DERIVE","target":"bad","expression":{"op":"X) UNION SELECT","args":[{"op":"NUMBER","value":"2"}]}}
						"""))
			.hasMessageContaining("不支持");
		String nested = "{\"op\":\"TRIM\",\"args\":[".repeat(10) + "{\"op\":\"COLUMN\",\"value\":\"status\"}"
				+ "]}".repeat(10);
		assertThatThrownBy(() -> path("{\"kind\":\"DERIVE\",\"target\":\"a\",\"expression\":" + nested + "}"))
			.hasMessageContaining("10 层");
	}

	@Test
	void joinsCompositeKeysWithExplicitSideProjections() {
		var joined = node("""
				{"id":"j","kind":"JOIN","inputs":["s","s"],"operator":"FULL","fields":["amount"],
				"rightFields":["amount"],"target":"prior_","mapping":[
				{"from":"id","to":"id"},{"from":"status","to":"status"}]}
				""");
		var result = compiler().compile(List.of(SOURCE, joined), "j", false);
		assertThat(result.sql()).contains("FULL JOIN", "ON l.\"id\" = r.\"id\" AND l.\"status\" = r.\"status\"");
		assertThat(result.fields()).extracting("name").containsExactly("amount", "prior_amount");
	}

	@Test
	void alignsUnionByNameAndRejectsMissingFields() {
		var reordered = node("""
				{"id":"r","kind":"SELECT","inputs":["s"],"fields":["amount","status","id"]}
				""");
		var union = node("""
				{"id":"u","kind":"UNION","inputs":["s","r","s"]}
				""");
		var result = compiler().compile(List.of(SOURCE, reordered, union), "u", false);
		assertThat(result.sql()).contains("UNION ALL SELECT \"id\", \"status\", \"amount\" FROM q1 UNION ALL");
		var missing = node("""
				{"id":"r","kind":"SELECT","inputs":["s"],"fields":["id","status"]}
				""");
		assertThatThrownBy(() -> compiler().compile(List.of(SOURCE, missing, union), "u", false))
			.hasMessageContaining("合并输入 2")
			.hasMessageContaining("缺少 amount");
	}

	@Test
	void splitsNullIntoFalseOnlyAndIsolatesOutputs() {
		var split = node("""
				{"id":"b","kind":"SPLIT","inputs":["s"],"steps":[{"kind":"FILTER","expression":{"op":"EQ",
				"args":[{"op":"COLUMN","value":"status"},{"op":"STRING","value":"paid"}]}}]}
				""");
		var quality = node("""
				{"id":"q","kind":"QUALITY","inputs":["b:true"],"operator":"REQUIRED","field":"id","value":"WARN"}
				""");
		var yes = node("""
				{"id":"yes","kind":"OUTPUT","inputs":["q"]}
				""");
		var no = node("""
				{"id":"no","kind":"OUTPUT","inputs":["b:false"]}
				""");
		var graph = List.of(SOURCE, split, quality, yes, no);
		FlowCompiler.validateGraph(graph);
		assertThat(compiler().compileOutput(graph, "yes").gates()).hasSize(1);
		var fallback = compiler().compileOutput(graph, "no");
		assertThat(fallback.sql()).contains("NOT coalesce(", "false)").doesNotContain("__oa_bad");
		assertThat(fallback.parameters()).containsExactly("paid");
		assertThatThrownBy(() -> FlowCompiler.validateGraph(List.of(SOURCE, split, quality, no)))
			.hasMessageContaining("孤立");
		assertThatThrownBy(() -> compiler().compile(graph, "s:false", true)).hasMessageContaining("端口");
	}

	@Test
	void buildsMultipleAggregatesAndWindow() {
		var result = path("""
				{"kind":"AGGREGATE","field":"id","operator":"COUNT_DISTINCT","fields":["status"],"target":"orders"},
				{"kind":"AGGREGATE","field":"amount","operator":"SUM","target":"total"},
				{"kind":"WINDOW","field":"status","operator":"SUM","expression":{"op":"COLUMN","value":"total"},
				"target":"cumulative"}
				""");
		assertThat(result.sql()).contains("COUNT(DISTINCT \"id\")", "GROUP BY \"status\"", "ROWS BETWEEN");
		assertThat(result.fields()).extracting("name").containsExactly("status", "orders", "total", "cumulative");
		assertThat(result.before()).isEmpty();
	}

	@Test
	void bindsFixedPivotValuesAndExpandsMatchingColumns() {
		var result = path("""
				{"kind":"PIVOT","field":"status","fields":["id"],"operator":"SUM",
				"expression":{"op":"COLUMN","value":"amount"},"target":"paid"},
				{"kind":"PIVOT","operator":"SUM",
				"expression":{"op":"COLUMN","value":"amount"},"target":"unpaid"},
				{"kind":"UNPIVOT","fields":["paid","unpaid"],"field":"status","target":"amount"}
				""");
		assertThat(result.parameters()).containsExactly("paid", "unpaid", "paid", "unpaid");
		assertThat(result.sql()).contains("FILTER (WHERE \"status\" = ?)", "CROSS JOIN UNNEST(");
		assertThat(result.fields()).extracting("name").containsExactly("id", "status", "amount");
	}

	@Test
	void extractsAndExpandsStructuredValues() {
		var result = path("""
				{"kind":"DERIVE","target":"tags","expression":{"op":"SPLIT","args":[
				{"op":"JSON_VALUE","args":[{"op":"COLUMN","value":"status"},{"op":"STRING","value":"$.tags"}]},
				{"op":"STRING","value":","}]}},
				{"kind":"EXPLODE","field":"tags","target":"tag"}
				""");
		assertThat(result.parameters()).containsExactly("$.tags", ",");
		assertThat(result.sql()).contains("json_extract_scalar(", "CROSS JOIN UNNEST(\"tags\")");
		assertThat(result.fields().getLast().type()).isEqualTo("varchar");
	}

}
