package io.ontoaxis.pipeline.dto;

import java.util.List;

/**
 * 服务端完成编译和来源校验的单次部署，保存时复核管道版本。
 *
 * @param version 部署前的管道并发版本
 * @param outputs 按图节点顺序排列的待提交输出
 * @author 乌草坡
 * @since 0.1.0
 */
public record PipelineDeploymentDTO(long version, List<Output> outputs) {

	public PipelineDeploymentDTO {
		outputs = List.copyOf(outputs);
	}

	/**
	 * 每个数据集分别拥有列和来源依赖。
	 *
	 * @param name 部署时确定的输出名称
	 * @param plan 绑定到输出节点的计划
	 * @author 乌草坡
	 * @since 0.1.0
	 */
	public record Output(String name, PipelinePlanDTO plan) {
	}
}
