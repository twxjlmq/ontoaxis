package io.ontoaxis.dataconnection.repository;

import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** 限定负责人后查询数据源。 */
public interface DataSourceRepository extends Repository<OntDataSource, String> {

	OntDataSource saveAndFlush(OntDataSource source);

	Optional<OntDataSource> findByIdAndIssuerAndSubject(String id, String issuer, String subject);

	/** 只在本地落库期间阻止同一来源换绑或停用，源端请求不持锁。 */
	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select s from OntDataSource s where s.id=:id and s.issuer=:issuer and s.subject=:subject")
	Optional<OntDataSource> lockForStructure(String id, String issuer, String subject);

	boolean existsByDocument_IdAndIdNot(String documentId, String id);

	/**
	 * 按负责人、来源类型与关键字分页，数据库范围包含停用的来源。
	 * @param issuer 身份签发者
	 * @param subject 负责人主体
	 * @param term 搜索关键字
	 * @param databaseOnly 是否只返回数据库
	 * @param pageable 分页条件
	 * @return 匹配条件的数据源
	 */
	@org.springframework.data.jpa.repository.EntityGraph(attributePaths = "document")
	@Query("""
			select s from OntDataSource s left join s.document f
			where s.issuer = :issuer and s.subject = :subject
			    and (:databaseOnly = false or s.catalog is not null)
			    and (locate(lower(:term), lower(s.name)) > 0
			        or locate(lower(:term), lower(s.catalog)) > 0
			        or locate(lower(:term), lower(s.address)) > 0
			        or locate(lower(:term), lower(coalesce(f.displayName, f.name))) > 0)
			order by s.updatedAt desc, s.id desc
			""")
	Page<OntDataSource> search(String issuer, String subject, String term, boolean databaseOnly, Pageable pageable);

	/**
	 * 在远程换取单次令牌前，以原密文和配置版本限定短期刷新权。
	 * @param id 来源标识
	 * @param version 来源版本
	 * @param cipher 当前密文
	 * @param now 领取时间
	 * @param until 刷新权过期时间
	 * @return 领取成功时为一，否则为零
	 */
	@Modifying
	@Query("update OntDataSource s set s.feishuRefreshUntil=:until where s.id=:id and s.version=:version and s.encryptedAuth=:cipher and (s.feishuRefreshUntil is null or s.feishuRefreshUntil<:now)")
	int claimRefresh(String id, long version, String cipher, Instant now, Instant until);

	/**
	 * 刷新只替换密文，避免使同来源的调度和历史配置版本失效。
	 * @param id 来源标识
	 * @param cipher 刷新前的密文
	 * @param until 本次领取的截止时间
	 * @param replacement 新密文，失败时仍为原密文
	 * @return 同一授权仍有效时为一
	 */
	@Modifying
	@Query("update OntDataSource s set s.encryptedAuth=:replacement,s.feishuRefreshUntil=null where s.id=:id and s.encryptedAuth=:cipher and s.feishuRefreshUntil=:until")
	int finishRefresh(String id, String cipher, Instant until, String replacement);

}
