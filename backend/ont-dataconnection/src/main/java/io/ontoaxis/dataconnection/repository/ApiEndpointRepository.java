package io.ontoaxis.dataconnection.repository;

import java.util.Optional;

import io.ontoaxis.dataconnection.dto.ApiEndpointDTO;
import io.ontoaxis.dataconnection.entity.OntApiEndpoint;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/**
 * 将接口限定在已验证的来源内，分页查询不加载已提取的业务数据。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface ApiEndpointRepository extends Repository<OntApiEndpoint, String> {

	/**
	 * 当前来源版本之外的快照不再显示为可查看，避免误读旧来源内容。
	 * @param sourceId 已核实归属的来源
	 * @param sourceVersion 当前来源的内容绑定版本
	 * @param query 名称或路径中的关键字
	 * @param page 分页条件
	 * @return 接口定义及有效同步摘要
	 */
	@Query("""
			select new io.ontoaxis.dataconnection.dto.ApiEndpointDTO(
				e.id,e.name,e.method,e.path,e.rules,e.enabled,e.configVersion,e.updatedAt,e.configUpdater,
				case when e.snapshotSourceVersion=:sourceVersion then e.syncedAt else null end,
				case when e.snapshotSourceVersion=:sourceVersion then e.recordCount else 0 end,
			        new io.ontoaxis.core.dto.RecordAuditDTO(e.creatorId, e.creator, e.createTime,
			          e.updaterId, e.updater, e.updateTime))
			from OntApiEndpoint e where e.sourceId=:sourceId and
			(locate(lower(:query),lower(e.name))>0 or locate(lower(:query),lower(e.path))>0)
			order by e.updatedAt desc,e.id desc
			""")
	Page<ApiEndpointDTO> search(String sourceId, long sourceVersion, String query, Pageable page);

	/**
	 * 按来源查找接口，不以客户端提供的接口标识单独检索。
	 * @param sourceId 所属来源
	 * @param id 接口标识
	 * @return 本来源内的接口
	 */
	Optional<OntApiEndpoint> findBySourceIdAndId(String sourceId, String id);

	/**
	 * 选择用于测试连接的首个已启用接口。
	 * @param sourceId 所属来源
	 * @param method 只读请求方式
	 * @return 按名称排序后的首个接口
	 */
	Optional<OntApiEndpoint> findFirstBySourceIdAndEnabledTrueAndMethodOrderByName(String sourceId, String method);

	/**
	 * 在来源锁内校验同名冲突。
	 * @param sourceId 所属来源
	 * @param name 即将保存的名称
	 * @param id 排除当前接口
	 * @return 是否有重名接口
	 */
	boolean existsBySourceIdAndNameAndIdNot(String sourceId, String name, String id);

	/**
	 * 写入接口配置或最新结果并校验行版本。
	 * @param endpoint 当前接口
	 * @return 受管实体
	 */
	OntApiEndpoint saveAndFlush(OntApiEndpoint endpoint);

	/**
	 * 删除已验证的接口及快照。
	 * @param endpoint 当前接口
	 */
	void delete(OntApiEndpoint endpoint);

}
