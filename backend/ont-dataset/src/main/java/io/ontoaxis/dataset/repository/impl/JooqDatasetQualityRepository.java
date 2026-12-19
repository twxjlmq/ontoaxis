package io.ontoaxis.dataset.repository.impl;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataset.dto.DatasetQualityReportDTO;
import io.ontoaxis.dataset.dto.DatasetQualityRuleDTO;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

/**
 * 发布版本的行数检查规则和运行报告。使用已持锁的清单行串行提交检查结果。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqDatasetQualityRepository extends AbstractJooqRepository {

	private final ResourceAuditService audit;

	public JooqDatasetQualityRepository(Optional<DSLContext> db, ResourceAuditService audit) {
		super(db, () -> new BusinessException(503, "DATASET_UNAVAILABLE", "数据集存储不可用"));
		this.audit = audit;
	}

	/** 在同一查询中确认负责人和发布版本，无需加载查询计划。 */
	public DatasetQualityRuleDTO rule(AuthenticatedIdentity actor, String id, long revision) {
		return requireDslContext()
			.fetchOptional(
					"""
							select d.revision, coalesce(q.version,0), coalesce(q.minimum_rows,0), coalesce(q.maximum_rows,0), coalesce(q.change_percent,0)
							from ont_dataset_manifest m join ont_dataset_definition d on d.manifest_id=m.id
							left join ont_dataset_quality_rule q on q.manifest_id=d.manifest_id and q.revision=d.revision
							where m.id=? and m.issuer=? and m.subject=? and not m.deleted and d.revision=?
							""",
					parseUuid(id), actor.issuer(), actor.subject(), revision)
			.map(row -> new DatasetQualityRuleDTO(row.get(0, Long.class), row.get(1, Long.class),
					row.get(2, Integer.class), row.get(3, Integer.class), row.get(4, Integer.class)))
			.orElseThrow(() -> new BusinessException(404, "DATASET_MISSING", "数据集或版本不存在"));
	}

	/** 调用方持有清单锁并已比对规则版本。 */
	public void save(AuthenticatedIdentity actor, String id, DatasetQualityRuleDTO rule) {
		requireDslContext().execute(
				"""
						insert into ont_dataset_quality_rule as q
						(manifest_id,revision,version,minimum_rows,maximum_rows,change_percent,creator_id,creator,updater_id,updater)
						values (?,?,1,?,?,?,?,?,?,?)
						on conflict (manifest_id,revision) do update set version=q.version+1,
						minimum_rows=excluded.minimum_rows,maximum_rows=excluded.maximum_rows,change_percent=excluded.change_percent,
						updater_id=excluded.updater_id,updater=excluded.updater,update_time=now()
						""",
				parseUuid(id), rule.revision(), rule.minimumRows(), rule.maximumRows(), rule.changePercent(),
				actor.subject(), actor.recordName(), actor.subject(), actor.recordName());
		this.audit.record(actor, "DATASET", id, "QUALITY");
	}

	/** 按完成顺序取最近一次通过的全量行数。零行也是有效基线。 */
	public Optional<Integer> baseline(String id, long revision) {
		return requireDslContext().fetchOptional("""
				select row_count from ont_dataset_run where manifest_id=? and revision=?
				and quality_status='PASSED' and quality_full order by ended_at desc,id limit 1
				""", parseUuid(id), revision).map(row -> row.get(0, Integer.class));
	}

	/** 运行状态和报告一次提交，回滚不会消耗异常序号。 */
	public void complete(String id, DatasetQualityReportDTO report, boolean full, boolean truncated, String errorCode,
			int issues) {
		int changed = requireDslContext().execute(
				"""
						update ont_dataset_run set ended_at=clock_timestamp(),status=?,row_count=?,truncated=?,report=?,
						quality_version=?,quality_full=?,quality_status=?,quality_reason=?,
						quality_position=case when ? then (select coalesce(max(quality_position),0)+1 from ont_dataset_run where manifest_id=?) end
						where id=? and manifest_id=? and revision=? and status='RUNNING' and purpose='BATCH'
						""",
				errorCode.isEmpty() ? "SUCCEEDED" : "FAILED", report.rowCount(), truncated,
				errorCode.isEmpty() ? "质量提示 " + issues + " 项" : errorCode, report.ruleVersion(), full, report.status(),
				report.reason(), !"PASSED".equals(report.status()), parseUuid(id), parseUuid(report.id()),
				parseUuid(id), report.revision());
		if (changed != 1)
			throw new BusinessException(409, "DATASET_RUN_CHANGED", "读取状态已发生变化");
	}

	/** 返回固定发布版本的最近报告，不含旧版无报告的运行。 */
	public List<DatasetQualityReportDTO> reports(String id, long revision) {
		return requireDslContext().fetch("""
				select id,revision,quality_version,row_count,quality_status,quality_reason,started_at
				from ont_dataset_run where manifest_id=? and revision=? and quality_status is not null
				order by ended_at desc,id limit 50
				""", parseUuid(id), revision)
			.map(row -> new DatasetQualityReportDTO(row.get(0, String.class), row.get(1, Long.class),
					row.get(2, Long.class), row.get(3, Integer.class), row.get(4, String.class),
					row.get(5, String.class), row.get(6, OffsetDateTime.class).toInstant()));
	}

}
