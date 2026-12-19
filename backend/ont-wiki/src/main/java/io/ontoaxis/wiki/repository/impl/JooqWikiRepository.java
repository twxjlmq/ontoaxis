package io.ontoaxis.wiki.repository.impl;

import java.util.Set;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiPredicate;

import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.jooq.AbstractJooqRepository;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.wiki.dto.WikiDefinitionDTO;
import io.ontoaxis.wiki.dto.WikiEmbeddingDTO;
import io.ontoaxis.wiki.dto.WikiChunkDTO;
import io.ontoaxis.wiki.dto.WikiPassageDTO;
import io.ontoaxis.wiki.dto.WikiScoreDTO;
import io.ontoaxis.wiki.dto.WikiSnippetDTO;
import io.ontoaxis.wiki.util.WikiPassages;
import io.ontoaxis.wiki.dto.WikiDetailDTO;
import io.ontoaxis.wiki.dto.WikiReferenceDTO;
import io.ontoaxis.wiki.dto.WikiOriginDTO;
import io.ontoaxis.wiki.dto.WikiSearchDTO;
import io.ontoaxis.wiki.dto.WikiSummaryDTO;
import org.jooq.DSLContext;
import org.jooq.Record;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.stereotype.Repository;

/**
 * 知识词条及不可变发布版本的持久化。检索先限定负责人、状态和业务条件，再按引用授权计数分页。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class JooqWikiRepository extends AbstractJooqRepository {

	private static final JsonMapper JSON = new JsonMapper();

	private static final SafeLogger LOG = SafeLogger.getLogger(JooqWikiRepository.class);

	private static final String WORK = """
			select id,definition,status,version,latest_release as release_no,opinion,
			    (select origin::text from ont_wiki_source where entry_id=ont_wiki_entry.id) as origin,
			    creator_id,creator,create_time,updater_id,updater,update_time
			from ont_wiki_entry where issuer=? and subject=? and deleted_at is null
			""";

	private static final String HISTORY = """
			select e.id,r.definition,'PUBLISHED' as status,r.version,r.release_no,r.opinion,
			    r.creator_id,r.creator,r.create_time,
			    (select origin::text from ont_wiki_source where entry_id=e.id) as origin
			from ont_wiki_entry e join ont_wiki_release r on e.id=r.entry_id
			where e.issuer=? and e.subject=? and e.deleted_at is null
			""";

	private static final String LIVE = HISTORY + """
			and e.active and e.latest_release=r.release_no
			and coalesce(nullif(r.definition->>'validFrom','')::date,current_date)<=current_date
			and coalesce(nullif(r.definition->>'validUntil','')::date,current_date)>=current_date
			""";

	private static final String SUMMARY = """
			select id,definition->>'title' as title,definition->>'topic' as topic,
			    definition->>'category' as category,status,version,release_no,opinion,
			    creator_id,creator,create_time
			""";

	private final ResourceAuditService resourceAuditService;

	/**
	 * @param context 当前业务库
	 * @param resourceAuditService 统一审计
	 */
	public JooqWikiRepository(Optional<DSLContext> context, ResourceAuditService resourceAuditService) {
		super(context, () -> new BusinessException(503, "WIKI_UNAVAILABLE", "知识库不可用"));
		this.resourceAuditService = resourceAuditService;
	}

	/**
	 * 保留轻量得分，正文不离开数据库。先筛授权，再由服务统一排名，避免不可见词条占用排名。
	 * @param actor 当前访问者
	 * @param query 关键词
	 * @param embedding 查询向量，未选择模型时为空
	 * @param visible 原始来源和关联授权
	 * @return 当前可见的候选得分
	 */
	public List<WikiScoreDTO> candidates(AuthenticatedIdentity actor, String query, WikiEmbeddingDTO embedding,
			BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		var db = requireDslContext();
		List<Object> args = new ArrayList<>();
		String distance = "null::double precision";
		if (embedding != null) {
			boolean extension = db.fetchSingle("""
					select exists(select 1 from pg_extension e join pg_type t
					    on t.typnamespace=e.extnamespace and t.typname='vector'
					    where e.extname='vector' and pg_type_is_visible(t.oid))
					""").get(0, Boolean.class);
			distance = cosine(extension);
			float[] vector = embedding.values();
			List<Object> vectorArgs = List.of(embedding.providerId(), embedding.version(), embedding.model(),
					vector.length, array(vector));
			args.addAll(vectorArgs);
			LOG.debug("匹配知识向量 dimensions={} pgvector={}", vector.length, extension);
		}
		String sql = """
							select d.id,d.release_no,d.origin,d.definition->>'references' as refs,
				coalesce(c.chunk_no,0) as chunk,coalesce(c.page_no,0) as page_no,
				coalesce(c.start_pos,0) as first_pos,coalesce(c.end_pos,char_length(d.definition->>'body')) as last_pos,
				position(q in lower(fragment)) as at_pos,
				case when lower(trim(d.definition->>'title'))=q then 5
							         when position(q in lower(d.definition->>'title'))>0 then 4
							         when position(q in lower(concat_ws(' ',d.definition->>'topic',d.definition->>'aliases',d.definition->>'scope')))>0 then 3
							         when position(q in lower(fragment))>0 then 2
							         when to_tsvector('simple',concat_ws(' ',d.definition->>'title',d.definition->>'topic',
							              d.definition->>'aliases',d.definition->>'scope',fragment))
							              @@ plainto_tsquery('simple',q) then 1 else 0 end as keyword,
							"""
				+ distance + " as distance from (" + LIVE
				+ """
						) d join ont_wiki_entry e on e.id=d.id
						left join ont_wiki_chunk c on c.entry_id=d.id and c.release_no=d.release_no
						cross join lateral (select case when c.chunk_no is null
						                     then regexp_replace(d.definition->>'body','【PDF 原件 [^】]+】','','g')
						                     else substring(d.definition->>'body' from c.start_pos+1 for c.end_pos-c.start_pos)
						                     end as fragment) passage
						cross join (select lower(?) as q) search order by d.id,c.chunk_no
						""";
		args.addAll(List.of(actor.issuer(), actor.subject(), query));
		List<WikiScoreDTO> scores = new ArrayList<>();
		String prior = null;
		boolean accessible = false;
		try (var rows = db.resultQuery(sql, args.toArray()).fetchSize(128).fetchLazy()) {
			for (Record row : rows) {
				int keyword = row.get("keyword", Integer.class);
				Double value = row.get("distance", Double.class);
				if (value != null && !Double.isFinite(value))
					value = null;
				if (keyword == 0 && value == null)
					continue;
				String id = row.get("id", String.class);
				if (!id.equals(prior)) {
					prior = id;
					accessible = allowed(row, visible);
				}
				if (!accessible)
					continue;
				int first = row.get("first_pos", Integer.class);
				int last = row.get("last_pos", Integer.class);
				int match = row.get("at_pos", Integer.class);
				int start = Math.max(first, Math.min(first + match - 25, last - 180));
				scores.add(new WikiScoreDTO(id, row.get("release_no", Long.class), keyword, value,
						row.get("chunk", Integer.class), row.get("page_no", Integer.class), start,
						Math.min(start + 180, last), match > 0));
			}
		}
		return scores;
	}

	/**
	 * 仅为最终选中的少量词条取摘录。固定版本和原始来源变化时，不返回旧排名。
	 * @param actor 当前访问者
	 * @param selected 指定词条与发布版本
	 * @param term 定位未建分块索引的 PDF 页所用关键词
	 * @param visible 复核来源和关联权限
	 * @return 按词条标识查询的摘要
	 */
	public Map<String, WikiSnippetDTO> snippets(AuthenticatedIdentity actor, List<WikiScoreDTO> selected, String term,
			BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		List<Object> args = new ArrayList<>(List.of(actor.issuer(), actor.subject()));
		for (var item : selected) {
			args.add(parseUuid(item.id()));
			args.add(item.release());
			args.add(item.start());
			args.add(item.end() - item.start());
			args.add(item.chunk());
		}
		String keys = String.join(",",
				Collections.nCopies(selected.size(), "(?::uuid,?::bigint,?::integer,?::integer,?::integer)"));
		String sql = """
				select id,origin,definition->>'references' as refs,definition->>'title' as title,
				       case when sel.chunk=0 and position('【PDF ' in definition->>'body')>0
				                        then definition->>'body' end as pdf,
				                    substring(definition->>'body' from sel.begin_pos+1 for sel.len) as excerpt from (
				""" + LIVE + ") d join (values " + keys
				+ ") sel(entry_id,revision,begin_pos,len,chunk) on d.id=sel.entry_id and d.release_no=sel.revision";
		Map<String, WikiSnippetDTO> snippets = new HashMap<>();
		for (Record row : requireDslContext().fetch(sql, args.toArray())) {
			if (!allowed(row, visible))
				continue;
			String id = row.get("id", String.class);
			var item = selected.stream().filter(score -> score.id().equals(id)).findFirst().orElseThrow();
			String pdf = row.get("pdf", String.class);
			var passage = pdf != null ? WikiPassages.excerpt(pdf, term)
					: new WikiPassageDTO(item.start(), item.end(), item.page(), row.get("excerpt", String.class));
			snippets.put(id, new WikiSnippetDTO(row.get("title", String.class), passage));
		}
		if (snippets.size() != selected.size())
			throw new BusinessException(409, "WIKI_RESULTS_CHANGED", "知识或访问范围已变化，请重新检索");
		return snippets;
	}

	/** CASE 保证只有同模型、同维度且仍为当前发布版的向量参与运算。无扩展时使用双精度累加。 */
	private static String cosine(boolean extension) {
		String metric = extension ? "coalesce(c.embedding,e.embedding)::vector <=> (?::real[])::vector" : """
				(select 1-sum(x::float8*y)/nullif(sqrt(sum(x::float8*x)*sum(y::float8*y)),0)
				    from unnest(coalesce(c.embedding,e.embedding),?::real[]) as pair(x,y))
				""";
		return """
				case when e.embedding_release=d.release_no and e.embedding_provider=? and e.embedding_version=?
				    and e.embedding_model=? and e.embedding_dimensions=? then
				""" + metric + " end";
	}

	/** 作为绑定值传给 PostgreSQL 的 real[] 文本。 */
	private static String array(float[] vector) {
		return Arrays.toString(vector).replace('[', '{').replace(']', '}');
	}

	/**
	 * 更新可重建索引，保留工作版本和不可变发布快照。
	 * @param actor 当前负责人
	 * @param id 词条标识
	 * @param release 本次向量对应的生效版本
	 * @param chunks 同一模型生成的有序片段
	 */
	public void index(AuthenticatedIdentity actor, String id, long release, List<WikiChunkDTO> chunks) {
		var embedding = chunks.getFirst().embedding();
		float[] vector = embedding.values();
		int changes = requireDslContext().execute("""
				update ont_wiki_entry set embedding=?::real[],embedding_provider=?,embedding_version=?,
				    embedding_model=?,embedding_dimensions=?,embedding_release=?
				where id=? and issuer=? and subject=? and active and deleted_at is null and latest_release=?
				""", array(vector), embedding.providerId(), embedding.version(), embedding.model(), vector.length,
				release, parseUuid(id), actor.issuer(), actor.subject(), release);
		audit(actor, id, "INDEX", changes);
		var key = parseUuid(id);
		// 取得所属行的写锁后再替换片段，失败时与词条向量一并回滚。
		var db = requireDslContext();
		db.execute("delete from ont_wiki_chunk where entry_id=?", key);
		var inserts = new ArrayList<org.jooq.Query>();
		for (int i = 0; i < chunks.size(); i++) {
			var piece = chunks.get(i);
			var location = piece.passage();
			inserts.add(db.query(
					"""
							insert into ont_wiki_chunk(entry_id,release_no,chunk_no,page_no,start_pos,end_pos,embedding,creator_id,creator)
							values(?,?,?,?,?,?,?::real[],?,?)
							""",
					key, release, i + 1, location.page(), location.start(), location.end(),
					array(piece.embedding().values()), actor.subject(), actor.recordName()));
		}
		db.batch(inserts).execute();
	}

	/**
	 * @param actor 负责人
	 * @param id 词条标识
	 * @param release 发布序号，零表示工作定义
	 * @param live 是否仅接受当前生效版本
	 * @return 指定详情
	 */
	public WikiDetailDTO detail(AuthenticatedIdentity actor, String id, long release, boolean live) {
		boolean published = live || release > 0;
		String source = live ? LIVE : published ? HISTORY : WORK;
		String sql = SUMMARY + (published ? "" : ",updater_id,updater,update_time")
				+ ",origin,definition::text as definition from (" + source + ") d where id=?"
				+ (published ? " and release_no=?" : "");
		List<Object> args = new ArrayList<>(List.of(actor.issuer(), actor.subject(), parseUuid(id)));
		if (published)
			args.add(release);
		Record row = requireDslContext().fetchOne(sql, args.toArray());
		if (row == null)
			throw new BusinessException(404, "WIKI_MISSING", "词条或版本不存在或不可用");
		return new WikiDetailDTO(summary(row, published),
				JSON.readValue(row.get("definition", String.class), WikiDefinitionDTO.class), origin(row));
	}

	/**
	 * 按批读取筛选后的摘要，只有通过关联资源检查的条目才占用页内名额。正文不进入目录查询。
	 * @param actor 负责人
	 * @param query 搜索条件
	 * @param historyId 指定历史词条或空串
	 * @param page 页码
	 * @param size 每页数量
	 * @param visible 每个资源的可见性
	 * @return 授权后的总量与摘要
	 */
	public AccessPage<WikiSummaryDTO> list(AuthenticatedIdentity actor, WikiSearchDTO query, String historyId, int page,
			int size, BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		boolean published = query.published() || !historyId.isEmpty();
		String source = !historyId.isEmpty() ? HISTORY : published ? LIVE : WORK;
		StringBuilder sql = new StringBuilder(SUMMARY);
		if (!published)
			sql.append(",updater_id,updater,update_time");
		sql.append(",origin,definition->>'references' as refs from (").append(source).append(") d where true ");
		List<Object> args = new ArrayList<>(List.of(actor.issuer(), actor.subject()));
		if (!historyId.isEmpty()) {
			sql.append(" and id=?");
			args.add(parseUuid(historyId));
		}
		if (!query.q().isEmpty()) {
			sql.append("""
					and position(lower(?) in lower(concat_ws(' ',definition->>'title',definition->>'body',
					    definition->>'topic',definition->>'aliases',definition->>'scope')))>0
					""");
			args.add(query.q());
		}
		if (!query.topic().isEmpty()) {
			sql.append(" and definition->>'topic'=?");
			args.add(query.topic());
		}
		if (!query.category().isEmpty()) {
			sql.append(" and definition->>'category'=?");
			args.add(query.category());
		}
		if (!query.status().isEmpty()) {
			sql.append(" and status=?");
			args.add(query.status());
		}
		if (query.reference() != null) {
			sql.append(" and definition->'references' @> ?::jsonb");
			args.add(JSON.writeValueAsString(List.of(query.reference())));
		}
		sql.append(" order by ");
		if (!query.q().isBlank()) {
			sql.append("(lower(trim(definition->>'title'))=lower(?)) desc,");
			args.add(query.q().strip());
		}
		sql.append(published ? "create_time desc,id,release_no desc" : "update_time desc,id");
		return queryArticlePage(sql.toString(), args.toArray(), published, page, size, visible);
	}

	/**
	 * 源文档或关联对象失权时，跳过该条目再计算分页和总量。
	 * @param sql 按固定顺序排列的候选查询
	 * @param args 绑定的过滤参数
	 * @param published 是否查询正式版本
	 * @param page 页码
	 * @param size 单页条数
	 * @param visible 来源和引用校验
	 * @return 当前仍可见的结果
	 */
	private AccessPage<WikiSummaryDTO> queryArticlePage(String sql, Object[] args, boolean published, int page,
			int size, BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		long total = 0;
		long offset = (page - 1L) * size;
		List<WikiSummaryDTO> items = new ArrayList<>(size);
		try (var rows = requireDslContext().resultQuery(sql, args).fetchSize(128).fetchLazy()) {
			for (Record row : rows) {
				if (!allowed(row, visible))
					continue;
				if (total++ >= offset && items.size() < size)
					items.add(summary(row, published));
			}
		}
		return new AccessPage<>(items, total);
	}

	/**
	 * @param actor 负责人
	 * @param visible 资源可见性
	 * @return 当前目录主题
	 */
	public List<String> topics(AuthenticatedIdentity actor,
			BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		String sql = "select distinct definition->>'topic' as topic,origin,definition->>'references' as refs from ("
				+ WORK + ") d";
		TreeSet<String> topics = new TreeSet<>();
		try (var rows = requireDslContext().resultQuery(sql, actor.issuer(), actor.subject())
			.fetchSize(128)
			.fetchLazy()) {
			for (Record row : rows) {
				if (allowed(row, visible))
					topics.add(row.get("topic", String.class));
			}
		}
		return List.copyOf(topics);
	}

	/**
	 * @param row 摘要或目录行
	 * @param visible 引用校验
	 * @return 所有依赖均可用
	 */
	private boolean allowed(Record row, BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		String refs = row.get("refs", String.class);
		return visible.test(origin(row),
				"[]".equals(refs) ? List.of() : Arrays.asList(JSON.readValue(refs, WikiReferenceDTO[].class)));
	}

	/**
	 * @param row 查询结果
	 * @return 全部版本共享的固定来源，手写词条为空
	 */
	private WikiOriginDTO origin(Record row) {
		String json = row.get("origin", String.class);
		return json == null ? null : JSON.readValue(json, WikiOriginDTO.class);
	}

	/**
	 * @param actor 当前负责人
	 * @param origin 来源指纹
	 * @return 该来源尚未删除的词条标识
	 */
	public Optional<String> duplicate(AuthenticatedIdentity actor, WikiOriginDTO origin) {
		return requireDslContext().fetchOptional("""
				select e.id from ont_wiki_source s join ont_wiki_entry e on s.entry_id=e.id
				where e.issuer=? and e.subject=? and e.deleted_at is null
				    and s.origin->>'kind'=? and s.origin->>'sourceId'=?
				""", actor.issuer(), actor.subject(), origin.kind(), origin.sourceId())
			.map(row -> row.get("id", String.class));
	}

	/**
	 * 同一负责人的候选入库及审核串行化，避免并发产生两份同源草稿或同名发布。
	 * @param actor 负责人
	 */
	public void lockScope(AuthenticatedIdentity actor) {
		requireDslContext().fetch("select 1 from pg_advisory_xact_lock(hashtextextended(?,hashtextextended(?,42)))",
				actor.issuer(), actor.subject());
	}

	/**
	 * 同时检查待审核标题及当前对外生效的标题，避免修订改名期间丢失旧发布名。
	 * @param actor 负责人
	 * @param id 当前词条标识，生成候选时为空串
	 * @param title 拟用标题
	 * @param visible 目录共用的授权校验，隐藏项不得触发提示
	 */
	public void checkTitle(AuthenticatedIdentity actor, String id, String title,
			BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		String select = "select origin,definition->>'references' as refs from (";
		String filter = ") d where id is distinct from ?::uuid and lower(trim(definition->>'title'))=lower(?)";
		String sql = select + WORK + filter + (id.isEmpty() ? " and status<>'RETIRED'" : " and status='PENDING'")
				+ " union all " + select + LIVE + filter;
		var current = id.isEmpty() ? null : parseUuid(id);
		try (var rows = requireDslContext()
			.resultQuery(sql, actor.issuer(), actor.subject(), current, title.strip(), actor.issuer(), actor.subject(),
					current, title.strip())
			.fetchSize(64)
			.fetchLazy()) {
			for (Record row : rows) {
				if (allowed(row, visible))
					throw new BusinessException(409, "WIKI_TITLE_CONFLICT", "已有同名知识，请核对内容后修改标题或修订原词条");
			}
		}
	}

	/**
	 * @param actor 负责人
	 * @param id 刚创建的知识草稿
	 * @param origin 提炼过程与固定来源
	 */
	public void bind(AuthenticatedIdentity actor, String id, WikiOriginDTO origin) {
		int changed = requireDslContext().execute("""
				insert into ont_wiki_source(entry_id,origin,creator_id,creator)
				select id,?::jsonb,?,? from ont_wiki_entry where id=? and issuer=? and subject=?
				""", JSON.writeValueAsString(origin), actor.subject(), actor.recordName(), parseUuid(id),
				actor.issuer(), actor.subject());
		audit(actor, id, "SOURCE", changed);
	}

	/**
	 * @param row 查询行
	 * @param published 是否为不可变快照
	 * @return 摘要与可用审计字段
	 */
	private WikiSummaryDTO summary(Record row, boolean published) {
		return new WikiSummaryDTO(row.get("id", String.class), row.get("title", String.class),
				row.get("topic", String.class), row.get("category", String.class), row.get("status", String.class),
				row.get("version", Long.class), row.get("release_no", Long.class), row.get("opinion", String.class),
				published ? creationAudit(row) : recordAudit(row));
	}

	/**
	 * @param actor 负责人
	 * @param definition 已校验草稿
	 * @return 新词条标识
	 */
	public String insert(AuthenticatedIdentity actor, WikiDefinitionDTO definition) {
		UUID id = UUID.randomUUID();
		int changes = requireDslContext().execute("""
				insert into ont_wiki_entry(id,issuer,subject,definition,creator_id,creator,updater_id,updater)
				values(?,?,?,?::jsonb,?,?,?,?)
				""", id, actor.issuer(), actor.subject(), JSON.writeValueAsString(definition), actor.subject(),
				actor.recordName(), actor.subject(), actor.recordName());
		audit(actor, id.toString(), "CREATE", changes);
		return id.toString();
	}

	/**
	 * @param actor 负责人
	 * @param entry 期望工作版本
	 * @param definition 更新内容
	 * @param status 新工作状态
	 * @param operation 操作编码
	 * @param comment 处理意见
	 */
	public void update(AuthenticatedIdentity actor, WikiSummaryDTO entry, WikiDefinitionDTO definition, String status,
			String operation, String comment) {
		int changes = requireDslContext().execute("""
				update ont_wiki_entry set definition=?::jsonb,status=?,opinion=?,version=version+1,
				    latest_release=latest_release+case when ?='PUBLISH' then 1 else 0 end,
				    active=case when ?='PUBLISH' then true when ?='RETIRE' then false else active end,
				    deleted_at=case when ?='DELETE' then now() else null end,
				    updater_id=?,updater=?,update_time=now()
				where id=? and issuer=? and subject=? and version=? and deleted_at is null
				""", JSON.writeValueAsString(definition), status, comment, operation, operation, operation, operation,
				actor.subject(), actor.recordName(), parseUuid(entry.id()), actor.issuer(), actor.subject(),
				entry.version());
		audit(actor, entry.id(), operation, changes);
		if ("PUBLISH".equals(operation) || "RETIRE".equals(operation) || "DELETE".equals(operation)) {
			requireDslContext().execute("delete from ont_wiki_chunk where entry_id=?", parseUuid(entry.id()));
			requireDslContext().execute("""
					update ont_wiki_entry set embedding=null,embedding_provider=null,embedding_version=null,
					    embedding_model=null,embedding_dimensions=null,embedding_release=null
					where id=? and embedding is not null
					""", parseUuid(entry.id()));
		}
		if ("PUBLISH".equals(operation)) {
			requireDslContext().execute(
					"""
							insert into ont_wiki_release(entry_id,release_no,version,definition,opinion,creator_id,creator)
							select id,latest_release,version,definition,opinion,updater_id,updater from ont_wiki_entry where id=?
							""",
					parseUuid(entry.id()));
		}
	}

	/**
	 * @param actor 操作人
	 * @param id 词条标识
	 * @param operation 操作编码
	 * @param changes 受影响行数
	 */
	private void audit(AuthenticatedIdentity actor, String id, String operation, int changes) {
		if (changes != 1) {
			LOG.warn("知识写入冲突 articleId={} operation={}", id, operation);
			throw new BusinessException(409, "WIKI_CONFLICT", "词条已变更，请刷新后重试");
		}
		this.resourceAuditService.record(actor, "WIKI_ARTICLE", id, operation);
	}

	/**
	 * 按生效版本的标题搜索，不能通过命中数反查来源原件。
	 * @param actor 当前执行人
	 * @param query 标题关键词
	 * @param versions 允许的「词条标识:发布序号」，空集合不授权，个人调用传 null
	 * @param page 从一开始的页码
	 * @param size 单页条数
	 * @param visible 来源和引用校验
	 * @return 已核验来源和相关资源的正式知识摘要
	 */
	public AccessPage<WikiSummaryDTO> searchTitles(AuthenticatedIdentity actor, String query, Set<String> versions,
			int page, int size, BiPredicate<WikiOriginDTO, List<WikiReferenceDTO>> visible) {
		String sql = SUMMARY + ",origin,definition->>'references' as refs from (" + LIVE + """
				) d where position(lower(?) in lower(definition->>'title'))>0
				and (?::jsonb is null or jsonb_exists(?::jsonb, id::text || ':' || release_no::text))
				order by create_time desc,id
				""";
		String allowed = versions == null ? null : JSON.writeValueAsString(versions);
		return queryArticlePage(sql, new Object[] { actor.issuer(), actor.subject(), query, allowed, allowed }, true,
				page, size, visible);
	}

}
