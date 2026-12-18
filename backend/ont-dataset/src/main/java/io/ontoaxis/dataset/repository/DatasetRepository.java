package io.ontoaxis.dataset.repository;

import java.util.List;

import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetDefinitionDTO;
import io.ontoaxis.dataset.dto.DatasetRunDTO;
import io.ontoaxis.dataset.dto.DatasetSummaryDTO;
import io.ontoaxis.dataset.dto.DatasetVersionDTO;

/**
 * 数据集本地目录、版本及读取记录。版本和运行只能在校验目录归属后访问。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DatasetRepository {

	/** 按负责人筛选并分页。 */
	AccessPage<DatasetSummaryDTO> search(AuthenticatedIdentity actor, String term, int page, int size);

	/** 查找本人目录，不可见时与未找到返回相同错误。 */
	DatasetSummaryDTO get(AuthenticatedIdentity actor, String id);

	/** 映射与删除共同行锁，锁定并校验目录归属和可用状态。 */
	void lockActive(AuthenticatedIdentity actor, String id);

	/** 仅写入调用方已锁定的有效定义。 */
	void replaceMapping(AuthenticatedIdentity actor, String id, long revision, String typeId, String typeCode,
			long release);

	/** 只释放当前负责人可见的类型引用。 */
	void deleteMapping(AuthenticatedIdentity actor, String typeId);

	/** 按固定定义查看生效映射，版本 0 用于检查整个目录是否可删除。 */
	List<String> mappings(String id, long revision);

	/** 取得已经过负责人校验的不可变版本。 */
	DatasetDefinitionDTO definition(String id, long revision);

	/** 仅查询最新的一百条部署摘要。 */
	List<DatasetVersionDTO> versions(String id);

	/** 新建目录与第一版在同一事务提交。 */
	void insertManifest(AuthenticatedIdentity actor, String id, DatasetDefinitionDTO value);

	/** 保存编译结果及字段说明，不保存任何样例。 */
	void insertDefinition(AuthenticatedIdentity actor, String id, long revision, DatasetDefinitionDTO value);

	/**
	 * 解除已从规则图移除的输出绑定，保留最后的可用定义及下游引用。
	 * @param actor 数据集负责人
	 * @param id 数据集标识
	 * @param version 绑定变更前的并发版本
	 */
	void detachOutput(AuthenticatedIdentity actor, String id, long version);

	/** 查找当前负责人管道的输出。 */
	List<DatasetSummaryDTO> outputs(AuthenticatedIdentity actor, String flowId);

	/** 删除时按预期版本更新，拒绝有在途读取的输出。 */
	void delete(AuthenticatedIdentity actor, String id, long version);

	/** 按目录并发版本切换定义。 */
	void switchVersion(AuthenticatedIdentity actor, String id, long version, long revision, DatasetDefinitionDTO value);

	/** 登记一次查询，禁止复用运行标识和跨定义重试。 */
	void start(AuthenticatedIdentity actor, String id, long revision, String requestId, String purpose, String scope,
			String digest, String retryOf);

	/** 仅允许进行中的读取进入终态。 */
	void finish(String requestId, String status, int count, boolean truncated, String report);

	/** 最近五十次执行的受控摘要。 */
	List<DatasetRunDTO> runs(String id);

}
