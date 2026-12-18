package io.ontoaxis.dataconnection.repository;

import java.util.Optional;

import io.ontoaxis.dataconnection.dto.SourceVersionDTO;
import io.ontoaxis.dataconnection.entity.OntSourceVersion;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 所有查询在分页前限定来源、接口及生效的配置，单独读取指定版本的正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface SourceVersionRepository extends Repository<OntSourceVersion, String> {

	/**
	 * @param sourceId 本人来源
	 * @param sourceVersion 来源内容绑定版本
	 * @param endpointId 本来源下的接口，在线文档为空
	 * @param generation 当前接口规则代次
	 * @param page 分页条件
	 * @return 倒序排列的内容摘要
	 */
	@Query("""
			select new io.ontoaxis.dataconnection.dto.SourceVersionDTO(v.id,v.number,v.contentType,v.size,v.recordCount,v.sha256,v.createdAt,v.actor,v.restoredFrom,
			        new io.ontoaxis.core.dto.RecordAuditDTO(v.creatorId, v.creator, v.createTime))
			from OntSourceVersion v where v.sourceId=:sourceId and v.sourceVersion=:sourceVersion
			and v.endpointId is not distinct from :endpointId and v.generation=:generation order by v.number desc
			""")
	Page<SourceVersionDTO> summaries(String sourceId, long sourceVersion, String endpointId, long generation,
			Pageable page);

	/**
	 * @param sourceId 本人来源
	 * @param sourceVersion 来源内容绑定版本
	 * @param endpointId 本来源下的接口，在线文档为空
	 * @param generation 当前接口规则代次
	 * @param id 内容版本标识
	 * @return 当前配置下可见的版本
	 */
	Optional<OntSourceVersion> findBySourceIdAndSourceVersionAndEndpointIdAndGenerationAndId(String sourceId,
			long sourceVersion, String endpointId, long generation, String id);

	/**
	 * @param sourceId 本人来源
	 * @param endpointId 所属接口，在线文档为空
	 * @return 跨配置连续的最大序号，尚未归档时为零
	 */
	@Query("select coalesce(max(v.number),0) from OntSourceVersion v where v.sourceId=:sourceId and v.endpointId is not distinct from :endpointId")
	long lastNumber(String sourceId, String endpointId);

	/**
	 * @param version 本次新增的内容版本
	 * @return 已保存的版本
	 */
	OntSourceVersion saveAndFlush(OntSourceVersion version);

	/**
	 * @param sourceId 本人来源
	 * @param endpointId 本来源下的接口，在线文档为空
	 * @param cutoff 已超过保留上限的最大序号
	 * @return 清理的版本数量
	 */
	@Modifying
	@Query("delete from OntSourceVersion v where v.sourceId=:sourceId and v.endpointId is not distinct from :endpointId and v.number<=:cutoff")
	int prune(String sourceId, String endpointId, long cutoff);

}
