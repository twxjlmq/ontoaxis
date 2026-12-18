package io.ontoaxis.dataconnection.integration;

import io.ontoaxis.core.exception.BusinessException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;
import java.util.TreeSet;
import static io.ontoaxis.dataconnection.integration.JdbcParameter.*;

/**
 * 关系源连接器白名单，创建页与 JDBC 地址使用相同的类型定义。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public enum DatabaseConnector {

	POSTGRESQL("PostgreSQL", 5432, "数据库名", PG_STATEMENT, PG_APP, PG_CONNECT, PG_SOCKET, KEEP_ALIVE),
	MYSQL("MySQL", 3306, "数据库名", MYSQL_ZONE, MYSQL_FORCE_ZONE, MYSQL_ENCODING, MYSQL_RESULTS, MYSQL_COLLATION,
			MYSQL_CONNECT, SOCKET_MS, KEEP_ALIVE),
	ORACLE("Oracle", 1521, "服务名", ORACLE_ZONE, ORACLE_NCHAR, ORACLE_READ),
	SQLSERVER("SQL Server", 1433, "数据库名", SQL_UNICODE, SQL_APP, SQL_LOGIN, SQL_BUFFER, SOCKET_MS),
	CLICKHOUSE("ClickHouse", 8123, "数据库名", CH_ZONE, CH_CONNECT, CH_SOCKET);

	public final List<JdbcParameter> parameters;

	public final String label;

	public final int port;

	public final String databaseLabel;

	/** 连接器的界面提示和端口默认值。 */
	DatabaseConnector(String label, int port, String databaseLabel, JdbcParameter... parameters) {
		this.parameters = List.of(parameters);
		this.label = label;
		this.port = port;
		this.databaseLabel = databaseLabel;
	}

	/**
	 * @return Trino 插件名
	 */
	public String code() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}

	/**
	 * @param code 外部提交的连接器标识
	 * @return 已知连接器，拒绝任意插件名
	 */
	public static DatabaseConnector require(String code) {
		for (var type : values())
			if (type.code().equals(code))
				return type;
		throw new BusinessException(400, "INVALID_CONNECTOR", "不支持该数据库类型");
	}

	/**
	 * @param endpoint 通过网络策略校验的主机和端口
	 * @param database 数据库名或服务名
	 * @return 仅包含连接目标的 JDBC 地址
	 */
	public String url(String endpoint, String database) {
		// MySQL 的库名仅用于元数据过滤，Trino 要求 JDBC 地址始终指向实例。
		if (!(this == MYSQL && database.isEmpty()) && !database.matches("[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,99}"))
			throw new BusinessException(400, "INVALID_DATABASE", "请检查数据库或服务名");
		return switch (this) {
			case MYSQL -> "jdbc:mysql://" + endpoint;
			case ORACLE -> "jdbc:oracle:thin:@//" + endpoint + "/" + database;
			case SQLSERVER -> "jdbc:sqlserver://" + endpoint + ";databaseName=" + database;
			case POSTGRESQL, CLICKHOUSE -> "jdbc:" + code() + "://" + endpoint + "/" + database;
		};
	}

	/**
	 * 先逐项校验再按驱动语法编码，固定输出顺序，不接受原始 options 或 URL 片段。
	 * @param endpoint 通过网络策略校验的主机和端口
	 * @param database 数据库名或服务名
	 * @param values 用户设置的参数
	 * @return 可用于创建 Catalog 的 JDBC 地址
	 */
	public String url(String endpoint, String database, Map<String, String> values) {
		String base = url(endpoint, database);
		if (values == null || values.isEmpty())
			return base;
		boolean sqlServer = this == SQLSERVER;
		var pairs = new StringJoiner(this == MYSQL ? ")(" : sqlServer ? ";" : "&");
		var custom = new TreeMap<>(values);
		var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
		for (String name : values.keySet()) {
			if (!JdbcParameter.validName(name) || !names.add(name))
				throw new BusinessException(400, "INVALID_CONNECTION_PARAMETER", "请检查连接参数名是否有效且不重复");
		}
		for (var parameter : parameters) {
			if (!custom.containsKey(parameter.key))
				continue;
			String value = custom.remove(parameter.key);
			if (!parameter.accepts(value))
				throw new BusinessException(400, "INVALID_CONNECTION_PARAMETER", "请检查连接参数 " + parameter.key);
			String name = parameter.key;
			if (parameter == PG_STATEMENT) {
				name = "options";
				value = "-c " + parameter.key + "=" + value;
			}
			pairs.add(pair(name, value));
		}
		for (var entry : custom.entrySet()) {
			String name = entry.getKey();
			String value = entry.getValue();
			if (parameters.stream().anyMatch(p -> p.key.equalsIgnoreCase(name)))
				throw new BusinessException(400, "INVALID_CONNECTION_PARAMETER", "请按常用参数的大小写填写");
			JdbcParameter.validateCustom(name, value);
			pairs.add(pair(name, value));
		}
		// Trino 注入的连接属性会覆盖普通查询参数。Connector/J 的单主机属性优先级更高。
		if (this == MYSQL) {
			int separator = endpoint.lastIndexOf(':');
			return "jdbc:mysql://address=(host=" + endpoint.substring(0, separator) + ")(port="
					+ endpoint.substring(separator + 1) + ")(" + pairs + ")";
		}
		return base + (sqlServer ? ";" : "?") + pairs;
	}

	/** SQL Server 只接受不含属性分隔符的字面值，其余驱动按 URL 编码。 */
	private String pair(String name, String value) {
		return name + "="
				+ (this == SQLSERVER ? value : URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20"));
	}

}
