package io.ontoaxis.basic.repository;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.basic.dto.DictionaryDTO;
import io.ontoaxis.basic.entity.SysDictionary;
import io.ontoaxis.core.repository.BaseRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;

/**
 * 按字典编码和名称过滤并在数据库分页。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DictionaryRepository extends BaseRepository<SysDictionary> {

	/** 共用父链查询，写入只锁根行，避免锁等待前加载过期节点。 */
	String ANCESTORS = """
			with recursive path as (
			    select id, parent_id from sys_dictionary where id = :id
			    union all
			    select p.id, p.parent_id from sys_dictionary p join path c on p.id = c.parent_id
			)
			""";

	/**
	 * @param parentId 上级，空值仅查根
	 * @param query 名称或编码片段
	 * @param page 分页与排序
	 * @return 管理节点
	 */
	@Query("""
			select new io.ontoaxis.basic.dto.DictionaryDTO(d.id, d.code, d.name, d.enabled, d.sortOrder,
			d.parentId, d.remark, exists (select c.id from SysDictionary c where c.parentId = d.id),
			new io.ontoaxis.core.dto.RecordAuditDTO(d.creatorId,d.creator,d.createTime,d.updaterId,d.updater,d.updateTime))
			from SysDictionary d where
			((:parentId is null and d.parentId is null) or d.parentId = :parentId)
			and (locate(lower(:query), lower(d.code)) > 0
			or locate(lower(:query), lower(d.name)) > 0)
			""")
	Page<DictionaryDTO> search(String parentId, String query, Pageable page);

	/**
	 * @param code 根编码
	 * @return 根字典
	 */
	Optional<SysDictionary> findByParentIdIsNullAndCode(String code);

	/**
	 * @param parentId 直接上级，根节点为空
	 * @param code 节点编码
	 * @return 是否重复
	 */
	boolean existsByParentIdAndCode(String parentId, String code);

	/**
	 * @param parentId 节点标识
	 * @return 是否存在下级
	 */
	boolean existsByParentId(String parentId);

	/**
	 * @param parentId 直接上级
	 * @param codes 本批选项编码
	 * @return 已存在的同级节点
	 */
	List<SysDictionary> findByParentIdAndCodeIn(String parentId, java.util.Set<String> codes);

	/**
	 * 串行化同一棵树的结构修改，防止并发移动形成环。
	 * @param id 任意节点标识
	 * @return 所属根节点
	 */
	@Query(value = ANCESTORS + """
			select d.* from sys_dictionary d join path p on d.id = p.id
			where p.parent_id is null for update of d
			""", nativeQuery = true)
	Optional<SysDictionary> lockRoot(String id);

	/**
	 * @param id 起点
	 * @return 从起点到根的路径
	 */
	@Query(value = ANCESTORS + "select d.* from sys_dictionary d join path p on d.id = p.id", nativeQuery = true)
	List<SysDictionary> ancestors(String id);

	/**
	 * @param parentId 上级标识
	 * @param page 分页及排序
	 * @return 启用的直接下级
	 */
	Page<SysDictionary> findByParentIdAndEnabledTrue(String parentId, Pageable page);

	/**
	 * @param id 起点
	 * @param maxRows 结果保护上限，额外读取一行判断溢出
	 * @return 可选分支，递归时跳过停用节点
	 */
	@Query(value = """
			with recursive branch as (
			    select d.* from sys_dictionary d where d.parent_id = :id and d.enabled
			    union all
			    select d.* from sys_dictionary d join branch b on d.parent_id = b.id where d.enabled
			) select branch.* from branch limit :maxRows
			""", nativeQuery = true)
	List<SysDictionary> branch(String id, int maxRows);

}
