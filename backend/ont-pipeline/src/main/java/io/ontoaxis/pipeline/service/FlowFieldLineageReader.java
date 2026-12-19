package io.ontoaxis.pipeline.service;

import java.util.List;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.pipeline.dto.FlowFieldLineageDTO;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;

/**
 * 根据数据集固定的发布图解析字段的值来源。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface FlowFieldLineageReader {

	/**
	 * 追溯已部署输出的列值来源，数据源版本或结构与部署时不符的分支记为不完整。
	 * @param actor 当前负责人
	 * @param plan 来自已部署版本的输出定义
	 * @return 按输出字段顺序返回依赖，无法确认时明确标注
	 * @throws BusinessException 发布版本不存在、当前主体无法访问管道或元数据服务异常
	 */
	List<FlowFieldLineageDTO> trace(AuthenticatedIdentity actor, PipelinePlanDTO plan);

}
