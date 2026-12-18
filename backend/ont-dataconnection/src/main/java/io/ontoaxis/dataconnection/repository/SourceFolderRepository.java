package io.ontoaxis.dataconnection.repository;

import java.util.List;

import io.ontoaxis.dataconnection.entity.OntSourceFolder;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 按身份管理个人目录树。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SourceFolderRepository extends Repository<OntSourceFolder, String> {

	/** 在读取树之前串行化同一用户的结构变更，防止并发互移成环，事务结束即释放。 */
	@Query(value = "select 1 from pg_advisory_xact_lock(hashtextextended(:issuer, hashtextextended(:subject, 0)))",
			nativeQuery = true)
	int lockTree(String issuer, String subject);

	List<OntSourceFolder> findByIssuerAndSubjectOrderByNameAscIdAsc(String issuer, String subject);

	java.util.Optional<OntSourceFolder> findByIdAndIssuerAndSubject(String id, String issuer, String subject);

	boolean existsByIdAndIssuerAndSubject(String id, String issuer, String subject);

	OntSourceFolder saveAndFlush(OntSourceFolder folder);

	void delete(OntSourceFolder folder);

}
