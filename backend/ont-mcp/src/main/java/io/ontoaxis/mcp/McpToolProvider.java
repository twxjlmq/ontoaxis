package io.ontoaxis.mcp;

import java.util.List;

/**
 * 由业务适配模块提供工具清单。注册元数据只来自服务端，不从用户请求动态加载。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@FunctionalInterface
public interface McpToolProvider {

	/**
	 * @return 同时包含参数、授权和执行入口的工具
	 */
	List<McpTool> tools();

}
