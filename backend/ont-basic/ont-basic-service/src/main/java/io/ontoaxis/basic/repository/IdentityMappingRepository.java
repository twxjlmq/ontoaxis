package io.ontoaxis.basic.repository;

import io.ontoaxis.basic.dto.IdentityDTO;
import io.ontoaxis.basic.entity.SysIdentity;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 管理经过验证的最小身份映射，仅开放目录检索、存在性查询和登录同步。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityMappingRepository extends Repository<SysIdentity, String> {

	/**
	 * 按用户名、姓名或主体标识做字面子串匹配，按签发者和主体稳定分页。
	 * @param term 转为小写的搜索词，空字符串匹配全部
	 * @param pageable 从零开始的分页条件
	 * @return 当前页身份映射及匹配总数
	 */
	@Query("""
			select new io.ontoaxis.basic.dto.IdentityDTO(i.issuer, i.subject, i.username, i.displayName)
			from SysIdentity i
			where locate(:term, lower(i.username)) > 0
			   or locate(:term, lower(i.displayName)) > 0
			   or locate(:term, lower(i.subject)) > 0
			order by i.issuer, i.subject
			""")
	Page<IdentityDTO> findIdentities(@Param("term") String term, Pageable pageable);

	/**
	 * @param issuer 可信签发者
	 * @param subject 签发者内稳定主体标识
	 * @return 身份引用是否已登记
	 */
	boolean existsByIssuerAndSubject(String issuer, String subject);

	/**
	 * 同一身份可能并发登录，按唯一键原子插入或更新显示信息。
	 * @param issuer 可信签发者
	 * @param subject 签发者内稳定主体标识
	 * @param username 最近登录用户名，缺失时为空字符串
	 * @param displayName 姓名或昵称，缺失时清空旧值
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(value = """
			insert into sys_identity(issuer, subject, username, display_name)
			values (:issuer, :subject, :username, :displayName)
			on conflict (issuer, subject) do update
			set username = excluded.username, display_name = excluded.display_name
			""", nativeQuery = true)
	void upsertIdentity(@Param("issuer") String issuer, @Param("subject") String subject,
			@Param("username") String username, @Param("displayName") String displayName);

}
