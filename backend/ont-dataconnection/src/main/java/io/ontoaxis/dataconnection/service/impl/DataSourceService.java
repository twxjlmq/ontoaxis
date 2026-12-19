package io.ontoaxis.dataconnection.service.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.CatalogDTO;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.entity.OntDataSource;
import io.ontoaxis.dataconnection.entity.OntSourceFile;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.SourceFileRepository;
import io.ontoaxis.dataconnection.repository.SourceFolderRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 数据源登记、版本管理与可用性检查，不在事务中执行远程调用。 */
@Service
public class DataSourceService {

	private final Optional<DataSourceRepository> repository;

	private final JpaSourceWriteRepository writes;

	private final TrinoProperties connections;

	private final SourceActivityService history;

	private final Optional<SourceFolderRepository> folders;

	private final Optional<SourceFileRepository> files;

	public DataSourceService(Optional<DataSourceRepository> repository, TrinoProperties connections,
			Optional<SourceFileRepository> files, SourceActivityService history,
			Optional<SourceFolderRepository> folders, JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.folders = folders;
		this.history = history;
		this.files = files;
		this.repository = repository;
		this.connections = connections;
	}

	private DataSourceRepository sources() {
		return this.repository.orElseThrow(() -> new BusinessException(503, "SOURCES_UNAVAILABLE", "数据源存储不可用"));
	}

	private OntDataSource requireOwnedSource(AuthenticatedIdentity actor, String id) {
		return sources().findByIdAndIssuerAndSubject(UuidIdentifier.normalize(id), actor.issuer(), actor.subject())
			.orElseThrow(() -> new BusinessException(404, "SOURCE_MISSING", "数据源不存在"));
	}

	/** 获取最新详情，始终限定在负责人范围。 */
	@Transactional(readOnly = true)
	public DataSourceDTO detail(AuthenticatedIdentity actor, String id) {
		return view(requireOwnedSource(actor, id));
	}

	/**
	 * 在本人数据范围内搜索。
	 * @param actor 负责人
	 * @param term 搜索关键字
	 * @param databaseOnly 是否仅查询数据库来源
	 * @param page 页码，从一开始
	 * @param size 每页条数
	 * @return 已补全旧目录信息的数据源分页
	 */
	@Transactional(readOnly = true)
	public AccessPage<DataSourceDTO> list(AuthenticatedIdentity actor, String term, boolean databaseOnly, int page,
			int size) {

		io.ontoaxis.core.pagination.PageRequest.validateSearch(term, page, size);
		Page<OntDataSource> result = sources().search(actor.issuer(), actor.subject(), term.strip(), databaseOnly,
				PageRequest.of(page - 1, size));
		return new AccessPage<>(result.map(this::view).getContent(), result.getTotalElements());
	}

	/** 为旧记录补充原配置中的可公开地址，不返回凭据。 */
	private DataSourceDTO view(OntDataSource source) {
		var binding = source.connection();
		if (binding.connector() != null)
			return source.view(binding.connector(), binding.address());
		var legacy = connections.catalogs().get(binding.catalog());
		return source.view(legacy == null ? "" : legacy.connector(), legacy == null ? "" : legacy.address());
	}

	/**
	 * 保存已部署且测试成功的目录，远程请求在事务外完成。
	 * @param actor 负责人
	 * @param name 名称
	 * @param catalog 服务端生成的目录绑定
	 * @param purpose 业务用途
	 * @return 数据源摘要
	 */
	@Transactional
	public DataSourceDTO create(AuthenticatedIdentity actor, String name, CatalogDTO catalog, String purpose) {
		return changed(actor, true, new OntDataSource(actor, name, catalog, purpose), "创建数据源", "登记数据库连接");
	}

	private DataSourceDTO changed(AuthenticatedIdentity actor, boolean creating, OntDataSource source, String action,
			String detail) {
		var result = view(writes.save(sources(), actor, source, creating));
		history.change(actor, result, action, detail);
		return result;
	}

	/**
	 * 发起远程连接前先验证归属、版本和类型。静态目录只可迁移到独立目录。
	 * @param actor 当前身份
	 * @param id 数据源标识
	 * @param version 打开编辑页时的版本
	 * @param connector 本次请求的连接器
	 * @return 变更前的目录绑定
	 */
	@Transactional(readOnly = true)
	public CatalogDTO editableCatalog(AuthenticatedIdentity actor, String id, long version, String connector) {
		var source = requireOwnedSource(actor, id);
		source.checkVersion(version);
		if (source.isResource() || !view(source).connector().equals(connector))
			throw new BusinessException(400, "CONNECTOR_CHANGED", "不能更换数据源类型");
		return source.connection();
	}

	/**
	 * 远程验证后重新检查版本并原子更新连接与基本信息。
	 * @param actor 当前身份
	 * @param id 数据源标识
	 * @param name 名称
	 * @param purpose 用途
	 * @param version 预期版本
	 * @param replacement 已通过验证的新目录，空值保留原绑定
	 * @return 提交的数据源摘要
	 */
	@Transactional
	public DataSourceDTO update(AuthenticatedIdentity actor, String id, String name, String purpose, long version,
			CatalogDTO replacement) {
		var source = requireOwnedSource(actor, id);
		source.checkVersion(version);
		if (replacement != null) {
			if (source.isResource())
				throw invalidType();
			source.bind(replacement);
		}
		var previous = view(source);
		source.update(actor, name, purpose);
		var changes = new java.util.ArrayList<String>();
		if (!previous.name().equals(name))
			changes.add("数据源名称");
		if (!previous.purpose().equals(purpose))
			changes.add("用途");
		if (replacement != null)
			changes.add("连接配置及目录");
		return changed(actor, false, source, "修改数据源", changes.isEmpty() ? "保存基础信息" : "更新" + String.join("、", changes));
	}

	/** 旧目录重新启用前检查部署配置。 */
	@Transactional
	public DataSourceDTO switchEnabled(AuthenticatedIdentity actor, String id, boolean enabled, long version) {
		var source = requireOwnedSource(actor, id);
		source.checkVersion(version);
		if (enabled && source.connection().connector() == null)
			this.connections.require(source.connection().catalog());
		source.switchEnabled(actor, enabled);
		return changed(actor, false, source, enabled ? "启用数据源" : "停用数据源", enabled ? "恢复来源访问" : "停止来源访问");
	}

	private BusinessException invalidType() {
		return new BusinessException(400, "INVALID_SOURCE_TYPE", "数据源类型不匹配");
	}

	/** 测试已保存的非数据库来源前后，检查归属、可用性和版本。 */
	@Transactional(readOnly = true)
	public ResourceBindingDTO resource(AuthenticatedIdentity actor, String id, Long version) {
		var entity = requireOwnedSource(actor, id);
		if (!entity.isResource())
			throw invalidType();
		var row = view(entity);
		if (version != null)
			entity.checkVersion(version);
		else if (!row.enabled())
			throw new BusinessException(409, "SOURCE_DISABLED", "数据源已停用");
		return entity.resourceBinding();
	}

	/** 探测通过后才在短事务内保存来源，编辑时重复核对版本和类型。 */
	@Transactional
	public DataSourceDTO saveResource(AuthenticatedIdentity actor, String name, String purpose,
			ResourceBindingDTO binding) {
		boolean creating = binding.version() == null;
		var entity = creating ? new OntDataSource(binding.id(), actor, name, purpose)
				: requireOwnedSource(actor, binding.id());
		if (!creating) {
			entity.checkVersion(binding.version());
			if (!entity.isResource() || !entity.connection().connector().equals(binding.connector()))
				throw invalidType();
		}
		var document = "document".equals(binding.connector())
				? bindDocument(actor, entity, UuidIdentifier.normalize(binding.target())) : null;
		entity.bindResource(binding, document);
		if (!creating)
			entity.update(actor, name, purpose);
		var saved = changed(actor, creating, entity, creating ? "创建数据源" : "修改数据源", creating ? "登记来源配置" : "更新来源配置及基础信息");
		if (creating && document != null && document.view().folderId() != null) {
			folders.orElseThrow(() -> new BusinessException(503, "FOLDERS_UNAVAILABLE", "文件目录不可用"))
				.findByIdAndIssuerAndSubject(document.view().folderId(), actor.issuer(), actor.subject())
				.ifPresent(folder -> folder.bindPendingDocument(actor, saved.id(), saved.name()));
		}
		return saved;
	}

	/** 与移动和删除使用相同的原件锁顺序，替换不影响其他数据源的引用。 */
	private OntSourceFile bindDocument(AuthenticatedIdentity actor, OntDataSource source, String target) {
		String previous = source.documentId();
		var ids = previous.isEmpty() || previous.equals(target) ? List.of(target) : List.of(previous, target);
		var locked = files.orElseThrow(() -> new BusinessException(503, "FILES_UNAVAILABLE", "文件记录不可用"))
			.lockFiles(actor.issuer(), actor.subject(), ids);
		if (locked.size() != ids.size())
			throw new BusinessException(404, "FILE_NOT_FOUND", "文件不存在");
		var next = locked.stream().filter(f -> f.getId().equals(target)).findFirst().orElseThrow();
		next.markReferenced(actor, true);
		if (ids.size() == 2 && !sources().existsByDocument_IdAndIdNot(previous, source.getId())) {
			locked.stream()
				.filter(f -> f.getId().equals(previous))
				.findFirst()
				.orElseThrow()
				.markReferenced(actor, false);
		}
		return next;
	}

	/** 获取当前身份可查询的目录。 */
	@Transactional(readOnly = true)
	public CatalogDTO activeCatalog(AuthenticatedIdentity actor, String id) {
		var entity = requireOwnedSource(actor, id);
		if (entity.isResource())
			throw invalidType();
		var source = view(entity);
		if (!source.enabled())
			throw new BusinessException(409, "SOURCE_DISABLED", "数据源已停用");
		if (entity.connection().connector() == null)
			this.connections.require(source.catalog());
		return entity.connection();
	}

}
