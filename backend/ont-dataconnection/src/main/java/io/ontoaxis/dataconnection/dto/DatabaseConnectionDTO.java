package io.ontoaxis.dataconnection.dto;

import java.util.Map;

/**
 * 创建或测试时短暂使用的连接参数，禁止记录明文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public record DatabaseConnectionDTO(String connector, String host, int port, String database, String username,
		String password, Map<String, String> parameters) {
	@Override
	public String toString() {
		return "DatabaseConnectionDTO[redacted]";
	}
}
