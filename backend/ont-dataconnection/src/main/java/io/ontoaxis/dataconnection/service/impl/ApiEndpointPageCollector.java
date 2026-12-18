package io.ontoaxis.dataconnection.service.impl;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.ApiEndpointPaginationDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointReadDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.entity.ApiEndpointPageMode;
import tools.jackson.core.JsonPointer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * 每次采集独享的页位置与结果缓冲区。只构造同一 GET 接口的查询参数，禁止跟随响应里的链接。
 * <p>
 * 首屏检查和预览不翻页。同步逐页调用 {@link ApiEndpointRules}，只有明确结束后才交给 {@link ApiEndpointService}
 * 在短事务中复核配置并提交。异常时丢弃本轮缓冲区和游标。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ApiEndpointPageCollector {

	private static final SafeLogger LOG = SafeLogger.getLogger(ApiEndpointPageCollector.class);

	private static final int MAX_ROWS = 10000;

	private static final int MAX_BYTES = 4 * 1024 * 1024;

	private static final long MAX_NANOS = Duration.ofSeconds(45).toNanos();

	private final ApiEndpointReadDTO read;

	private final ApiEndpointPaginationDTO pagination;

	private final long started = System.nanoTime();

	private final Set<String> seen = new HashSet<>();

	private final StringBuilder records = new StringBuilder("[");

	private int count;

	private int total;

	private int bytes = 2;

	private int position;

	private String cursor;

	/**
	 * 每轮从配置的起点重新执行，游标模式首次请求省略位置。
	 * @param read 已校验的接口和来源绑定
	 */
	ApiEndpointPageCollector(ApiEndpointReadDTO read) {
		this.read = read;
		pagination = read.endpoint().rules().pagination();
		if (pagination != null) {
			if (!"GET".equals(read.endpoint().method()))
				throw new BusinessException(400, "API_PAGINATION_METHOD", "仅 GET 接口可自动分页");
			position = pagination.start();
		}
	}

	/**
	 * 构造单页参数，保留原静态查询参数。
	 * @return 当页请求使用的查询键值
	 */
	Map<String, String> buildQuery() {
		checkTime();
		count++;
		var base = read.endpoint().rules().query();
		if (pagination == null)
			return base;
		var query = new LinkedHashMap<>(base);
		if (pagination.mode() != ApiEndpointPageMode.CURSOR)
			query.put(pagination.positionParam(), Integer.toString(position));
		else if (cursor != null)
			query.put(pagination.positionParam(), cursor);
		query.put(pagination.sizeParam(), Integer.toString(pagination.pageSize()));
		return query;
	}

	/**
	 * 提取一页，游标值必须先移出本次响应，防止进入预览和结果。
	 * @param response 本页独有的响应树
	 * @param preview 是否返回脱敏后的原始响应
	 * @return 已完成映射的当页记录
	 */
	ApiEndpointResultDTO extractPage(JsonNode response, boolean preview) {
		checkTime();
		var rules = read.endpoint().rules();
		if (pagination != null) {
			var items = response.at(rules.recordsPath());
			if (!items.isArray())
				throw invalidPage("API_PAGE_NOT_ARRAY");
			if (pagination.mode() == ApiEndpointPageMode.CURSOR)
				cursor = readCursor(response);
		}
		var page = ApiEndpointRules.extract(response, rules, preview);
		if (pagination != null && pagination.mode() != ApiEndpointPageMode.CURSOR && !preview && page.recordCount() > 0
				&& !seen.add(digest(response.at(rules.recordsPath()))))
			throw invalidPage("API_PAGE_REPEATED");
		return page;
	}

	/**
	 * 只允许字符串和整数游标，取消空游标。缺失字段单独报告，避免配置拼错导致只同步第一页。
	 * @param response 远端响应对象
	 * @return 下次请求的游标，空串或显式 null 表示结束
	 */
	private String readCursor(JsonNode response) {
		var path = JsonPointer.compile(pagination.nextCursorPath());
		if (!(response.at(path.head()) instanceof ObjectNode parent))
			throw invalidPage("API_CURSOR_MISSING");
		var node = parent.remove(path.last().getMatchingProperty());
		if (node == null || node.isMissingNode())
			throw invalidPage("API_CURSOR_MISSING");
		if (node.isNull())
			return null;
		if (!node.isString() && !node.isIntegralNumber())
			throw invalidPage("API_CURSOR_FORMAT");
		String value = node.asString();
		if (value.isEmpty())
			return null;
		if (value.isBlank() || value.length() > 2048 || value.chars().anyMatch(Character::isISOControl)
				|| value.matches("(?i)^(basic|bearer) +.*"))
			throw invalidPage("API_CURSOR_FORMAT");
		if (!seen.add(value))
			throw invalidPage("API_CURSOR_REPEATED");
		return value;
	}

	/**
	 * 以映射前的整页记录识别远端忽略分页参数的情况，避免映射字段相同导致误判。
	 * @param items 远端原始记录数组
	 * @return 仅保留在本轮内的摘要
	 */
	private static String digest(JsonNode items) {
		try {
			return Base64.getEncoder()
				.encodeToString(java.security.MessageDigest.getInstance("SHA-256")
					.digest(items.toString().getBytes(StandardCharsets.UTF_8)));
		}
		catch (java.security.NoSuchAlgorithmException ex) {
			throw new IllegalStateException("运行环境缺少 SHA-256", ex);
		}
	}

	/**
	 * 追加经过校验的完整 JSON 数组，避免跨页反序列化引起的数字精度变化。
	 * @param page 已提取记录
	 * @param response 本页响应，用于确认是否还有下一页
	 * @return 是否需要继续读取
	 */
	boolean appendPage(ApiEndpointResultDTO page, JsonNode response) {
		int rows = page.recordCount();
		if (rows > 0) {
			String json = page.recordsJson();
			bytes += json.getBytes(StandardCharsets.UTF_8).length - 2 + (total == 0 ? 0 : 1);
			if (bytes > MAX_BYTES || total + rows > MAX_ROWS)
				throw new BusinessException(413, "API_BATCH_LIMIT", "整批结果最多 10000 条、4 MiB");
			if (total != 0)
				records.append(',');
			records.append(json, 1, json.length() - 1);
			total += rows;
		}
		boolean more = hasNext(response, rows);
		LOG.trace("接口分页提取 endpointId={} page={} rows={} total={} bytes={} more={}", read.endpoint().id(), count, rows,
				total, bytes, more);
		if (more && count >= pagination.maxPages())
			throw new BusinessException(413, "API_PAGE_LIMIT", "已达到页数上限，尚未收到结束标记");
		checkTime();
		return more;
	}

	/**
	 * 页码与偏移模式默认读到空页，兼容远端限制每页大小的情况。明确配置结束标记时以该标记为准。
	 * @param response 本页响应
	 * @param rows 本页实际记录数
	 * @return 是否还有下一页
	 */
	private boolean hasNext(JsonNode response, int rows) {
		if (pagination == null)
			return false;
		if (pagination.mode() == ApiEndpointPageMode.CURSOR)
			return cursor != null;
		position += pagination.mode() == ApiEndpointPageMode.PAGE ? 1 : rows;
		if (pagination.hasMorePath().isEmpty())
			return rows > 0;
		var more = response.at(pagination.hasMorePath());
		if (!more.isBoolean() || more.asBoolean() && rows == 0)
			throw invalidPage("API_MORE_INVALID");
		return more.asBoolean();
	}

	/**
	 * 每次外呼前后检查整批时限，单次请求另有网络超时。
	 */
	private void checkTime() {
		if (pagination != null && System.nanoTime() - started > MAX_NANOS)
			throw new BusinessException(504, "API_PAGE_TIMEOUT", "整批分页采集超时");
	}

	/**
	 * 用稳定错误码区分循环、缺失路径及格式异常。
	 * @param code 受控的失败分类
	 * @return 不暴露分页令牌或响应正文的失败信息
	 */
	private static BusinessException invalidPage(String code) {
		return new BusinessException(424, code, "请核对分页参数、记录数组及结束条件");
	}

	/**
	 * 读取本轮已发送的请求数。
	 * @return 已请求的页数，含结束空页
	 */
	int pageCount() {
		return count;
	}

	/**
	 * 仅在末页调用一次，补齐结果数组的结束符。
	 * @return 待原子提交的完整结果
	 */
	ApiEndpointResultDTO finishBatch() {
		return new ApiEndpointResultDTO("", records.append(']').toString(), total, null);
	}

}
