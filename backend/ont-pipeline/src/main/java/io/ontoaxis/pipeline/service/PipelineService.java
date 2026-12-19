package io.ontoaxis.pipeline.service;

import java.util.List;
import java.util.function.Consumer;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.pipeline.dto.PipelineDeploymentDTO;
import io.ontoaxis.pipeline.dto.PipelinePlanDTO;
import io.ontoaxis.pipeline.dto.PipelineQueryDTO;
import io.ontoaxis.pipeline.dto.PipelineResultDTO;

/**
 * 面向数据集的固定版本编译和读取能力，不接受调用方自定义 SQL。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface PipelineService {

	/** 编译并向 Trino 校验当前已保存的规则图，在持有数据库行锁之前完成所有远程操作。 */
	PipelineDeploymentDTO prepare(AuthenticatedIdentity actor, String id, long version);

	/** 在数据集部署事务中提交已校验的管道快照和来源引用，拒绝并发覆盖。 */
	void deploy(AuthenticatedIdentity actor, PipelineDeploymentDTO deployment);

	/**
	 * 重新校验计划并按输出列执行受限等值筛选。
	 * @param actor 执行主体
	 * @param plan 数据集绑定的规则版本与定义
	 * @param field 可选筛选列
	 * @param value 对应筛选值
	 * @param limit 读取上限，1 至 500
	 * @return 有界结果
	 */
	default PipelineResultDTO execute(AuthenticatedIdentity actor, PipelinePlanDTO plan, String field, String value,
			int limit) {
		return execute(actor, plan, new PipelineQueryDTO(field, value, false, "", "", limit));
	}

	/** 在有界读取前执行列筛选、排除与排序，不更改固定的管道计划。 */
	PipelineResultDTO execute(AuthenticatedIdentity actor, PipelinePlanDTO plan, PipelineQueryDTO query);

	/**
	 * 在一次 Trino 查询中同步消费有界行批次。回调只允许暂存，本次正常返回后仍须核验截断及质量情况才能提交。
	 * @param actor 执行主体
	 * @param plan 固定的规则版本与定义
	 * @param field 可选的筛选字段
	 * @param value 对应筛选值
	 * @param batchSize 单批上限，1 至 500
	 * @param maxRows 本次总行数上限，不得超过服务端配置
	 * @param consumer 逐批接收输出行，不含内部质量标记
	 * @return 仅含截断标记与质量报告，行列表为空
	 */
	PipelineResultDTO executeBatches(AuthenticatedIdentity actor, PipelinePlanDTO plan, String field, String value,
			int batchSize, int maxRows, Consumer<List<List<String>>> consumer);

	/**
	 * 按整数游标读取变更窗口。回调只允许暂存，本次正常返回后仍须核验截断及质量情况才能提交。
	 * @param actor 执行主体
	 * @param plan 固定的规则版本与定义
	 * @param field 固定数据集中的整数游标列
	 * @param value 包含的下界，首次为空
	 * @param batchSize 单批上限，1 至 500
	 * @param maxRows 本次总行数上限，不得超过服务端配置
	 * @param consumer 逐批接收输出行，不含内部质量标记
	 * @return 仅含截断标记与质量报告，行列表为空
	 */
	PipelineResultDTO executeIncremental(AuthenticatedIdentity actor, PipelinePlanDTO plan, String field, String value,
			int batchSize, int maxRows, Consumer<List<List<String>>> consumer);

}
