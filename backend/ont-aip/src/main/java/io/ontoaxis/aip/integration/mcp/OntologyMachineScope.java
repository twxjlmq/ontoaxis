package io.ontoaxis.aip.integration.mcp;

import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import io.ontoaxis.mcp.McpMachineScope;
import io.ontoaxis.object.security.ObjectApplicationScope;
import org.springframework.stereotype.Component;

/**
 * 将应用的资源清单收窄为本体服务认可的对象类型范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class OntologyMachineScope implements McpMachineScope {

	@Override
	public byte[] call(String clientId, Set<String> resources, Supplier<byte[]> work) {
		var ids = resources.stream()
			.filter(value -> value.startsWith("OBJECT:"))
			.map(value -> UUID.fromString(value.substring(7)))
			.collect(Collectors.toUnmodifiableSet());
		return ObjectApplicationScope.call(clientId, ids, work);
	}

}
