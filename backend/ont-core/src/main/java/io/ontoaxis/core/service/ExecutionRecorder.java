package io.ontoaxis.core.service;

import io.ontoaxis.core.dto.ExecutionParentDTO;
import io.ontoaxis.core.dto.ExecutionStartDTO;

/**
 * 跨模块执行轨迹的记录端口。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ExecutionRecorder {

	/**
	 * @param start 执行元数据
	 * @return 持久化后的链路位置
	 */
	ExecutionParentDTO start(ExecutionStartDTO start);

	/**
	 * @param start 执行元数据
	 * @param position 已开始的执行段
	 * @param elapsedMs 实际耗时
	 * @param inputTokens 输入计量
	 * @param outputTokens 输出计量
	 * @param errorCode 受控错误编码，空表示成功
	 */
	void finish(ExecutionStartDTO start, ExecutionParentDTO position, long elapsedMs, String errorCode,
			Integer inputTokens, Integer outputTokens);

}
