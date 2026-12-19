package io.ontoaxis.dataconnection.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import io.ontoaxis.dataconnection.entity.OntSourceFile;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 查询、聚合、写锁均在可信身份下执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SourceFileRepository extends Repository<OntSourceFile, String> {

	OntSourceFile saveAndFlush(OntSourceFile file);

	/** 同批文件调整随事务统一刷新。 */
	OntSourceFile save(OntSourceFile file);

	@Query("select f from OntSourceFile f where f.issuer=:issuer and f.subject=:subject and f.state<>REMOVED and (:allFolders=true or f.folderId=:folderId or (:folderId is null and f.folderId is null)) and (:pdfOnly=false or (lower(f.name) like '%.pdf' and f.state in (READY,BOUND))) and locate(lower(:term),lower(coalesce(f.displayName,f.name)))>0 order by f.createdAt desc,f.id desc")
	Page<OntSourceFile> search(String issuer, String subject, String term, String folderId, boolean allFolders,
			boolean pdfOnly, Pageable page);

	boolean existsByFolderId(String folderId);

	/** 按稳定顺序锁定当前身份的原件，批量操作先验证数量再修改。 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select f from OntSourceFile f where f.issuer=:issuer and f.subject=:subject and f.id in :ids and f.state<>REMOVED order by f.id")
	List<OntSourceFile> lockFiles(String issuer, String subject, List<String> ids);

	@Query("select coalesce(sum(f.size),0) from OntSourceFile f where f.issuer=:issuer and f.subject=:subject and f.state<>REMOVED")
	long occupied(String issuer, String subject);

	Optional<OntSourceFile> findByIdAndIssuerAndSubject(String id, String issuer, String subject);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<OntSourceFile> findForUpdateByIdAndIssuerAndSubject(String id, String issuer, String subject);

}
