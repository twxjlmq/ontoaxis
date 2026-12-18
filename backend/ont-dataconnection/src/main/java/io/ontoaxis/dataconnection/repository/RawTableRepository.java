package io.ontoaxis.dataconnection.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import io.ontoaxis.dataconnection.dto.RawTableDTO;
import io.ontoaxis.dataconnection.dto.RawTableSummaryDTO;
import io.ontoaxis.dataconnection.entity.OntRawTable;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 按来源负责人或已校验归属的数据源访问原始表。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface RawTableRepository extends Repository<OntRawTable, String> {

	/**
	 * 在分页前限制来源归属与类型，停用来源仍可查看本地结构。
	 * @param issuer 身份签发者
	 * @param subject 负责人主体
	 * @param sourceId 来源标识，空字符串表示不限来源
	 * @param term 已去除首尾空白的关键字，按字面量匹配
	 * @param pageable 分页条件
	 * @return 按同步时间和登记标识倒序排列的摘要
	 */
	@Query("""
			select new io.ontoaxis.dataconnection.dto.RawTableSummaryDTO(
			    new io.ontoaxis.dataconnection.dto.RawTableDTO(
			        t.id, t.schemaName, t.tableName, t.fieldCount, t.syncedAt, t.version, t.fingerprint,
			        new io.ontoaxis.core.dto.RecordAuditDTO(t.creatorId, t.creator, t.createTime,
			          t.updaterId, t.updater, t.updateTime)),
			    s.id, s.name, s.enabled, s.version, s.catalog, s.connector)
			from OntRawTable t join OntDataSource s on t.sourceId = s.id
			where s.issuer = :issuer and s.subject = :subject and s.catalog is not null
			    and (:sourceId = '' or s.id = :sourceId)
			    and (locate(lower(:term), lower(s.name)) > 0
			        or locate(lower(:term), lower(t.schemaName)) > 0
			        or locate(lower(:term), lower(t.tableName)) > 0)
			order by t.syncedAt desc, t.id desc
			""")
	Page<RawTableSummaryDTO> searchOwned(String issuer, String subject, String sourceId, String term,
			Pageable pageable);

	@Query("""
			select new io.ontoaxis.dataconnection.dto.RawTableDTO(
			    t.id, t.schemaName, t.tableName, t.fieldCount, t.syncedAt, t.version, t.fingerprint,
			        new io.ontoaxis.core.dto.RecordAuditDTO(t.creatorId, t.creator, t.createTime,
			          t.updaterId, t.updater, t.updateTime))
			from OntRawTable t where t.sourceId=:sourceId
			and (locate(lower(:term), lower(t.schemaName))>0 or locate(lower(:term), lower(t.tableName))>0)
			order by t.syncedAt desc, t.id desc
			""")
	Page<RawTableDTO> search(String sourceId, String term, Pageable pageable);

	Optional<OntRawTable> findBySourceIdAndId(String sourceId, String id);

	/** 引用登记和删除按同一个本地登记行串行判定。 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from OntRawTable t where t.sourceId=:sourceId and t.id=:id")
	Optional<OntRawTable> lockRegistration(String sourceId, String id);

	/** 发布事务内幂等保留最小引用，同一版本重复使用原始表只登记一次。 */
	@Modifying
	@Query(value = "insert into ont_raw_table_reference(table_id,flow_id,release_no,creator_id,creator,create_time) "
			+ "values (:id,:flowId,:revision,:creatorId,:creator,localtimestamp) on conflict do nothing",
			nativeQuery = true)
	void retain(String id, String flowId, long revision, String creatorId, String creator);

	@Query(value = "select exists(select 1 from ont_raw_table_reference where table_id=:id)", nativeQuery = true)
	boolean referenced(String id);

	boolean existsBySourceIdAndSchemaNameAndTableName(String sourceId, String schemaName, String tableName);

	OntRawTable saveAndFlush(OntRawTable table);

	@Query("select t.tableName from OntRawTable t where t.sourceId=:sourceId and t.schemaName=:schema order by t.tableName")
	java.util.List<String> names(String sourceId, String schema, Pageable page);

	void delete(OntRawTable table);

}
