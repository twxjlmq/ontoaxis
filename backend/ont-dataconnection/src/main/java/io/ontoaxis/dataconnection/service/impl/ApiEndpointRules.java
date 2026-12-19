package io.ontoaxis.dataconnection.service.impl;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.ApiEndpointRulesDTO;
import io.ontoaxis.dataconnection.entity.ApiEndpointPageMode;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.dto.SaveApiEndpointDTO;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 限定相对路径、业务参数和 JSON Pointer 的求值范围，不执行脚本或任意表达式。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
final class ApiEndpointRules {

	private static final SafeLogger LOG = SafeLogger.getLogger(ApiEndpointRules.class);

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS, DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
		.build();

	private static final Pattern SEGMENT = Pattern.compile("[\\p{L}\\p{N}_~.-]+");

	private static final Pattern CREDENTIAL = Pattern
		.compile("password|passwd|pwd|authorization|cookie|credential|secret|token|apikey|accesskey"
				+ "|privatekey|sessionid|signature|bearer|^auth$|^key$");

	private static final Pattern AUTH_VALUE = Pattern.compile("(?is)^(?:basic|bearer)\\s+.*");

	private static final int MAX_BYTES = 512 * 1024;

	private static final int MAX_ROWS = 1000;

	/**
	 * 仅提供无状态校验与提取函数。
	 */
	private ApiEndpointRules() {
	}

	/**
	 * 仅接受附加在来源地址下的路径段。拒绝 URI 解析器二次解码可能改变的路径。
	 * @param command 校验形状后的定义
	 */
	static void validate(SaveApiEndpointDTO command) {
		String path = command.path();
		if (!path.isEmpty()) {
			for (String segment : path.split("/", -1)) {
				if (!SEGMENT.matcher(segment).matches() || segment.equals(".") || segment.equals(".."))
					throw invalid("RELATIVE_PATH");
			}
		}
		if (!List.of("GET", "POST").contains(command.method()) || !plain(command.name()))
			throw invalid("METHOD_OR_NAME");
		var rules = command.rules();
		for (var pair : rules.query().entrySet()) {
			if (!isAllowedParameterName(pair.getKey()) || !plain(pair.getValue()) || pair.getValue().length() > 512)
				throw invalid("QUERY_PARAMETER");
		}
		if (!rules.body().isEmpty()) {
			if (!"POST".equals(command.method()))
				throw invalid("GET_WITH_BODY");
			try {
				JsonNode body = JSON.readTree(rules.body());
				if (body == null || (!body.isObject() && !body.isArray()))
					throw invalid("BODY_TYPE");
				guard(body, 0);
			}
			catch (JacksonException ex) {
				LOG.debug("接口请求体无法解析 stage=validation reason=INVALID_JSON", ex);
				throw new BusinessException(422, "API_RULE_INVALID", "请求体须为合法 JSON", ex);
			}
		}
		pointer(rules.recordsPath());
		if (rules.pagination() != null)
			validatePagination(command.method(), rules);
		for (var field : rules.fields().entrySet()) {
			if (!isAllowedParameterName(field.getKey()))
				throw invalid("FIELD_NAME");
			pointer(field.getValue());
		}
	}

	/**
	 * 分页位置和条数不能覆盖已配置的查询参数。游标仅在当前请求内传递，必须与业务记录分离。
	 * @param method 请求方式
	 * @param rules 待保存的提取规则
	 */
	private static void validatePagination(String method, ApiEndpointRulesDTO rules) {
		var page = rules.pagination();
		if (!"GET".equals(method) || page.mode() == null || page.pageSize() < 1 || page.pageSize() > MAX_ROWS
				|| page.start() < 0 || page.start() > 1000000000 || page.maxPages() < 1 || page.maxPages() > 100)
			throw invalid("PAGE_BOUNDS");
		boolean cursor = page.mode() == ApiEndpointPageMode.CURSOR;
		boolean pageToken = cursor && page.positionParam() != null
				&& page.positionParam().matches("(?i)page[-_]?token");
		if ((!pageToken && !isAllowedParameterName(page.positionParam())) || !isAllowedParameterName(page.sizeParam())
				|| page.positionParam().equalsIgnoreCase(page.sizeParam())
				|| rules.query()
					.keySet()
					.stream()
					.anyMatch(k -> k.equalsIgnoreCase(page.positionParam()) || k.equalsIgnoreCase(page.sizeParam())))
			throw invalid("PAGE_PARAMETER");
		pointer(page.nextCursorPath());
		pointer(page.hasMorePath());
		if (cursor) {
			if (page.start() != 0 || !page.hasMorePath().isEmpty() || page.nextCursorPath().isEmpty()
					|| page.nextCursorPath().equals(rules.recordsPath())
					|| page.nextCursorPath().startsWith(rules.recordsPath() + "/"))
				throw invalid("CURSOR_PATH");
			String name = tools.jackson.core.JsonPointer.compile(page.nextCursorPath()).last().getMatchingProperty();
			if (sensitive(name) && !name.matches("(?i)next[-_]?(page[-_]?)?token"))
				throw invalid("CURSOR_CREDENTIAL");
		}
		else if (!page.nextCursorPath().isEmpty())
			throw invalid("NUMBERED_PAGE_CURSOR");
	}

	/**
	 * 限制查询参数名、输出字段名的长度和字符范围。
	 * @param name 查询键或输出字段名
	 * @return 是否符合业务键约束
	 */
	private static boolean isAllowedParameterName(String name) {
		return name != null && name.length() <= 80 && SEGMENT.matcher(name).matches() && !sensitive(name);
	}

	/**
	 * 识别常见认证键及可能改变对象原型的保留名称。
	 * @param name 外部 JSON 属性或查询键
	 * @return 是否疑似认证信息
	 */
	private static boolean sensitive(String name) {
		String normalized = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
		return CREDENTIAL.matcher(normalized).find() || normalized.equals("proto") || normalized.equals("constructor")
				|| normalized.equals("prototype");
	}

	/**
	 * 禁止将认证头粘贴至普通文本参数。
	 * @param value 请求文本
	 * @return 是否为不含控制字符的普通参数
	 */
	private static boolean plain(String value) {
		return value != null && value.chars().noneMatch(Character::isISOControl)
				&& !AUTH_VALUE.matcher(value.stripLeading()).matches();
	}

	/**
	 * 只允许有限深度和标准转义，不执行表达式。
	 * @param path RFC 6901 指针，空串代表当前对象
	 */
	private static void pointer(String path) {
		if (!plain(path) || path.length() > 256 || !path.isEmpty() && !path.startsWith("/")
				|| path.matches(".*~(?![01]).*") || path.chars().filter(c -> c == '/').count() > 16)
			throw invalid("JSON_POINTER");
	}

	/**
	 * 拒绝凭据字段和异常嵌套，避免把认证信息当作业务数据持久化。
	 * @param node 请求或响应 JSON
	 * @param depth 当前深度
	 */
	private static void guard(JsonNode node, int depth) {
		if (depth > 32)
			throw invalid("JSON_DEPTH");
		if (node.isString() && AUTH_VALUE.matcher(node.asString().stripLeading()).matches())
			throw invalid("CREDENTIAL_VALUE");
		if (node.isObject()) {
			for (var pair : node.properties()) {
				if (sensitive(pair.getKey()))
					throw invalid("RESERVED_FIELD");
				guard(pair.getValue(), depth + 1);
			}
		}
		else if (node.isArray()) {
			for (JsonNode item : node)
				guard(item, depth + 1);
		}
	}

	/**
	 * 只返回完整记录，不把超限结果静默截断为成功快照。
	 * @param response 已校验来源返回的 JSON
	 * @param rules 保存的提取规则
	 * @param preview 是否同时返回原始响应
	 * @return 受限提取结果
	 */
	static ApiEndpointResultDTO extract(JsonNode response, ApiEndpointRulesDTO rules, boolean preview) {
		String raw = response.toString();
		if (raw.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES)
			throw limit();
		guard(response, 0);
		var records = response.at(rules.recordsPath());
		if (!records.isArray() && !records.isObject())
			throw missing();
		if (records.isArray() && records.size() > MAX_ROWS)
			throw limit();
		var rows = JSON.createArrayNode();
		Iterable<JsonNode> values = records.isObject() ? List.of(records) : records;
		long bytes = 2;
		for (var value : values) {
			JsonNode row = value;
			if (!rules.fields().isEmpty()) {
				var mapped = JSON.createObjectNode();
				for (var field : rules.fields().entrySet()) {
					var projected = value.at(field.getValue());
					if (projected.isMissingNode())
						throw missing();
					mapped.set(field.getKey(), projected);
				}
				row = mapped;
			}
			bytes += row.toString().getBytes(StandardCharsets.UTF_8).length + (rows.isEmpty() ? 0 : 1);
			if (bytes > MAX_BYTES)
				throw limit();
			rows.add(row);
		}
		LOG.trace("接口提取完成 stage=extract rows={} bytes={} preview={}", rows.size(), bytes, preview);
		return new ApiEndpointResultDTO(preview ? raw : "", rows.toString(), rows.size(), null);
	}

	/**
	 * 按受控分类记录拒绝原因，外部错误保持一致。
	 * @param reason 不含业务数据的固定原因
	 * @return 统一输入错误，不附带请求或响应正文
	 */
	private static BusinessException invalid(String reason) {
		LOG.debug("接口校验拒绝 stage=validation reason={}", reason);
		return new BusinessException(422, "API_RULE_INVALID", "请检查接口路径、敏感参数及提取规则");
	}

	/**
	 * 记录或字段未命中时终止整批提取。
	 * @return 拒绝用错误路径覆盖旧数据
	 */
	private static BusinessException missing() {
		return new BusinessException(424, "API_FIELD_MISSING", "记录或字段路径不存在，请核对提取规则");
	}

	/**
	 * 超限时不截断输出，避免覆盖完整结果。
	 * @return 超过提取规模上限
	 */
	private static BusinessException limit() {
		return new BusinessException(413, "API_RESULT_LIMIT", "请缩小范围，每次最多 1000 条、512 KiB");
	}

}
