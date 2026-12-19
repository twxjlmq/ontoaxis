package io.ontoaxis.mcp.config;

import java.util.List;
import java.util.Map;
import io.ontoaxis.mcp.McpToolCatalog;

import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import io.ontoaxis.mcp.McpTool;
import io.ontoaxis.mcp.integration.McpCallerAccess;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 无状态 MCP 工具白名单。工具目录和调用分别授权，固定在当前 Servlet 请求内执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spring.ai.mcp.server.enabled", havingValue = "true")
public class McpConfiguration {

	private static final SafeLogger LOG = SafeLogger.getLogger(McpConfiguration.class);

	/**
	 * @param access 外部凭据范围
	 * @return 同步执行及按请求筛选目录的规则
	 */
	@Bean
	McpServerCustomizer<McpServer.StatelessSyncSpecification> mcpVisibility(McpCallerAccess access) {
		return builder -> builder.immediateExecution(true)
			.addToolFilter((context, tool) -> access.visible(tool.name()));
	}

	/**
	 * @param access 每次请求的授权与登记
	 * @param catalog 各工具提供者的注册清单
	 * @return 供协议服务器发布的同步工具
	 */
	@Bean
	List<SyncToolSpecification> registeredMcpTools(McpCallerAccess access, McpToolCatalog catalog) {
		return catalog.tools().stream().map(tool -> specification(access, tool)).toList();
	}

	/** 所有工具都经过同一个鉴权和日志入口。 */
	private static SyncToolSpecification specification(McpCallerAccess access, McpTool tool) {
		var name = tool.name();
		Map<String, Object> inputSchema = Map.of("type", "object", "properties", tool.fields(), "additionalProperties",
				false, "required", tool.required());
		var schema = McpSchema.Tool.builder()
			.name(name)
			.description(tool.description())
			.inputSchema(inputSchema)
			.build();
		return new SyncToolSpecification(schema, (context, request) -> {
			try {
				Map<String, Object> args = request.arguments() == null ? Map.of() : request.arguments();
				byte[] bytes = access.invoke(name, args);
				LOG.info("完成 MCP 工具调用 tool={} bytes={}", name, bytes.length);
				return McpSchema.CallToolResult.builder()
					.addTextContent(new String(bytes, java.nio.charset.StandardCharsets.UTF_8))
					.isError(false)
					.build();
			}
			catch (BusinessException ex) {
				LOG.warn("MCP 工具调用未完成 tool={} code={} status={}", name, ex.code(), ex.status());
				String message = switch (ex.status()) {
					case 400, 422 -> "请检查参数、版本或缩小查询范围";
					case 409 -> "数据已变化，请重新读取版本";
					default -> "工具或资源暂不可用，请核对凭据范围";
				};
				return toolErrorResponse(message);
			}
			catch (RuntimeException ex) {
				LOG.error("MCP 工具执行异常 tool={} type={}", name, ex.getClass().getSimpleName(), ex);
				return toolErrorResponse("工具暂不可用");
			}
		});
	}

	private static McpSchema.CallToolResult toolErrorResponse(String message) {
		return McpSchema.CallToolResult.builder().isError(true).addTextContent(message).build();
	}

}
