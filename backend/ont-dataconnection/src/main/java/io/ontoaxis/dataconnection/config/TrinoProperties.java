package io.ontoaxis.dataconnection.config;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import io.ontoaxis.core.exception.BusinessException;

/** 协调器、连接目标策略以及旧版目录兼容设置。 */
@ConfigurationProperties("ontoaxis.trino")
public record TrinoProperties(URI coordinator, Map<String, Catalog> catalogs,
		@DefaultValue("postgresql") Set<String> trustedHosts, @DefaultValue("true") boolean allowPrivateIpv4,
		Set<Integer> additionalPorts) {

	public TrinoProperties {
		catalogs = catalogs == null ? Map.of() : Map.copyOf(catalogs);
		trustedHosts = trustedHosts == null ? Set.of() : Set.copyOf(trustedHosts);
		additionalPorts = additionalPorts == null ? Set.of() : Set.copyOf(additionalPorts);
		if (coordinator == null)
			coordinator = URI.create("http://127.0.0.1:18081");
		if (coordinator.getHost() == null || coordinator.getUserInfo() != null || coordinator.getQuery() != null
				|| coordinator.getFragment() != null || !coordinator.getPath().matches("/?")
				|| !("https".equals(coordinator.getScheme())
						|| "http".equals(coordinator.getScheme()) && "127.0.0.1".equals(coordinator.getHost())))
			throw new IllegalArgumentException("请配置固定的 HTTPS Trino 地址，本机调试可用 127.0.0.1");
		if (catalogs.size() > 200 || catalogs.keySet()
			.stream()
			.anyMatch(key -> !key.matches("[a-z][a-z0-9_]{0,127}") || "system".equals(key)))
			throw new IllegalArgumentException("Trino 目录配置不合法");
	}

	/** 元数据展示字段，不接收连接串或密码。 */
	public record Catalog(String connector, String address, String credentialRef) {
		public Catalog {
			if (connector == null || !connector.matches("[a-z][a-z0-9_-]{0,39}") || address == null
					|| !address.matches("[a-zA-Z0-9._:-]{1,200}(/[a-zA-Z0-9._-]{1,100})?") || credentialRef == null
					|| !credentialRef.matches("(catalog|env|secret):[A-Za-z0-9._/-]{1,128}"))
				throw new IllegalArgumentException("请检查数据源类型、地址及认证引用");
		}
	}

	/** 每次执行重新核对可用目录。 */
	public Catalog require(String name) {
		var catalog = this.catalogs.get(name);
		if (catalog == null)
			throw new BusinessException(409, "CATALOG_REMOVED", "该连接未配置或已被移除");
		return catalog;
	}
}
