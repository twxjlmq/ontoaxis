package io.ontoaxis.web.repository;

import java.time.Instant;
import java.util.Optional;
import io.ontoaxis.web.entity.OntTask;
import io.ontoaxis.web.task.TaskState;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** 身份过滤先于分页，后台推进在短事务内锁定单条任务。 */
public interface TaskRepository extends Repository<OntTask, String> {

	OntTask saveAndFlush(OntTask task);

	Optional<OntTask> findByIssuerAndSubjectAndTaskTypeAndRequestKey(String issuer, String subject, String type,
			String key);

	Optional<OntTask> findByIdAndIssuerAndSubject(String id, String issuer, String subject);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<OntTask> findForUpdateByIdAndIssuerAndSubject(String id, String issuer, String subject);

	long countByFinishedAtIsNull();

	long countByIssuerAndSubjectAndFinishedAtIsNull(String issuer, String subject);

	@Query("select t from OntTask t where t.issuer=:issuer and t.subject=:subject and (:state is null or t.state=:state) order by t.createdAt desc,t.id desc")
	Page<OntTask> search(String issuer, String subject, TaskState state, Pageable pageable);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select t from OntTask t where t.finishedAt is null and (t.leaseUntil is null or t.leaseUntil<=:now) order by t.createdAt,t.id limit 1")
	Optional<OntTask> claimable(Instant now);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<OntTask> findForUpdateById(String id);

}
