package io.ontoaxis.basic.repository;

import io.ontoaxis.basic.entity.SysIdentity;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * 只写入经身份平台验证的显示缓存，实时目录检索由身份平台负责。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface IdentityMappingRepository extends Repository<SysIdentity, String> {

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
