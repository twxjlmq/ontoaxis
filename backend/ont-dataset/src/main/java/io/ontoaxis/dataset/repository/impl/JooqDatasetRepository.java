package io.ontoaxis.dataset.repository.impl;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetDefinitionDTO;
import io.ontoaxis.dataset.dto.DatasetRunDTO;
import io.ontoaxis.dataset.dto.DatasetSummaryDTO;
import io.ontoaxis.dataset.dto.DatasetVersionDTO;
import io.ontoaxis.dataset.repository.DatasetRepository;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 通过应用事务上下文访问本模块的定义和执行元数据。目录分页不会加载规则和 SQL。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqDatasetRepository extends AbstractJooqRepository implements DatasetRepository {

	private static final String COLUMNS = "select id,name,category,grain,description,owner_name,current_version,"
			+ "latest_version,version,output_id,creator_id,creator,create_time,updater_id,updater,update_time";

	private final JsonMapper mapper = new JsonMapper();

	private final ResourceAuditService audit;

	/** 无数据库时仍可生成管理契约。 */
	public JooqDatasetRepository(Optional<DSLContext> db, ResourceAuditService audit) {
		super(db, () -> new BusinessException(503, "DATASET_UNAVAILABLE", "数据集存储不可用"));
		this.audit = audit;
	}

	private static BusinessException missing() {
		return new BusinessException(404, "DATASET_MISSING", "数据集或版本不存在");
	}

	private static Instant instant(Record row, int index) {
		return row.get(index, OffsetDateTime.class).toInstant();
	}

	private DatasetSummaryDTO summary(Record r) {
		return new DatasetSummaryDTO(r.get("id", String.class), r.get("name", String.class),
				r.get("category", String.class), r.get("grain", String.class), r.get("description", String.class),
				r.get("owner_name", String.class), r.get("current_version", Long.class),
				r.get("latest_version", Long.class), r.get("version", Long.class), r.get("output_id", String.class),
				recordAudit(r));
	}

	@Override
	public AccessPage<DatasetSummaryDTO> search(AuthenticatedIdentity actor, String term, int page, int size) {
		var db = requireDslContext();
		String where = " from ont_dataset_manifest where issuer=? and subject=? and not deleted and position(lower(?) in lower(name||' '||category||' '||grain||' '||description))>0";
		long total = db.fetchSingle("select count(*)" + where, actor.issuer(), actor.subject(), term)
			.get(0, Long.class);
		var results = db.fetch(COLUMNS + where + " order by update_time desc,id limit ? offset ?", actor.issuer(),
				actor.subject(), term, size, (page - 1) * size);
		return new AccessPage<>(results.map(this::summary), total);
	}

	@Override
	public DatasetSummaryDTO get(AuthenticatedIdentity actor, String id) {
		var row = requireDslContext().fetchOne(
				COLUMNS + " from ont_dataset_manifest where issuer=? and subject=? and id=? and not deleted",
				actor.issuer(), actor.subject(), parseUuid(id));
		if (row == null)
			throw missing();
		return summary(row);
	}

	@Override
	public void lockActive(AuthenticatedIdentity actor, String id) {
		if (requireDslContext().fetchOne(
				"select id from ont_dataset_manifest where issuer=? and subject=? and id=? and not deleted for update",
				actor.issuer(), actor.subject(), parseUuid(id)) == null)
			throw missing();
	}

	@Override
	public List<DatasetSummaryDTO> outputs(AuthenticatedIdentity actor, String flowId) {
		return requireDslContext()
			.fetch(COLUMNS
					+ " from ont_dataset_manifest where issuer=? and subject=? and producer_id=? and not deleted",
					actor.issuer(), actor.subject(), parseUuid(flowId))
			.map(this::summary);
	}

	@Override
	public void detachOutput(AuthenticatedIdentity actor, String id, long version) {
		int changed = requireDslContext().execute(
				"""
						update ont_dataset_manifest set producer_id=null,version=version+1,update_time=now(),updater_id=?,updater=?
						where issuer=? and subject=? and id=? and version=? and not deleted
						""",
				actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id), version);
		if (changed != 1)
			throw new BusinessException(409, "STALE_DATASET", "数据集已变化，请刷新后重试");
		this.audit.record(actor, "DATASET", id, "DETACH");
	}

	@Override
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		int changed = requireDslContext().execute(
				"""
						update ont_dataset_manifest m set deleted=true, version=version+1, update_time=now(),updater_id=?,updater=?
						where issuer=? and subject=? and id=? and version=? and not deleted
						and not exists(select 1 from ont_dataset_run r where r.manifest_id=m.id and r.status='RUNNING')
						""",
				actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id), version);
		if (changed != 1)
			throw new BusinessException(409, "DATASET_BUSY", "数据集已更改或仍有正在执行的读取");
		this.audit.record(actor, "DATASET", id, "DELETE");
	}

	@Override
	public void replaceMapping(AuthenticatedIdentity actor, String id, long revision, String typeId, String typeCode,
			long release) {
		int changed = requireDslContext().execute(
				"""
						insert into ont_dataset_mapping(manifest_id,revision,type_id,type_code,type_release,
						  creator_id,creator,updater_id,updater,update_time)
						select manifest_id,revision,?,?,?,?,?,?,?,now() from ont_dataset_definition where manifest_id=? and revision=?
						on conflict(type_id) do update set manifest_id=excluded.manifest_id,revision=excluded.revision,
						 type_release=excluded.type_release,type_code=excluded.type_code,
						   updater_id=excluded.updater_id,updater=excluded.updater,update_time=now()
						""",
				parseUuid(typeId), typeCode, release, actor.subject(), actor.recordName(), actor.subject(),
				actor.recordName(), parseUuid(id), revision);
		if (changed != 1)
			throw missing();
	}

	@Override
	public void deleteMapping(AuthenticatedIdentity actor, String typeId) {
		requireDslContext().execute("""
				delete from ont_dataset_mapping m using ont_dataset_manifest d
				where d.id=m.manifest_id and d.issuer=? and d.subject=? and m.type_id=?
				""", actor.issuer(), actor.subject(), parseUuid(typeId));
	}

	@Override
	public List<String> mappings(String id, long revision) {
		return requireDslContext().fetch("""
				select type_code,type_release,revision from ont_dataset_mapping
				where manifest_id=? and (?=0 or revision=?) order by type_code limit 100
				""", parseUuid(id), revision, revision)
			.map(row -> row.get(0, String.class) + " V" + row.get(1, Long.class) + " · 数据集 V" + row.get(2, Long.class));
	}

	@Override
	public DatasetDefinitionDTO definition(String id, long revision) {
		var row = requireDslContext().fetchOne(
				"select definition::text from ont_dataset_definition where manifest_id=? and revision=?", parseUuid(id),
				revision);
		if (row == null)
			throw missing();
		return this.mapper.readValue(row.get(0, String.class), DatasetDefinitionDTO.class);
	}

	@Override
	public List<DatasetVersionDTO> versions(String id) {
		return requireDslContext().fetch("""
				select revision,published_at,definition->'plan'->>'name',definition->'plan'->>'release',
				  creator_id,creator,create_time
				from ont_dataset_definition where manifest_id=? order by revision desc limit 100
				""", parseUuid(id))
			.map(row -> new DatasetVersionDTO(row.get(0, Long.class), instant(row, 1), row.get(2, String.class),
					row.get(3, Long.class), creationAudit(row)));
	}

	@Override
	public void insertManifest(AuthenticatedIdentity actor, String id, DatasetDefinitionDTO value) {
		requireDslContext().execute(
				"""
						insert into ont_dataset_manifest(id,issuer,subject,owner_name,name,category,grain,description,current_version,
						  latest_version,producer_id,output_id,creator_id,creator,updater_id,updater)
						values (?,?,?,?,?,?,?,?,1,1,?,?,?,?,?,?)
						""",
				parseUuid(id), actor.issuer(), actor.subject(), actor.recordName() == null ? "负责人" : actor.recordName(),
				value.name(), value.category(), value.grain(), value.description(), parseUuid(value.plan().flowId()),
				value.plan().outputId(), actor.subject(), actor.recordName(), actor.subject(), actor.recordName());
		this.audit.record(actor, "DATASET", id, "CREATE");
	}

	@Override
	public void insertDefinition(AuthenticatedIdentity actor, String id, long revision, DatasetDefinitionDTO value) {
		requireDslContext().execute(
				"insert into ont_dataset_definition(manifest_id,revision,definition,creator_id,creator) values (?,?,?::jsonb,?,?)",
				parseUuid(id), revision, this.mapper.writeValueAsString(value), actor.subject(), actor.recordName());
		this.audit.record(actor, "DATASET", id, "PUBLISH");
	}

	@Override
	public void switchVersion(AuthenticatedIdentity actor, String id, long version, long revision,
			DatasetDefinitionDTO value) {
		int changed = requireDslContext().execute("""
				update ont_dataset_manifest set name=?,category=?,grain=?,description=?,current_version=?,
				 latest_version=greatest(latest_version,?),version=version+1,update_time=now(),
				   updater_id=?,updater=?
				 where issuer=? and subject=? and id=? and version=? and not deleted
				""", value.name(), value.category(), value.grain(), value.description(), revision, revision,
				actor.subject(), actor.recordName(), actor.issuer(), actor.subject(), parseUuid(id), version);
		if (changed != 1)
			throw new BusinessException(409, "STALE_DATASET", "数据集已变化，请刷新后重试");
	}

	@Override
	public void start(AuthenticatedIdentity actor, String id, long revision, String requestId, String purpose,
			String scope, String digest, String retryOf) {
		var db = requireDslContext();
		UUID previous = retryOf == null || retryOf.isBlank() ? null : parseUuid(retryOf);
		if (previous != null && db.fetchOne(
				"select id from ont_dataset_run where id=? and manifest_id=? and revision=? and purpose=? and scope=? and parameter_digest=? and status in ('FAILED','CANCELLED')",
				previous, parseUuid(id), revision, purpose, scope, digest) == null)
			throw new BusinessException(409, "INVALID_RETRY", "仅可重试同一读取范围的失败或取消记录");
		int inserted = db.execute("""
				insert into ont_dataset_run(id,manifest_id,revision,purpose,status,scope,parameter_digest,retry_of,
				  creator_id,creator)
				select ?,m.id,?,?,'RUNNING',?,?,?,?,? from
				                    (select id from ont_dataset_manifest where id=? and not deleted for share) m
				            on conflict(id) do nothing
				""", parseUuid(requestId), revision, purpose, scope, digest, previous, actor.subject(),
				actor.recordName(), parseUuid(id));
		if (inserted == 0)
			throw new BusinessException(409, "DUPLICATE_RUN", "本次运行已受理，请刷新记录");
	}

	@Override
	public void finish(String requestId, String status, int count, boolean truncated, String report) {
		requireDslContext().execute(
				"""
						update ont_dataset_run set ended_at=now(),status=?,row_count=?,truncated=?,report=? where id=? and status='RUNNING'
						""",
				status, count, truncated, report, parseUuid(requestId));
	}

	@Override
	public List<DatasetRunDTO> runs(String id) {
		return requireDslContext()
			.fetch("""
					select id,revision,purpose,scope,status,started_at,row_count,truncated,report,coalesce(retry_of::text,''),
					  creator_id,creator,create_time
					from ont_dataset_run where manifest_id=? order by started_at desc,id limit 50
					""",
					parseUuid(id))
			.map(r -> new DatasetRunDTO(r.get(0, String.class), r.get(1, Long.class), r.get(2, String.class),
					r.get(3, String.class), r.get(4, String.class), instant(r, 5), r.get(6, Integer.class),
					r.get(7, Boolean.class), r.get(8, String.class), r.get(9, String.class), creationAudit(r)));
	}

}
