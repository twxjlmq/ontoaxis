package io.ontoaxis.dataconnection.integration;

import java.nio.charset.Charset;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import io.ontoaxis.core.exception.BusinessException;
import java.util.function.Predicate;

/**
 * 数据库驱动常用参数的表单提示与专用校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum JdbcParameter {

	PG_STATEMENT("statement_timeout", "语句超时（毫秒）", "30000", JdbcParameter::milliseconds),
	PG_CONNECT("connectTimeout", "连接超时（秒）", "10", JdbcParameter::seconds),
	PG_SOCKET("socketTimeout", "读取超时（秒）", "30", JdbcParameter::seconds),
	PG_APP("ApplicationName", "应用名称", "OntoAxis", JdbcParameter::appName), KEEP_ALIVE("tcpKeepAlive", "TCP 保活"),
	MYSQL_ZONE("connectionTimeZone", "连接时区", "Asia/Shanghai", v -> zone(v) || v.equals("SERVER") || v.equals("LOCAL")),
	MYSQL_FORCE_ZONE("forceConnectionTimeZoneToSession", "同步会话时区"),
	MYSQL_ENCODING("characterEncoding", "字符编码", "UTF-8", JdbcParameter::encoding),
	MYSQL_RESULTS("characterSetResults", "结果集编码", "UTF-8", JdbcParameter::encoding),
	MYSQL_COLLATION("connectionCollation", "连接排序规则", "utf8mb4_unicode_ci", v -> v.matches("[a-zA-Z0-9_]{1,64}")),
	MYSQL_CONNECT("connectTimeout", "连接超时（毫秒）", "10000", JdbcParameter::milliseconds),
	SOCKET_MS("socketTimeout", "读取超时（毫秒）", "30000", JdbcParameter::milliseconds),
	ORACLE_ZONE("oracle.jdbc.timezoneAsRegion", "按区域处理时区"), ORACLE_NCHAR("oracle.jdbc.defaultNChar", "默认使用 NCHAR"),
	ORACLE_READ("oracle.jdbc.ReadTimeout", "读取超时（毫秒）", "30000", JdbcParameter::milliseconds),
	SQL_UNICODE("sendStringParametersAsUnicode", "以 Unicode 发送字符串"),
	SQL_APP("applicationName", "应用名称", "OntoAxis", JdbcParameter::appName),
	SQL_LOGIN("loginTimeout", "登录超时（秒）", "10", JdbcParameter::seconds),
	SQL_BUFFER("responseBuffering", "响应缓冲方式", List.of("adaptive", "full")),
	CH_ZONE("use_time_zone", "日期时间解析时区", "Asia/Shanghai", JdbcParameter::zone),
	CH_CONNECT("connection_timeout", "连接超时（毫秒）", "10000", JdbcParameter::milliseconds),
	CH_SOCKET("socket_timeout", "读取超时（毫秒）", "30000", JdbcParameter::milliseconds);

	private static final Pattern NAME = Pattern.compile("[a-zA-Z][a-zA-Z0-9_.-]{0,63}");

	private static final Pattern VALUE = Pattern.compile("[\\p{L}\\p{N} _.,:+/@-]{1,100}");

	// 自定义参数会在详情中显示。先归一化常见别名和分隔符，再排除认证、网络和驱动扩展等敏感配置。
	private static final Pattern RESERVED = Pattern
		.compile("^(?:u|p|uid|db|dbname|sid|dsn|server|instance|service|port|pgport|pgdbname|protocol|socket|options"
				+ "|properties|constructor|prototype|class|role|domain|path|url|uri|key|sas|tnsadmin|init|passwd)$"
				+ "|user(?:name)?$|password|passwd|pwd|secret|credential|token|auth|apikey|privatekey|accesskey"
				+ "|signature|wallet|keytab|keystore|truststore|sslkey|cert|sslroot|sslsocket|ssltrust|trustmanager"
				+ "|principal|kerberos|jaas|webidentity|host|address|servername|serverport|servicename|database"
				+ "|instancename|endpoint|failover|proxy|redirect|replica|loadbalanc|socketpath|unixsocket|namedpipe"
				+ "|connectionurl|jdbcurl|datasource|dnsresolver|socks|httpurl|httpquery|pgservice|queryparams"
				+ "|factory|plugin|interceptor|provider|callback|classloader|handler|transform|config|logger|logpath"
				+ "|file|classpath|deserialize|serializable|jndi|ldap|initstatement|initsql|sessionvariables|customhttp"
				+ "|headers|querysettings|allowmultiqueries|sessioninit|customsettings|connectionproperties|oscommand");

	public final String key;

	public final String title;

	public final String example;

	public final List<String> choices;

	private final Predicate<String> validator;

	JdbcParameter(String key, String title) {
		this(key, title, List.of("true", "false"));
	}

	JdbcParameter(String key, String title, List<String> choices) {
		this(key, title, choices.getFirst(), choices, choices::contains);
	}

	JdbcParameter(String key, String title, String example, Predicate<String> validator) {
		this(key, title, example, List.of(), validator);
	}

	JdbcParameter(String key, String title, String example, List<String> choices, Predicate<String> validator) {
		this.key = key;
		this.title = title;
		this.example = example;
		this.choices = choices;
		this.validator = validator;
	}

	/**
	 * @return 参数值是否可安全写入对应驱动的 URL
	 */
	boolean accepts(String value) {
		return value != null && !value.isBlank() && value.length() <= 100 && validator.test(value);
	}

	/** 校验可直接写入属性名位置的标识符。 */
	static boolean validName(String name) {
		return name != null && NAME.matcher(name).matches();
	}

	/** 自定义参数保留驱动规定的原名，禁止属性分隔符及嵌套连接串。 */
	static void validateCustom(String name, String value) {
		String normalized = name.toLowerCase(Locale.ROOT).replaceAll("[_.-]", "");
		if (RESERVED.matcher(normalized).find())
			throw new BusinessException(400, "UNSUPPORTED_CONNECTION_PARAMETER", "不支持该连接参数");
		if (value == null || value.isBlank() || !VALUE.matcher(value).matches())
			throw new BusinessException(400, "INVALID_CONNECTION_PARAMETER", "请检查自定义连接参数值");
	}

	private static boolean zone(String value) {
		return ZoneId.getAvailableZoneIds().contains(value);
	}

	private static boolean encoding(String value) {
		return value.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,39}") && Charset.isSupported(value);
	}

	private static boolean appName(String value) {
		return value.matches("[a-zA-Z0-9_. -]{1,64}");
	}

	private static boolean seconds(String value) {
		return value.matches("[1-9][0-9]{0,2}") && Integer.parseInt(value) <= 300;
	}

	private static boolean milliseconds(String value) {
		return value.matches("[1-9][0-9]{0,5}") && Integer.parseInt(value) <= 300000;
	}

}
