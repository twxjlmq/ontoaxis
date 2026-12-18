package io.ontoaxis.dataconnection.service.impl;

import java.time.Instant;
import java.util.Map;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.ApiEndpointDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointPaginationDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointReadDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointRulesDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.dto.SaveApiEndpointDTO;
import io.ontoaxis.dataconnection.entity.ApiEndpointPageMode;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import io.ontoaxis.dataconnection.integration.RemoteSourceClient;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 验证页位置推进、整批提交及错误时不覆盖上次成功结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
class ApiEndpointPaginationTest {

	private static final String ADDRESS = "https://api.example/v1/orders";

	private final JsonMapper json = new JsonMapper();

	private final AuthenticatedIdentity actor = new AuthenticatedIdentity("issuer", "owner", "name");

	private final ApiEndpointService endpoints = mock(ApiEndpointService.class);

	private final RemoteSourceClient remote = mock(RemoteSourceClient.class);

	private final ApiEndpointFetchService service = new ApiEndpointFetchService(endpoints, remote,
			mock(SourceCredentials.class));

	/**
	 * 准备带查询条件及映射的分页接口。
	 * @param mode 分页方式
	 * @param hasMore 布尔终止标志路径，可为空串
	 * @param maxPages 最大请求页数
	 * @return 已核实归属的接口绑定
	 */
	private ApiEndpointReadDTO prepare(ApiEndpointPageMode mode, String hasMore, int maxPages) {
		boolean cursor = mode == ApiEndpointPageMode.CURSOR;
		var pagination = new ApiEndpointPaginationDTO(mode, cursor ? "pageToken" : "index", "rows", cursor ? 0 : 1, 5,
				maxPages, cursor ? "/meta/nextPageToken" : "", hasMore);
		var rules = new ApiEndpointRulesDTO(Map.of("type", "new"), "", "/items", Map.of("编号", "/id"), pagination);
		ApiEndpointRules.validate(new SaveApiEndpointDTO("订单", "GET", "orders", rules, true, 0, null));
		var endpoint = new ApiEndpointDTO("id", "订单", "GET", "orders", rules, true, 1, Instant.EPOCH, "owner", null, 0,
				null);
		var source = new ResourceBindingDTO("source", "rest-api", "https://api.example/v1", RemoteAuthType.NONE, null,
				0L);
		var read = new ApiEndpointReadDTO(source, endpoint, 0);
		when(endpoints.begin(eq(actor), eq("source"), eq(0L), eq("id"), eq(1L), anyBoolean(), eq(false)))
			.thenReturn(read);
		when(endpoints.complete(eq(actor), eq(read), any(), anyBoolean()))
			.thenAnswer(invocation -> invocation.getArgument(2));
		return read;
	}

	/**
	 * 请求只发往原接口，查询参数必须保留静态条件。
	 * @param position 当前页码或偏移量
	 * @param body 该页响应
	 */
	private void page(int position, String body) {
		when(remote.fetchApi(ADDRESS, "GET", Map.of("type", "new", "index", String.valueOf(position), "rows", "5"), "",
				null))
			.thenReturn(json.readTree(body));
	}

	/**
	 * 通过公开服务执行已登记接口。
	 * @return 本次接口手动同步结果
	 */
	private ApiEndpointResultDTO sync() {
		return service.execute(actor, "source", 0, "id", 1, false, true);
	}

	/**
	 * 旧规则不需要补齐分页字段。分页预览只调用第一页，之后同步即使未满一页也依据显式标记继续。
	 */
	@Test
	void previewsFirstPageAndCommitsOnce() {
		assertThat(json.readValue("""
				{"query":{},"recordsPath":"","fields":{},"body":""}
				""", ApiEndpointRulesDTO.class).pagination()).isNull();
		var read = prepare(ApiEndpointPageMode.PAGE, "/more", 4);
		page(1, """
				{"items":[{"id":9007199254740993}],"more":true}
				""");
		page(2, """
				{"items":[{"id":3}],"more":false}
				""");
		var preview = service.execute(actor, "source", 0, "id", 1, false, false);
		assertThat(preview.recordCount()).isEqualTo(1);
		verify(remote, times(1)).fetchApi(eq(ADDRESS), eq("GET"), any(), eq(""), isNull());
		verify(endpoints, never()).complete(any(), any(), any(), anyBoolean());
		var result = sync();
		assertThat(result.recordsJson()).isEqualTo("[{\"编号\":9007199254740993},{\"编号\":3}]");
		verify(endpoints).complete(actor, read, result, false);
	}

	/**
	 * 定时同步按实际记录数推进偏移，空页结束。
	 */
	@Test
	void schedulesByActualOffset() {
		var read = prepare(ApiEndpointPageMode.OFFSET, "", 3);
		page(1, "{\"items\":[{\"id\":1},{\"id\":2}]}");
		page(3, "{\"items\":[{\"id\":3}]}");
		page(4, "{\"items\":[]}");
		service.syncScheduled(actor, "source", 0, "id", 1);
		verify(endpoints, times(2)).verify(actor, read);
		verify(endpoints).complete(actor, read,
				new ApiEndpointResultDTO("", "[{\"编号\":1},{\"编号\":2},{\"编号\":3}]", 3, null), true);
	}

	/**
	 * 游标作为参数原值传递，包含 URL 字符也不改变外呼地址。预览、同步均不得输出游标。
	 */
	@Test
	void forwardsCursorWithoutExposingIt() {
		prepare(ApiEndpointPageMode.CURSOR, "", 2);
		String first = "{\"items\":[{\"id\":4}],\"meta\":{\"nextPageToken\":\"a/b?c=1\"}}";
		when(remote.fetchApi(ADDRESS, "GET", Map.of("type", "new", "rows", "5"), "", null))
			.thenAnswer(invocation -> json.readTree(first));
		when(remote.fetchApi(ADDRESS, "GET", Map.of("type", "new", "rows", "5", "pageToken", "a/b?c=1"), "", null))
			.thenReturn(json.readTree("{\"items\":[{\"id\":5}],\"meta\":{\"nextPageToken\":null}}"));
		assertThat(service.execute(actor, "source", 0, "id", 1, false, false).responseJson()).doesNotContain("a/b?c=1");
		assertThat(sync().recordsJson()).isEqualTo("[{\"编号\":4},{\"编号\":5}]");
	}

	/**
	 * 拒绝重复的游标、远端无视分页的重复页和超出页数上限的半批数据。
	 */
	@Test
	void refusesCyclesAndPartialBatches() {
		prepare(ApiEndpointPageMode.CURSOR, "", 4);
		when(remote.fetchApi(eq(ADDRESS), eq("GET"), any(), eq(""), isNull()))
			.thenAnswer(invocation -> json.readTree("{\"items\":[],\"meta\":{\"nextPageToken\":\"again\"}}"));
		assertThat(assertThrows(BusinessException.class, this::sync).code()).isEqualTo("API_CURSOR_REPEATED");
		prepare(ApiEndpointPageMode.PAGE, "", 4);
		page(1, "{\"items\":[{\"id\":1}]}");
		page(2, "{\"items\":[{\"id\":1}]}");
		assertThat(assertThrows(BusinessException.class, this::sync).code()).isEqualTo("API_PAGE_REPEATED");
		prepare(ApiEndpointPageMode.PAGE, "", 1);
		assertThat(assertThrows(BusinessException.class, this::sync).code()).isEqualTo("API_PAGE_LIMIT");
		verify(endpoints, never()).complete(any(), any(), any(), anyBoolean());
	}

	/**
	 * 后续页缺字段、授权失败或终止标志不合法，不得保存已提取的部分结果。
	 */
	@Test
	void rejectsBrokenSecondPage() {
		prepare(ApiEndpointPageMode.PAGE, "/more", 2);
		page(1, "{\"items\":[{\"id\":1}],\"more\":true}");
		page(2, "{\"items\":[{}],\"more\":false}");
		assertThat(assertThrows(BusinessException.class, this::sync).code()).isEqualTo("API_FIELD_MISSING");
		page(2, "{\"items\":[]}");
		assertThat(assertThrows(BusinessException.class, this::sync).code()).isEqualTo("API_MORE_INVALID");
		when(remote.fetchApi(ADDRESS, "GET", Map.of("type", "new", "index", "2", "rows", "5"), "", null))
			.thenThrow(new BusinessException(424, "AUTH", "远程授权失败"));
		assertThat(assertThrows(BusinessException.class, this::sync).code()).isEqualTo("AUTH");
		verify(endpoints, never()).complete(any(), any(), any(), anyBoolean());
	}

	/**
	 * 聚合结果可以超过单页上限，在整批上限处拒绝多余记录且不提交。
	 */
	@Test
	void enforcesBatchRowLimit() {
		prepare(ApiEndpointPageMode.PAGE, "/more", 20);
		for (int p = 1; p <= 11; p++) {
			var items = json.createArrayNode();
			for (int row = 0; row < 1000; row++)
				items.addObject().put("id", p * 1000 + row);
			page(p, "{\"items\":" + items + ",\"more\":" + (p < 11) + "}");
		}
		assertThat(assertThrows(BusinessException.class, this::sync).code()).isEqualTo("API_BATCH_LIMIT");
		verify(endpoints, never()).complete(any(), any(), any(), anyBoolean());
	}

	/**
	 * 分页配置不得覆盖固定参数或触发 POST 的自动重放。
	 */
	@Test
	void rejectsPostAndQueryConflicts() {
		var rules = prepare(ApiEndpointPageMode.PAGE, "", 2).endpoint().rules();
		var conflict = new ApiEndpointRulesDTO(Map.of("index", "3"), "", rules.recordsPath(), rules.fields(),
				rules.pagination());
		assertThrows(BusinessException.class, () -> ApiEndpointRules
			.validate(new SaveApiEndpointDTO("订单", "GET", "orders", conflict, true, 0, null)));
		assertThrows(BusinessException.class,
				() -> ApiEndpointRules.validate(new SaveApiEndpointDTO("订单", "POST", "orders", rules, true, 0, null)));
	}

}
