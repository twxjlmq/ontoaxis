package io.ontoaxis.workshop.repository.impl;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.Optional;
import java.util.UUID;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.workshop.dto.LineageViewDTO;
import io.ontoaxis.workshop.dto.LineageLayoutDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * 追加画面版本。先取最新修订再判断接收人，撤回共享不会让旧版重新出现。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqLineageViewRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final String LATEST = """
			not exists (select 1 from ont_workshop_lineage_view next where next.view_id=v.view_id and next.version>v.version)
			""";

	/**
	 * @param db 业务数据库
	 */
	public JooqLineageViewRepository(Optional<DSLContext> db) {
		super(db, () -> new BusinessException(503, "VIEW_STORAGE", "画面存储不可用"));
	}

	/**
	 * @param actor 访问人
	 * @param page 页码
	 * @param keys 当前可见资源
	 * @param id 指定时仅返回本人未删除画面的历史版本
	 * @return 私有及明确共享的可见版本
	 */
	public List<LineageViewDTO> list(AuthenticatedIdentity actor, UUID id, int page, Set<String> keys) {
		var db = requireDslContext();
		var rows = id == null
				? db.fetch(
						"""
															select v.* from ont_workshop_lineage_view v where v.issuer=? and (v.creator_id=? or (v.recipient=? and not exists(
								select 1 from jsonb_array_elements(v.layout->'entries') e where e->>'note' is null and
								e->>'key' not in (select jsonb_array_elements_text(?::jsonb)))))
															and v.layout is not null and
															"""
								+ LATEST + " order by v.create_time desc,v.view_id limit 20 offset ?",
						actor.issuer(), actor.subject(), actor.subject(), JSON.writeValueAsString(keys),
						(page - 1L) * 20)
				: db.fetch(
						"""
								select v.* from ont_workshop_lineage_view v where v.view_id=? and v.issuer=? and v.creator_id=?
								and not exists(select 1 from ont_workshop_lineage_view d where d.view_id=v.view_id and d.layout is null)
								order by version desc limit 20 offset ?
								""",
						id, actor.issuer(), actor.subject(), (page - 1L) * 20);
		return rows.map(row -> view(actor, row));
	}

	/**
	 * @param actor 保存人
	 * @param id 画面标识
	 * @param version 基线版本
	 * @param title 标题
	 * @param layout 布局，空表示删除
	 * @param recipient 接收人
	 * @return 保存后的版本
	 */
	public LineageViewDTO append(AuthenticatedIdentity actor, UUID id, long version, String title,
			LineageLayoutDTO layout, String recipient) {
		var row = requireDslContext().fetchOne("""
				insert into ont_workshop_lineage_view(view_id,version,issuer,title,layout,recipient,creator_id,creator)
				select ?::uuid,?::bigint,?,?,?::jsonb,?,?,?
				where ?::bigint=0 or exists(select 1 from ont_workshop_lineage_view v where v.view_id=? and v.version=?
				and v.issuer=? and v.creator_id=? and v.layout is not null)
				on conflict(view_id,version) do nothing returning *
				""", id, version + 1, actor.issuer(), title, layout == null ? null : JSON.writeValueAsString(layout),
				recipient, actor.subject(), actor.recordName(), version, id, version, actor.issuer(), actor.subject());
		if (row == null)
			throw new BusinessException(409, "VIEW_CONFLICT", "视图已更新或不可维护，请刷新后重试");
		return view(actor, row);
	}

	private LineageViewDTO view(AuthenticatedIdentity actor, Record row) {
		boolean owned = actor.subject().equals(row.get("creator_id", String.class));
		String layout = row.get("layout", String.class);
		return new LineageViewDTO(row.get("view_id", String.class), row.get("version", long.class),
				row.get("title", String.class), layout == null ? null : JSON.readValue(layout, LineageLayoutDTO.class),
				owned, owned ? row.get("recipient", String.class) : "", row.get("create_time", Instant.class),
				java.util.Objects.toString(row.get("creator"), ""));
	}

}
