package io.ontoaxis.mcp;

import java.util.Set;
import java.util.function.Supplier;

/**
 * 把已认证的应用范围绑定到同步调用，作用域包含结果序列化，异常时一并释放。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@FunctionalInterface
public interface McpMachineScope {

	/**
	 * @return 在授权范围内执行并编码的结果
	 */
	byte[] call(String clientId, Set<String> resources, Supplier<byte[]> work);

}
