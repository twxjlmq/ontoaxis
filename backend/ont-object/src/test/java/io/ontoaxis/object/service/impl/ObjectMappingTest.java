package io.ontoaxis.object.service.impl;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.dto.DatasetPreviewDTO;
import io.ontoaxis.dataset.service.DatasetService;
import io.ontoaxis.object.dto.ObjectPropertyDTO;
import io.ontoaxis.object.dto.ObjectTypeDefinitionDTO;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 验证类型映射的精确值转换、固定版本、样例主键判重与数据质量边界。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ObjectMappingTest {

	private final DatasetService datasets = mock(DatasetService.class);

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "subject", "操作人");

	private final ObjectMappingService service = new ObjectMappingService(datasets);

	private ObjectPropertyDTO field(String key, String type) {
		boolean decimal = type.equals("DECIMAL");
		return new ObjectPropertyDTO(key, key, type, true, type.equals("ENUM") ? List.of("已付款", "已退回") : List.of(), "",
				decimal ? 20 : 0, decimal ? 2 : 0, "", "", "TEXT", false, "DATASET", key, "");
	}

	private ObjectTypeDefinitionDTO definition(List<ObjectPropertyDTO> fields, String key) {
		return new ObjectTypeDefinitionDTO("Invoice", "发票", "", key, List.of(key), "source", 3, fields, "EXPERIMENTAL",
				"NORMAL", "发票", "lucide:boxes", "#2266AA", "", "", "");
	}

	@Test
	void mapsByNameAndChecksEachSampleKey() {
		when(datasets.columns(actor, "source", 3)).thenReturn(List.of(new DatasetColumnDTO("state", "varchar", ""),
				new DatasetColumnDTO("id", "integer", ""), new DatasetColumnDTO("amount", "decimal(18,2)", "")));
		var rows = List.of(List.of("已付款", "1", "9007199254740993.10"), List.of("非法内容", "01", "0.001"),
				Arrays.asList("已付款", null, "1"));
		when(datasets.read(eq(actor), eq("source"), any()))
			.thenReturn(new DatasetPreviewDTO("sample", Instant.EPOCH, rows, true, List.of(), List.of(), List.of()));
		var result = service.preview(actor,
				definition(List.of(field("id", "INTEGER"), field("amount", "DECIMAL"), field("state", "ENUM")), "id"));
		assertThat(result.rows().getFirst()).containsExactly("1", "9007199254740993.10", "已付款");
		assertThat(result.rows().getLast().getFirst()).isNull();
		assertThat(result.truncated()).isTrue();
		assertThat(result.readAt()).isEqualTo(Instant.EPOCH);
		assertThat(String.join(" ", result.issues())).contains("第 2 行", "主键", "重复", "精度", "枚举", "第 3 行", "必填")
			.doesNotContain("非法内容");
		var schema = new JsonMapper().readTree(result.schema());
		assertThat(schema.at("/additionalProperties").asBoolean()).isFalse();
		assertThat(schema.at("/properties/state/enum/1").asString()).isEqualTo("已退回");
		assertThat(schema.at("/properties/amount/x-scale").asInt()).isEqualTo(2);
	}

	@Test
	void rejectsLossyMappingsBeforeReading() {
		var amount = field("amount", "DECIMAL");
		assertThatThrownBy(
				() -> PropertyValues.checkColumn(amount, new DatasetColumnDTO("amount", "decimal(18,3)", "")))
			.hasMessageContaining("精度");
		assertThatThrownBy(
				() -> PropertyValues.checkColumn(amount, new DatasetColumnDTO("amount", "decimal(20,2)", "元")))
			.hasMessageContaining("单位");
		assertThatThrownBy(() -> PropertyValues.normalize(amount, "1e100000")).hasMessageContaining("小数");
		assertThatThrownBy(() -> service.preview(actor, definition(List.of(amount), "amount")))
			.hasMessageContaining("主键");
		assertThatThrownBy(() -> service.preview(actor, definition(List.of(field("key", "STRING")), "id")))
			.hasMessageContaining("标题");
	}

	@Test
	void preservesLocalAndZonedTimeSemantics() {
		var time = field("created", "DATETIME");
		assertThat(PropertyValues.normalize(time, "2026-12-18 01:00:00")).isEqualTo("2026-12-18T01:00:00");
		assertThat(PropertyValues.normalize(time, "2026-12-18 09:00:00 Asia/Shanghai"))
			.isEqualTo("2026-12-18T01:00:00Z");
		assertThatThrownBy(() -> PropertyValues.normalize(time, "2026-11-01 01:30:00 America/New_York"))
			.hasMessageContaining("格式");
	}

}
