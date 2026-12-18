package io.ontoaxis.core.util;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;

/**
 * 在写入 SLF4J 前统一脱敏日志参数，普通命名字段无需登记。
 *
 * <h2>记录业务日志</h2> 在业务类中用 {@link #getLogger(Class)} 创建记录器，日志类别和级别配置沿用该类。 模板使用固定文字，动态值按
 * {@code 字段名={}} 的顺序传入，字段之间用空格或逗号分隔。 <pre>{@code
 * private static final SafeLogger LOG = SafeLogger.getLogger(SourceProbe.class);
 *
 * void recordSuccess() {
 *     LOG.trace("收到分页 page={} bytes={}", 1, 2048);
 *     LOG.debug("选择连接器 connector={}", "postgresql");
 *     LOG.info("试连成功 sourceId={} elapsedMs={}", "src-01", 86);
 * }
 *
 * void recordFailure(Exception cause) {
 *     LOG.error("试连失败 stage={} cause={}", "connect", cause);
 * }
 * }</pre> 传入 {@link IllegalStateException} 时，最后一条日志的正文为
 * {@code 试连失败 stage=connect cause=IllegalStateException}，下方显示抛出位置和原因链。 也可以使用
 * {@code LOG.error("试连失败 stage={}", "connect", cause)}。第一项未被隐藏的异常提供堆栈，
 * 其余异常参数只显示类型。仅保留受控业务提示，不输出驱动或远端异常原文。需要按运行结果选择级别时使用
 * {@link #log(Level, String, Object...)}。
 *
 * <h2>识别脱敏结果</h2> 默认各级别共用敏感字段黑名单。以下示例使用虚构值演示过滤效果，业务代码应避免传入真实凭据。 <pre>{@code
 * LOG.warn("认证失败 status={} access_token={}", 401, "demo");
 * // 认证失败 status=401 access_token=[REDACTED]
 * }</pre> 单独使用 {@code {}} 会隐藏对应参数。业务对象和容器也会被隐藏，应选取必要的标识或数量， 避免拼接字符串、序列化请求或调用异常的
 * {@code getMessage()}。
 *
 * <h2>本机调试</h2> {@code ontoaxis.logging.masking-enabled=false} 关闭内置与自定义字段脱敏，重启生效。
 * 默认开启。无论开关状态，均使用命名参数，保留换行、长度和异常链限制。 业务代码不得传入密码、令牌或完整连接串。
 *
 * <h2>追加敏感字段</h2> 在部署配置中设置 {@code ontoaxis.logging.sensitive-fields}，或设置环境变量
 * {@code ONTOAXIS_LOGGING_SENSITIVE_FIELDS=employeeNo,合同编号}，重启后端后生效。
 * 自定义规则保留内置规则，忽略大小写、下划线、连字符和点号后按完整字段名匹配。 <pre>{@code
 * LOG.info("导入完成 employee_no={} employeeNoCount={}", "E001", 3);
 * // 导入完成 employee_no=[REDACTED] employeeNoCount=3
 * }</pre>
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class SafeLogger {

	private static final String MASK = "[REDACTED]";

	private static final Set<String> SENSITIVE_FIELDS = Set.of("host", "database", "resolvedips", "rejectedip",
			"selectedip", "parametername", "parametervalue", "pwd", "passphrase", "accesskey", "auth", "authcode",
			"accesscode", "authorizationcode", "cookie", "setcookie", "session", "state", "nonce", "codeverifier",
			"pkce", "pin", "otp", "username", "jdbcurl", "connectionstring", "headers", "requestheaders", "authheader",
			"authorizationheader", "requestbody", "responsebody", "sql", "idcard", "idcardnumber", "phone",
			"phonenumber", "mobile", "email", "口令", "验证码", "授权码", "手机号", "手机号码", "身份证号", "银行卡号", "邮箱");

	private static final Set<String> SENSITIVE_SUFFIXES = Set.of("password", "passwd", "passwordhash", "secret",
			"secretkey", "token", "apikey", "privatekey", "credentialkey", "authorization", "sessionid", "credential",
			"credentials", "密码", "令牌", "密钥");

	private static final Pattern FIELD_NAME = Pattern.compile("[\\p{L}0-9_.-]{1,128}");

	// 同时识别命名参数和模板内固定标签，不能识别的赋值单独匹配并拒绝。
	private static final Pattern FIELD = Pattern
		.compile("(?<![^ ,，])([\\p{L}0-9_.-]{1,128})=(\\{\\}|[\\p{L}0-9_.-]{1,128})(?=$|[ ,，])|=|\\{\\}");

	private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");

	private static final Pattern UNSAFE_TEXT = Pattern
		.compile("(?i)jdbc:|://|\\b(?:bearer|basic)\\s+|-----BEGIN |[=\\p{Cc}\\p{Zl}\\p{Zp}]");

	private static final Pattern HOST = Pattern.compile("[-a-zA-Z0-9.:\\[\\]]{1,253}");

	private static final Pattern ORIGIN = Pattern.compile("(?:https?|unknown)://[-a-zA-Z0-9.:\\[\\]]{1,259}");

	private static volatile MaskingPolicy policy = new MaskingPolicy(true, Set.of());

	/**
	 * 同一条日志的所有字段使用同一份脱敏配置。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private record MaskingPolicy(boolean enabled, Set<String> additionalFields) {
	}

	private final Logger delegate;

	private SafeLogger(Class<?> owner) {
		this.delegate = LoggerFactory.getLogger(owner);
	}

	/**
	 * @param owner 产生日志的类
	 * @return 沿用调用类日志类别和级别配置的记录器
	 */
	public static SafeLogger getLogger(Class<?> owner) {
		return new SafeLogger(owner);
	}

	/**
	 * 启用字段脱敏并设置附加字段。
	 * @param fields 附加字段名，空集合表示只使用内置规则
	 */
	public static void configureSensitiveFields(Set<String> fields) {
		configureMasking(true, fields);
	}

	/**
	 * 在启动时统一发布配置，已创建的记录器也使用新规则。
	 * @param enabled 是否启用内置和自定义字段脱敏
	 * @param fields 附加字段名
	 * @throws IllegalArgumentException 字段名不符合格式
	 */
	public static void configureMasking(boolean enabled, Set<String> fields) {
		Set<String> normalized = new HashSet<>();
		for (String field : fields) {
			String name = field.strip();
			if (name.isEmpty())
				continue;
			String key = normalize(name);
			if (!FIELD_NAME.matcher(name).matches() || key.isEmpty())
				throw new IllegalArgumentException("日志敏感字段名仅允许 1 至 128 个字母、数字、点、下划线和连字符，不能仅含分隔符");
			normalized.add(key);
		}
		policy = new MaskingPolicy(enabled, Set.copyOf(normalized));
	}

	/**
	 * @return 是否需要准备解析结果等开销较大的跟踪信息
	 */
	public boolean isTraceEnabled() {
		return this.delegate.isTraceEnabled();
	}

	/** 记录有界的细粒度诊断。 */
	public void trace(String template, Object... arguments) {
		log(Level.TRACE, template, arguments);
	}

	/** 记录步骤、分支和受控摘要。 */
	public void debug(String template, Object... arguments) {
		log(Level.DEBUG, template, arguments);
	}

	/** 记录关键业务结果。 */
	public void info(String template, Object... arguments) {
		log(Level.INFO, template, arguments);
	}

	/** 记录需要关注的拒绝或降级。 */
	public void warn(String template, Object... arguments) {
		log(Level.WARN, template, arguments);
	}

	/** 记录系统故障及经过安全处理的堆栈。 */
	public void error(String template, Object... arguments) {
		log(Level.ERROR, template, arguments);
	}

	/**
	 * 统一过滤后才创建日志事件，避免后端读取原始参数或将末尾异常自动展开。
	 * @param level 日志级别
	 * @param template 固定模板，参数采用 key={} 格式
	 * @param arguments 原始参数，不修改调用方数组
	 */
	public void log(Level level, String template, Object... arguments) {
		if (!this.delegate.isEnabledForLevel(level))
			return;
		if (arguments == null || arguments.length > 32 || template == null || template.length() > 1024
				|| template.indexOf('\\') >= 0 || template.indexOf(':') >= 0
				|| template.chars().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)) {
			this.delegate.atLevel(level).log("日志模板或参数不符合规范");
			return;
		}
		MaskingPolicy current = policy;
		Matcher fields = FIELD.matcher(template);
		StringBuilder sanitized = null;
		Object[] filtered = new Object[arguments.length];
		Throwable failure = null;
		int index = 0;
		while (fields.find()) {
			String name = fields.group(1);
			if (name == null && "=".equals(fields.group())) {
				this.delegate.atLevel(level).log("日志字段格式不符合规范");
				return;
			}
			if (name != null && !"{}".equals(fields.group(2))) {
				if (sensitive(name, current)) {
					if (sanitized == null)
						sanitized = new StringBuilder();
					fields.appendReplacement(sanitized, name + "=" + MASK);
				}
				continue;
			}
			if (index >= arguments.length) {
				this.delegate.atLevel(level).log("日志占位符与参数数量不符");
				return;
			}
			boolean hidden = name == null || sensitive(name, current);
			filtered[index] = hidden ? MASK : filter(name, arguments[index]);
			if (!hidden && failure == null && arguments[index] instanceof Throwable cause)
				failure = cause;
			index++;
		}
		if (sanitized != null)
			template = fields.appendTail(sanitized).toString();
		if (index + 1 == arguments.length && arguments[index] instanceof Throwable cause) {
			template += " exceptionType={}";
			boolean hidden = sensitive("exceptionType", current);
			filtered[index++] = hidden ? MASK : cause.getClass().getSimpleName();
			if (!hidden && failure == null)
				failure = cause;
		}
		if (index != arguments.length) {
			this.delegate.atLevel(level).log("日志占位符与参数数量不符");
			return;
		}
		var event = this.delegate.atLevel(level);
		if (failure != null)
			event.setCause(diagnosticCopy(failure, Collections.newSetFromMap(new IdentityHashMap<>())));
		event.log(template, filtered);
	}

	/**
	 * 只把独立的异常副本交给日志后端，避免编码器再次展开含凭据的原始消息。 优先保留主因，限制异常总数和每层帧数，兼容循环引用和资源关闭异常。
	 */
	private static Throwable diagnosticCopy(Throwable source, Set<Throwable> seen) {
		if (source == null || seen.size() >= 16 || !seen.add(source))
			return null;
		Throwable copy = source instanceof BusinessException business
				? new BusinessException(business.status(), business.code(),
						filterText("message", java.util.Objects.toString(business.getMessage(), business.code())))
				: new Throwable(source.getClass().getName());
		StackTraceElement[] frames = source.getStackTrace();
		copy.setStackTrace(frames.length > 128 ? Arrays.copyOf(frames, 128) : frames);
		copy.initCause(diagnosticCopy(source.getCause(), seen));
		for (Throwable suppressed : source.getSuppressed()) {
			if (seen.size() >= 16)
				break;
			Throwable related = diagnosticCopy(suppressed, seen);
			if (related != null)
				copy.addSuppressed(related);
		}
		return copy;
	}

	/** 字段的大小写、驼峰及常用分隔符写法共享同一条规则。 */
	private static String normalize(String name) {
		return name.replace("_", "").replace("-", "").replace(".", "").toLowerCase(Locale.ROOT);
	}

	/** 自定义字段精确匹配，常见的复合凭据名还按敏感后缀识别。 */
	private static boolean sensitive(String name, MaskingPolicy current) {
		if (!current.enabled())
			return false;
		String key = normalize(name);
		if (current.additionalFields().contains(key) || SENSITIVE_FIELDS.contains(key))
			return true;
		for (String suffix : SENSITIVE_SUFFIXES) {
			if (key.endsWith(suffix))
				return true;
		}
		return false;
	}

	/** 普通标量按原值记录，不调用未知对象的 toString，堆栈由独立的异常参数承载。 */
	private static Object filter(String name, Object value) {
		return switch (value) {
			case null -> null;
			case Throwable failure -> failure.getClass().getSimpleName();
			case Enum<?> type -> type.name();
			case UUID id -> id.toString();
			case Boolean flag -> flag;
			case java.time.Instant instant -> instant.toString();
			case java.time.LocalDate date -> date.toString();
			case java.time.LocalDateTime dateTime -> dateTime.toString();
			case Number number when number instanceof Integer || number instanceof Long || number instanceof Short
					|| number instanceof Byte || number instanceof Double || number instanceof Float ->
				number;
			case String text -> filterText(name, text);
			default -> MASK;
		};
	}

	/** 限制文本长度和高风险内容，保留登录来源及业务错误码原有的格式约束。 */
	private static String filterText(String name, String text) {
		if (name.equals("origin") || name.equals("startOrigin") || name.equals("callbackOrigin"))
			return "unknown".equals(text) || ORIGIN.matcher(text).matches() ? text : MASK;
		if (name.equals("code") || name.equals("businessCode"))
			return CODE.matcher(text).matches() ? text : MASK;
		return text.length() > 256 || UNSAFE_TEXT.matcher(text).find() ? MASK : text;
	}

	/**
	 * 构造可记录的来源，不接收完整 URL 或用户信息。
	 * @param scheme 协议
	 * @param host 主机
	 * @param port 端口，未指定时为负数
	 * @return 仅包含协议、受限主机和端口的来源
	 */
	public static String origin(String scheme, String host, int port) {
		String protocol = "https".equals(scheme) ? "https" : "http".equals(scheme) ? "http" : "unknown";
		String server = host != null && HOST.matcher(host).matches() ? host : "invalid-host";
		return protocol + "://" + server + (port >= 0 && port <= 65535 ? ":" + port : "");
	}

}
