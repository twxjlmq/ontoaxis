package io.ontoaxis.access.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import io.ontoaxis.access.entity.OntAccessCredential;
import io.ontoaxis.core.dto.UserDataScopeDTO;
import io.ontoaxis.core.repository.jpa.DataScopeSpecification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 凭据专用存取，禁止向通用实体通知消费者发布摘要。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface AccessCredentialRepository extends Repository<OntAccessCredential, String> {

	/**
	 * 持久化管理变更并刷新版本。
	 * @param credential 凭据实体
	 * @return 已保存记录
	 */
	OntAccessCredential saveAndFlush(OntAccessCredential credential);

	/**
	 * 分页查询当前所有者的令牌。
	 * @param issuer 签发者
	 * @param ownerSubject 所有者标识
	 * @param pageable 分页
	 * @return 个人令牌页
	 */
	Page<OntAccessCredential> findByIssuerAndOwnerSubjectAndClientIdIsNullOrderByValidAfterDescIdDesc(String issuer,
			String ownerSubject, Pageable pageable);

	/**
	 * 复用 Spring Data 的条件分页，避免暴露凭据的通用批量写入方法。
	 * @param specification 查询条件
	 * @param pageable 排序与分页
	 * @return 凭据页
	 */
	Page<OntAccessCredential> findAll(Specification<OntAccessCredential> specification, Pageable pageable);

	/**
	 * 从同一身份源按负责人查询应用，排除个人令牌。
	 * @param scope 授权范围
	 * @param page 分页
	 * @return 应用页
	 */
	default Page<OntAccessCredential> findMachineApplications(UserDataScopeDTO scope, PageRequest page) {
		return findAll(machines(scope), page.withSort(Sort.Direction.DESC, "createTime", "id"));
	}

	/**
	 * @param scope 负责人数据范围
	 * @param id 应用标识
	 * @return 授权范围内的应用
	 */
	default Optional<OntAccessCredential> machine(UserDataScopeDTO scope, String id) {
		return findAll(machines(scope).and((root, query, builder) -> builder.equal(root.get("id"), id)),
				PageRequest.of(0, 1))
			.stream()
			.findFirst();
	}

	/** 应用详情与列表必须使用同一负责人范围。 */
	private static Specification<OntAccessCredential> machines(UserDataScopeDTO scope) {
		return (root, query, builder) -> builder.and(builder.isNotNull(root.get("clientId")), DataScopeSpecification
			.createDataScopePredicate(scope, builder, root.get("issuer"), root.get("ownerSubject")));
	}

	/**
	 * 查询摘要完全匹配的个人凭据。
	 * @param digest 令牌校验摘要
	 * @return 匹配记录
	 */
	Optional<OntAccessCredential> findByDigest(String digest);

	/**
	 * 批量排除已登记的客户端，停用的应用也保留绑定。
	 * @param issuer 当前签发者
	 * @param ids 当前页的客户端标识
	 * @return 已绑定的客户端标识
	 */
	@Query("select c.clientId from OntAccessCredential c where c.issuer=:issuer and c.clientId in :ids")
	Set<String> registeredClientIds(String issuer, List<String> ids);

	/**
	 * 查找服务账号映射。
	 * @param issuer 签发者
	 * @param clientId 客户端标识
	 * @return 已登记应用
	 */
	Optional<OntAccessCredential> findByIssuerAndClientId(String issuer, String clientId);

	/**
	 * 写操作锁定目标，读取后还需验证所有者与版本。
	 * @param id 记录标识
	 * @return 待更新凭据
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from OntAccessCredential c where c.id=:id")
	Optional<OntAccessCredential> findForUpdate(String id);

	/**
	 * 外部校验完成后以状态和版本为条件记录使用，不改变管理版本。
	 * @param id 凭据主键
	 * @param version 校验前版本
	 * @param now 使用时间
	 * @return 仍处于同一有效版本时更新一行
	 */
	@Modifying(clearAutomatically = true)
	@Query("""
			update OntAccessCredential c set c.lastUsedAt=case
			    when c.lastUsedAt is null or c.lastUsedAt<:now then :now else c.lastUsedAt end
			where c.id=:id and c.version=:version and c.revokedAt is null and c.validAfter<=:now
			and (c.expiresAt is null or c.expiresAt>:now)
			""")
	int markUsed(String id, long version, OffsetDateTime now);

}
