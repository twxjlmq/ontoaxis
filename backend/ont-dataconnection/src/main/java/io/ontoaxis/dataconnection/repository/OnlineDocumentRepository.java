package io.ontoaxis.dataconnection.repository;

import java.util.Optional;

import io.ontoaxis.dataconnection.entity.OntOnlineDocument;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 按已授权来源维护唯一的在线文档快照。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface OnlineDocumentRepository extends Repository<OntOnlineDocument, String> {

	/**
	 * 读取同步的版本前提，不在网络请求期间持有上次正文。
	 * @param sourceId 目标来源
	 * @return 已保存的快照版本
	 */
	@Query("select d.version from OntOnlineDocument d where d.sourceId=:sourceId")
	Optional<Long> revision(String sourceId);

	/**
	 * 按来源查询即将替换的快照。
	 * @param sourceId 目标来源
	 * @return 最近一次成功的快照
	 */
	Optional<OntOnlineDocument> findBySourceId(String sourceId);

	/**
	 * 禁止以新地址或新凭据读取旧配置的快照。
	 * @param sourceId 目标来源
	 * @param sourceVersion 当前来源的内容绑定版本
	 * @return 对应版本的快照
	 */
	Optional<OntOnlineDocument> findBySourceIdAndSourceVersion(String sourceId, long sourceVersion);

	/**
	 * 执行唯一约束和乐观锁检查。
	 * @param document 当前快照
	 * @return 已保存的快照
	 */
	OntOnlineDocument saveAndFlush(OntOnlineDocument document);

}
