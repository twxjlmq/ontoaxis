package io.ontoaxis.dataset.service;

import java.util.List;
import java.util.function.Consumer;

import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetColumnDTO;
import io.ontoaxis.dataset.dto.DatasetPreviewDTO;
import io.ontoaxis.dataset.dto.DatasetQueryDTO;
import io.ontoaxis.dataset.dto.DatasetReadDTO;

/**
 * 按指定不可变版本读取有界结果，调用方须显式处理质量问题和截断状态。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DatasetService {

	/** 校验归属与可用状态后返回固定版本的输出列，顺序与读取结果一致。 */
	List<DatasetColumnDTO> columns(AuthenticatedIdentity actor, String id, long revision);

	/** 在保存对象类型的事务中锁定数据集，原子替换生效版本的引用。 */
	void retain(AuthenticatedIdentity actor, String id, long revision, String typeId, String typeCode, long release);

	/** 对象类型删除或移除映射时释放当前引用，保留历史定义。 */
	void release(AuthenticatedIdentity actor, String typeId);

	/** 按字段等值筛选。每次调用创建独立运行，不推进任何对象进度。 */
	DatasetPreviewDTO read(AuthenticatedIdentity actor, String id, DatasetQueryDTO query);

	/**
	 * 同一次查询内有界分批读取，回调仅用于暂存，禁止在回调内提交对象变更。
	 * @param actor 入口已授权的执行人
	 * @param id 数据集标识
	 * @param query 指定版本、筛选条件、运行标识和总行数上限（不得超过服务端配置）
	 * @param batchSize 单批行数上限，1 至 500
	 * @param receiver 同步消费临时批次，不跨批持有查询资源
	 * @return 最终完整性与质量结论。异常、取消、来源变化或截断时应丢弃暂存
	 */
	DatasetReadDTO readBatches(AuthenticatedIdentity actor, String id, DatasetQueryDTO query, int batchSize,
			Consumer<List<List<String>>> receiver);

	/** 仅取消当前负责人在本机发起的指定读取，跨节点取消还须在批次和提交边界复核。 */
	boolean cancel(AuthenticatedIdentity actor, String id, String requestId);

}
