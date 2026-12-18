package io.ontoaxis.automation.repository.impl;

import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.automation.dto.AutomationDefinitionDTO;
import io.ontoaxis.automation.dto.AutomationDetailDTO;
import io.ontoaxis.automation.dto.AutomationSummaryDTO;
import io.ontoaxis.automation.enums.AutomationStatus;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.jooq.Result;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 管理工作定义、发布快照及消费起点。仅工作变更更新记录审计，游标推进由调度器负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqAutomationCatalogRepository extends AbstractJooqRepository {

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqAutomationCatalogRepository.class);

	private static final JsonMapper JSON = new JsonMapper();

	private static final String SUMMARY = """
			select r.id,r.definition->>'name' as name,r.definition->>'description' as description,
			    coalesce(r.owner_name,r.subject) as owner,r.version,r.latest_release,
			    r.version<>r.published_version as changed,r.enabled,
			    r.creator_id,r.creator,r.create_time,r.updater_id,r.updater,r.update_time
			""";

	private static final String SCOPE = """
			from ont_automation_rule r where r.issuer=? and r.subject=? and r.deleted_at is null
			""";

	private static final String SEARCH = """
			and position(lower(?) in lower(concat_ws(' ',r.definition->>'name',r.definition->>'description')))>0
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 当前事务的数据库上下文
	 * @param resourceAuditService 资源变更审计
	 */
	public JooqAutomationCatalogRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "AUTOMATION_UNAVAILABLE", "自动化存储不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * @param actor 规则负责人
	 * @param query 关键字
	 * @param status 按发布及启停状态筛选，空值不限
	 * @param page 页码
	 * @param size 每页条数
	 * @return 同一负责人及过滤范围内的摘要和总数
	 */
	public AccessPage<AutomationSummaryDTO> findRules(AuthenticatedIdentity actor, String query,
			AutomationStatus status, int page, int size) {
		String filter = SCOPE + SEARCH + switch (status) {
			case ACTIVE -> " and r.enabled";
			case PAUSED -> " and not r.enabled and r.latest_release>0";
			case DRAFT -> " and r.latest_release=0";
			case null -> "";
		};
		DSLContext db = requireDslContext();
		long count = db.fetchSingle("select count(*) " + filter, actor.issuer(), actor.subject(), query)
			.get(0, Long.class);
		Result<Record> rows = db.fetch(SUMMARY + filter + " order by r.update_time desc,r.id limit ? offset ?",
				actor.issuer(), actor.subject(), query, size, (page - 1L) * size);
		return new AccessPage<>(rows.map(row -> mapSummary(row, false)), count);
	}

	/**
	 * @param actor 规则负责人
	 * @param id 规则标识
	 * @return 工作摘要，未找到或归属不符时拒绝访问
	 */
	public AutomationSummaryDTO getSummary(AuthenticatedIdentity actor, String id) {
		Record row = requireDslContext().fetchOne(SUMMARY + SCOPE + " and r.id=?", actor.issuer(), actor.subject(),
				parseUuid(id));
		return mapSummary(row, false);
	}

	/**
	 * 读取定义与同一时点的审计信息。
	 * @param actor 规则负责人
	 * @param id 规则标识
	 * @param release 发布序号，零表示工作定义
	 * @return 工作定义或不可变快照，未找到时抛出业务异常
	 */
	public AutomationDetailDTO getDetail(AuthenticatedIdentity actor, String id, long release) {
		if (release == 0) {
			return getDraft(actor, id, false);
		}
		Record row = requireDslContext().fetchOne("""
				select r.id,s.definition->>'name' as name,s.definition->>'description' as description,
				    coalesce(r.owner_name,r.subject) as owner,s.version,s.release_no as latest_release,
				    false as changed,r.enabled and r.latest_release=s.release_no as enabled,
				    s.creator_id,s.creator,s.create_time,s.definition::text as definition
				from ont_automation_rule r join ont_automation_release s on s.rule_id=r.id
				where r.issuer=? and r.subject=? and r.id=? and r.deleted_at is null and s.release_no=?
				""", actor.issuer(), actor.subject(), parseUuid(id), release);
		return mapDetail(row, true);
	}

	/**
	 * 读发布候选时锁定单条规则，避免取得新起点后旧版本又推进游标。锁由发布事务释放。
	 * @param actor 规则负责人
	 * @param id 规则标识
	 * @param publishing 是否准备切换发布版本
	 * @return 当前工作定义，未找到时抛出业务异常
	 */
	public AutomationDetailDTO getDraft(AuthenticatedIdentity actor, String id, boolean publishing) {
		String query = SUMMARY + ",r.definition::text as definition " + SCOPE + " and r.id=?"
				+ (publishing ? " for update" : "");
		Record row = requireDslContext().fetchOne(query, actor.issuer(), actor.subject(), parseUuid(id));
		return mapDetail(row, false);
	}

	/**
	 * 创建工作定义或更新指定版本。已启用版本继续按旧快照运行。
	 * @param actor 规则负责人
	 * @param id 规则标识
	 * @param version 创建时为零，修改时为预期工作版本
	 * @param definition 工作定义
	 */
	public void save(AuthenticatedIdentity actor, String id, long version, AutomationDefinitionDTO definition) {
		String json = JSON.writeValueAsString(definition);
		if (json.contains("\\u0000")) {
			throw new BusinessException(422, "AUTOMATION_INVALID", "规则定义不能包含空字符");
		}
		DSLContext db = requireDslContext();
		UUID key = parseUuid(id);
		int affected = version == 0
				? db.execute("""
						insert into ont_automation_rule(id,issuer,subject,owner_name,definition,
						    creator_id,creator,updater_id,updater)
						values(?,?,?,?,?::jsonb,?,?,?,?)
						""", key, actor.issuer(), actor.subject(), actor.recordName(), json, actor.subject(),
						actor.recordName(), actor.subject(), actor.recordName())
				: db.execute("""
						update ont_automation_rule set definition=?::jsonb,version=version+1,
						    updater_id=?,updater=?,update_time=now()
						where id=? and issuer=? and subject=? and version=? and deleted_at is null
						""", json, actor.subject(), actor.recordName(), key, actor.issuer(), actor.subject(), version);
		recordChange(affected, actor, id, version == 0 ? "CREATE" : "UPDATE");
	}

	/**
	 * 启用新版本并固定其工作定义。前一版本已接收的运行仍可查询原快照。
	 * @param actor 规则负责人
	 * @param id 规则标识
	 * @param version 校验过的工作版本
	 * @param cursor 新触发源的起始水位
	 */
	public void publish(AuthenticatedIdentity actor, String id, long version, long cursor) {
		int affected = requireDslContext().execute("""
				with activated as (
				    update ont_automation_rule set latest_release=latest_release+1,enabled=true,
				        version=version+1,published_version=version+1,cursor_no=?,next_poll_at=now(),
				        updater_id=?,updater=?,update_time=now()
				    where id=? and issuer=? and subject=? and version=? and deleted_at is null
				        and (not enabled or version>published_version)
				    returning id,latest_release,version,definition,updater_id,updater
				)
				insert into ont_automation_release(rule_id,release_no,version,definition,creator_id,creator)
				select id,latest_release,version,definition,updater_id,updater from activated
				""", cursor, actor.subject(), actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(),
				version);
		recordChange(affected, actor, id, "PUBLISH");
	}

	/**
	 * 停用仅改变接收状态，保留原有草稿是否有变动的事实。
	 * @param actor 规则负责人
	 * @param id 规则标识
	 * @param version 预期工作版本
	 */
	public void disable(AuthenticatedIdentity actor, String id, long version) {
		int affected = requireDslContext().execute("""
				update ont_automation_rule set enabled=false,version=version+1,
				    published_version=case when published_version=version then version+1 else published_version end,
				    updater_id=?,updater=?,update_time=now()
				where id=? and issuer=? and subject=? and version=? and enabled and deleted_at is null
				""", actor.subject(), actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(), version);
		recordChange(affected, actor, id, "DISABLE");
	}

	/**
	 * @param actor 规则负责人
	 * @param id 未发布的规则标识
	 * @param version 预期工作版本
	 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		int affected = requireDslContext().execute("""
				update ont_automation_rule set deleted_at=now(),version=version+1,
				    updater_id=?,updater=?,update_time=now()
				where id=? and issuer=? and subject=? and version=? and latest_release=0 and deleted_at is null
				""", actor.subject(), actor.recordName(), parseUuid(id), actor.issuer(), actor.subject(), version);
		recordChange(affected, actor, id, "DELETE");
	}

	/**
	 * @param row 包含规则定义和摘要的数据行
	 * @param historical 是否为发布快照
	 * @return 与版本对应的规则定义及摘要
	 */
	private AutomationDetailDTO mapDetail(Record row, boolean historical) {
		AutomationSummaryDTO summary = mapSummary(row, historical);
		return new AutomationDetailDTO(summary,
				JSON.readValue(row.get("definition", String.class), AutomationDefinitionDTO.class));
	}

	/**
	 * @param row 当前身份可见的规则摘要行
	 * @param historical 是否为发布快照
	 * @return 工作或发布摘要，未找到时统一返回不可见
	 */
	private AutomationSummaryDTO mapSummary(Record row, boolean historical) {
		if (row == null) {
			throw new BusinessException(404, "AUTOMATION_MISSING", "自动化规则或版本不存在或不可访问");
		}
		return new AutomationSummaryDTO(row.get("id", String.class), row.get("name", String.class),
				row.get("description", String.class), row.get("owner", String.class), row.get("version", Long.class),
				row.get("latest_release", Long.class), row.get("changed", Boolean.class),
				row.get("enabled", Boolean.class), historical ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * @param affected 满足负责人、版本和状态的写入行数
	 * @param actor 操作者
	 * @param id 规则标识
	 * @param operation 操作类型
	 */
	private void recordChange(int affected, AuthenticatedIdentity actor, String id, String operation) {
		if (affected != 1) {
			LOG.warn("自动化规则变更冲突 ruleId={} operation={} affected={}", id, operation, affected);
			throw new BusinessException(409, "AUTOMATION_CONFLICT", "规则状态或版本已变更，请刷新后重试");
		}
		this.resourceAuditService.record(actor, "AUTOMATION_RULE", id, operation);
	}

}
