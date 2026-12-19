package io.ontoaxis.dataconnection.repository.impl;

import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import io.ontoaxis.core.Auditable;
import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.entity.AbstractRecordEntity;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.entity.OntApiEndpoint;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import io.ontoaxis.dataconnection.entity.OntOnlineDocument;
import io.ontoaxis.dataconnection.entity.OntRawTable;
import io.ontoaxis.dataconnection.entity.OntSourceFile;
import io.ontoaxis.dataconnection.entity.OntSourceFolder;
import io.ontoaxis.dataconnection.entity.OntSourceSyncPlan;
import io.ontoaxis.dataconnection.repository.ApiEndpointRepository;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.OnlineDocumentRepository;
import io.ontoaxis.dataconnection.repository.RawTableRepository;
import io.ontoaxis.dataconnection.repository.SourceFileRepository;
import io.ontoaxis.dataconnection.repository.SourceFolderRepository;
import io.ontoaxis.dataconnection.repository.SourceSyncPlanRepository;

import org.springframework.stereotype.Repository;

/**
 * 对经当前用例按归属和版本核验的接入记录执行写入。复用原 Spring Data 仓储的变更事件， 并且只在写入成功后提交资源标识与实际操作，配置和采集内容不进入管理日志。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JpaSourceWriteRepository {

	private final ResourceAuditService audit;

	/**
	 * @param audit 事务提交后由统一审计消费者持久化
	 */
	public JpaSourceWriteRepository(ResourceAuditService audit) {
		this.audit = audit;
	}

	private <T extends AbstractRecordEntity & Auditable> T saveAuditedRecord(AuthenticatedIdentity actor, T row,
			String type, String action, UnaryOperator<T> write) {
		T saved = write.apply(row);
		if (actor != null)
			audit.record(actor, type, saved.getId(), action);
		return saved;
	}

	private <T extends AbstractRecordEntity & Auditable> void delete(AuthenticatedIdentity actor, T row, String type,
			Consumer<T> remove) {
		remove.accept(row);
		audit.record(actor, type, row.getId(), "DELETE");
	}

	/** 新建或更新数据源，返回含持久化版本与记录时间的实体。 */
	public OntDataSource save(DataSourceRepository repository, AuthenticatedIdentity actor, OntDataSource row,
			boolean creating) {
		return saveAuditedRecord(actor, row, "DATA_SOURCE", creating ? "CREATE" : "UPDATE", repository::saveAndFlush);
	}

	/** 新建或更新原始表，返回含持久化版本与记录时间的实体。 */
	public OntRawTable save(RawTableRepository repository, AuthenticatedIdentity actor, OntRawTable row,
			boolean creating) {
		return saveAuditedRecord(actor, row, "RAW_TABLE", creating ? "CREATE" : "UPDATE", repository::saveAndFlush);
	}

	/** 删除已校验归属及版本的原始表。 */
	public void delete(RawTableRepository repository, AuthenticatedIdentity actor, OntRawTable row) {
		delete(actor, row, "RAW_TABLE", repository::delete);
	}

	/** 新建或更新接口配置，返回含持久化版本与记录时间的实体。 */
	public OntApiEndpoint save(ApiEndpointRepository repository, AuthenticatedIdentity actor, OntApiEndpoint row,
			boolean creating) {
		return saveAuditedRecord(actor, row, "API_ENDPOINT", creating ? "CREATE" : "UPDATE", repository::saveAndFlush);
	}

	/** 删除已校验归属及版本的接口配置。 */
	public void delete(ApiEndpointRepository repository, AuthenticatedIdentity actor, OntApiEndpoint row) {
		delete(actor, row, "API_ENDPOINT", repository::delete);
	}

	/** 定时任务使用空操作者，手动同步与版本恢复保留实际调用者。 */
	public void saveSnapshot(ApiEndpointRepository repository, AuthenticatedIdentity actor, OntApiEndpoint row,
			boolean restoring) {
		RecordAuditUtils.updated(row, actor);
		saveAuditedRecord(actor, row, "API_ENDPOINT", restoring ? "RESTORE" : "SYNC", repository::saveAndFlush);
	}

	/** 新建或更新同步计划，返回含持久化版本与记录时间的实体。 */
	public OntSourceSyncPlan save(SourceSyncPlanRepository repository, AuthenticatedIdentity actor,
			OntSourceSyncPlan row, boolean creating) {
		return saveAuditedRecord(actor, row, "SOURCE_SYNC_PLAN", creating ? "CREATE" : "UPDATE",
				repository::saveAndFlush);
	}

	/** 新建或更新文件目录，返回含持久化版本与记录时间的实体。 */
	public OntSourceFolder save(SourceFolderRepository repository, AuthenticatedIdentity actor, OntSourceFolder row,
			boolean creating) {
		return saveAuditedRecord(actor, row, "SOURCE_FOLDER", creating ? "CREATE" : "UPDATE", repository::saveAndFlush);
	}

	/** 删除已校验归属及版本的文件目录。 */
	public void delete(SourceFolderRepository repository, AuthenticatedIdentity actor, OntSourceFolder row) {
		delete(actor, row, "SOURCE_FOLDER", repository::delete);
	}

	/** 定时任务使用空操作者，手动同步与版本恢复保留实际调用者。 */
	public void saveSnapshot(OnlineDocumentRepository repository, AuthenticatedIdentity actor, OntOnlineDocument row,
			boolean restoring) {
		RecordAuditUtils.updated(row, actor);
		saveAuditedRecord(actor, row, "ONLINE_DOCUMENT", restoring ? "RESTORE" : "SYNC", repository::saveAndFlush);
	}

	/** 完成原件上传后才登记创建操作。 */
	public OntSourceFile complete(SourceFileRepository repository, AuthenticatedIdentity actor, OntSourceFile file) {
		return saveAuditedRecord(actor, file, "SOURCE_FILE", "CREATE", repository::saveAndFlush);
	}

	/** 文件整理和删除均为状态变更，批处理沿用提交时统一刷新。 */
	public void saveFile(SourceFileRepository repository, AuthenticatedIdentity actor, OntSourceFile file,
			boolean removed) {
		RecordAuditUtils.updated(file, actor);
		saveAuditedRecord(actor, file, "SOURCE_FILE", removed ? "DELETE" : "UPDATE", repository::save);
	}

}
