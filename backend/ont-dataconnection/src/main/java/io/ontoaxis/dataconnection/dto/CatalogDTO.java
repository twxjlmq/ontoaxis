package io.ontoaxis.dataconnection.dto;

import java.util.Map;

/**
 * 内部目录绑定，旧版静态目录没有加密认证信息。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record CatalogDTO(String catalog, String connector, String address, String encryptedCredentials,
		Map<String, String> parameters) {
	public CatalogDTO {
		parameters = parameters == null ? Map.of() : Map.copyOf(parameters);
	}

	/**
	 * @return MySQL 动态目录地址中保存的库名，空字符串表示不过滤可见库
	 */
	public String databaseFilter() {
		if (!"mysql".equals(connector))
			return "";
		int separator = address.indexOf('/');
		return separator < 0 ? "" : address.substring(separator + 1);
	}

	@Override
	public String toString() {
		return "CatalogDTO[" + catalog + "]";
	}
}
