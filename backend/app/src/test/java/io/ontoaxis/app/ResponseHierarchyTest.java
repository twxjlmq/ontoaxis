package io.ontoaxis.app;

import java.util.ArrayList;
import java.util.List;

import io.ontoaxis.platform.web.BaseResponse;
import io.ontoaxis.platform.web.DataResponse;
import io.ontoaxis.platform.web.ListResponse;
import io.ontoaxis.platform.web.PageData;
import io.ontoaxis.platform.web.PageRequest;
import io.ontoaxis.platform.web.PageResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证响应继承的公共状态、只读数据及JSON兼容性。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ResponseHierarchyTest {

	private final JsonMapper jsonMapper = JsonMapper.builder().build();

	/** 默认成功值只由基类初始化，所有响应可以作为基础状态使用。 */
	@Test
	void inheritsDefaultAndExplicitStatus() {
		List<BaseResponse> responses = List.of(BaseResponse.success(), DataResponse.success("value"),
				ListResponse.success(List.of("value")), PageResponse.success(List.of("value"), 1, new PageRequest()));
		for (BaseResponse response : responses) {
			assertThat(response.getCode()).isEqualTo(200);
			assertThat(response.getMsg()).isEqualTo("成功");
		}
		DataResponse<String> created = new DataResponse<>(201, "已创建", "value");
		assertThat(created.getCode()).isEqualTo(201);
		assertThat(created.getMsg()).isEqualTo("已创建");
		assertThat(created.getData()).isEqualTo("value");
		BaseResponse denied = new BaseResponse(403, "未授权");
		assertThat(denied.getCode()).isEqualTo(403);
	}

	/** 基础JSON仅code/msg，单对象仅增加data，继承不产生重复字段或额外包装。 */
	@Test
	void preservesBaseAndObjectJson() {
		var base = this.jsonMapper.readTree(this.jsonMapper.writeValueAsString(BaseResponse.success()));
		assertThat(base.size()).isEqualTo(2);
		assertThat(base.get("code").asInt()).isEqualTo(200);
		assertThat(base.has("msg")).isTrue();
		assertThat(base.has("data")).isFalse();
		var data = this.jsonMapper.readTree(this.jsonMapper.writeValueAsString(DataResponse.success("value")));
		assertThat(data.size()).isEqualTo(3);
		assertThat(data.get("data").toString()).isEqualTo("\"value\"");
	}

	/** 列表是DataResponse的List特化，并固定输入集合避免外部修改响应。 */
	@Test
	void preservesListSpecializationAndSnapshot() {
		List<String> original = new ArrayList<>(List.of("one"));
		DataResponse<List<String>> response = ListResponse.success(original);
		original.add("two");
		assertThat(response.getData()).containsExactly("one");
		assertThatThrownBy(() -> response.getData().add("three")).isInstanceOf(UnsupportedOperationException.class);
		var json = this.jsonMapper.readTree(this.jsonMapper.writeValueAsString(response));
		assertThat(json.size()).isEqualTo(3);
		assertThat(json.get("data").isArray()).isTrue();
		assertThat(json.get("data").size()).isEqualTo(1);
	}

	/** 分页是DataResponse的PageData特化，保留元数据及列表快照。 */
	@Test
	void preservesPageSpecializationAndJson() {
		PageRequest request = new PageRequest();
		request.setPage(2);
		request.setPageSize(5);
		DataResponse<PageData<String>> response = PageResponse.success(List.of("one"), 6, request);
		assertThat(response.getData().page()).isEqualTo(2);
		var json = this.jsonMapper.readTree(this.jsonMapper.writeValueAsString(response));
		assertThat(json.size()).isEqualTo(3);
		assertThat(json.get("data").get("items").isArray()).isTrue();
		assertThat(json.get("data").get("total").asInt()).isEqualTo(6);
		assertThat(json.get("data").get("page").asInt()).isEqualTo(2);
		assertThat(json.get("data").get("pageSize").asInt()).isEqualTo(5);
	}

}
