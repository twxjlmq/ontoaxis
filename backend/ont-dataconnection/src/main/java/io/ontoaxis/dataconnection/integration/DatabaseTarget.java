package io.ontoaxis.dataconnection.integration;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.DatabaseConnectionDTO;

/**
 * 按部署策略解析数据库目标，防止 JDBC 参数注入与任意网络访问。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class DatabaseTarget {

	private static final SafeLogger LOG = SafeLogger.getLogger(DatabaseTarget.class);

	/**
	 * 内部策略原因与对应的排查提示，不向客户端返回解析细节。
	 *
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	private enum Rejection {

		INVALID_HOST_FORMAT("主机栏只填主机名或 IPv4，端口请单独填写"),
		PORT_NOT_ALLOWED("端口未放行，请核对默认端口及 ontoaxis.trino.additional-ports"),
		PRIVATE_IPV4_DISABLED("未启用内网 IPv4 接入，请核对 ontoaxis.trino.trusted-hosts"),
		DNS_LOOKUP_FAILED("应用无法解析主机名，请在后端运行环境检查 DNS"),
		LOOPBACK_ADDRESS("目标解析到回环地址，已在连接前拦截。请填写 Trino 可达的数据库内网 IPv4 或可信服务名"),
		IPV6_ADDRESS("解析结果包含 IPv6，非可信主机的所有解析结果都必须是内网 IPv4"), NON_PRIVATE_IPV4("解析结果包含非内网 IPv4，请检查数据库内网地址及 DNS 记录");

		private final String hint;

		Rejection(String hint) {
			this.hint = hint;
		}

	}

	private DatabaseTarget() {
	}

	/**
	 * 部署方信任的服务名由 Trino 网络解析，其他主机只接受批准的内网地址，固定解析结果。
	 * @param catalog 服务端为本次连接分配的候选目录标识，校验通过前尚未部署
	 * @param properties 目标范围
	 * @param connection 用户输入
	 * @return 仅包含地址和端口的连接目标
	 */
	public static String endpoint(String catalog, TrinoProperties properties, DatabaseConnectionDTO connection) {
		DatabaseConnector type = DatabaseConnector.require(connection.connector());
		String host = connection.host().toLowerCase(Locale.ROOT);
		int port = connection.port();
		boolean trusted = properties.trustedHosts().contains(host);
		boolean extraPort = properties.additionalPorts().contains(port);
		LOG.debug("校验数据库目标 catalog={} host={} port={} defaultPort={} trusted={} allowPrivateIpv4={} extraPort={}",
				catalog, host, port, type.port, trusted, properties.allowPrivateIpv4(), extraPort);
		if (host.length() > 200
				|| !host.matches("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)*"))
			throw invalid(catalog, type, connection, Rejection.INVALID_HOST_FORMAT, null, null);
		if (port < 1 || port > 65535 || port != type.port && !extraPort)
			throw invalid(catalog, type, connection, Rejection.PORT_NOT_ALLOWED, null, null);
		if (trusted) {
			LOG.debug("数据库目标通过，交由 Trino 解析 catalog={} policy=TRUSTED_HOST host={} port={}", catalog, host, port);
			return host + ":" + port;
		}
		if (!properties.allowPrivateIpv4())
			throw invalid(catalog, type, connection, Rejection.PRIVATE_IPV4_DISABLED, null, null);
		try {
			long start = System.nanoTime();
			InetAddress[] addresses = InetAddress.getAllByName(host);
			if (LOG.isTraceEnabled()) {
				long elapsedUs = (System.nanoTime() - start) / 1000;
				String resolved = Arrays.stream(addresses)
					.limit(5)
					.map(InetAddress::getHostAddress)
					.collect(Collectors.joining(", "));
				LOG.trace("数据库目标解析完成 catalog={} host={} addresses={} resolvedIps={} elapsedUs={}", catalog, host,
						addresses.length, resolved, elapsedUs);
			}
			for (InetAddress ip : addresses) {
				if (ip.isLoopbackAddress())
					throw invalid(catalog, type, connection, Rejection.LOOPBACK_ADDRESS, ip, null);
				if (!(ip instanceof Inet4Address))
					throw invalid(catalog, type, connection, Rejection.IPV6_ADDRESS, ip, null);
				if (!ip.isSiteLocalAddress())
					throw invalid(catalog, type, connection, Rejection.NON_PRIVATE_IPV4, ip, null);
			}
			String selected = addresses[0].getHostAddress();
			LOG.debug("数据库目标通过 catalog={} policy=PRIVATE_IPV4 host={} selectedIp={} port={}", catalog, host, selected,
					port);
			return selected + ":" + port;
		}
		catch (UnknownHostException ex) {
			throw invalid(catalog, type, connection, Rejection.DNS_LOOKUP_FAILED, null, ex);
		}
	}

	/** 单条告警同时指出原始主机、实际被拒的地址及排查方式，地址字段由统一日志策略处理。 */
	private static BusinessException invalid(String catalog, DatabaseConnector type, DatabaseConnectionDTO connection,
			Rejection reason, InetAddress rejected, UnknownHostException cause) {
		var failure = new BusinessException(422, "INVALID_DATABASE_TARGET", "数据库地址或端口不在允许范围内", cause);
		LOG.warn(
				"数据库目标被拒绝 stage=target catalog={} connector={} host={} port={} defaultPort={} "
						+ "rejectedIp={} code=INVALID_DATABASE_TARGET reason={} hint={}",
				catalog, type.code(), connection.host(), connection.port(), type.port,
				rejected == null ? "-" : rejected.getHostAddress(), reason, reason.hint, failure);
		return failure;
	}

}
