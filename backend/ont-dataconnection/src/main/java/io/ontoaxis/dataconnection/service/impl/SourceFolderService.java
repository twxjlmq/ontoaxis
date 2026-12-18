package io.ontoaxis.dataconnection.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.SourceFolderDTO;
import io.ontoaxis.dataconnection.entity.OntSourceFolder;
import io.ontoaxis.dataconnection.repository.DataSourceRepository;
import io.ontoaxis.dataconnection.repository.SourceFileRepository;
import io.ontoaxis.dataconnection.repository.SourceFolderRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 组织当前用户的目录层级，根目录使用空标识。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceFolderService {

	private static final int MAX_FOLDERS = 500;

	private static final int MAX_DEPTH = 8;

	private final JpaSourceWriteRepository writes;

	private final Optional<SourceFolderRepository> folders;

	private final Optional<SourceFileRepository> files;

	private final Optional<DataSourceRepository> sources;

	public SourceFolderService(Optional<SourceFolderRepository> folders, Optional<SourceFileRepository> files,
			Optional<DataSourceRepository> sources, JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.sources = sources;
		this.folders = folders;
		this.files = files;
	}

	private SourceFolderRepository repository() {
		return this.folders.orElseThrow(() -> new BusinessException(503, "FOLDERS_UNAVAILABLE", "文件目录不可用"));
	}

	private BusinessException missing() {
		return new BusinessException(404, "FOLDER_NOT_FOUND", "目录不存在，请刷新");
	}

	/**
	 * @return 当前用户的全部目录，单个用户最多 500 个
	 */
	@Transactional(readOnly = true)
	public List<SourceFolderDTO> list(AuthenticatedIdentity actor) {
		return repository().findByIssuerAndSubjectOrderByNameAscIdAsc(actor.issuer(), actor.subject())
			.stream()
			.map(OntSourceFolder::view)
			.toList();
	}

	/** 新建目录时在同一事务核对父级、容量及同级名称。 */
	@Transactional
	public SourceFolderDTO create(AuthenticatedIdentity actor, String parentId, String name) {
		return insertFolder(actor, lockTree(actor), parentId, name).view();
	}

	/** 在上传预留事务中分配默认目录。编辑已登记来源时只信任本人来源的实际名称。 */
	String documentFolder(AuthenticatedIdentity actor, String sourceId, String sourceName) {
		String id = normalize(sourceId);
		String name = sourceName == null ? "" : sourceName.strip();
		if (id != null) {
			var source = sources.orElseThrow(() -> new BusinessException(503, "SOURCES_UNAVAILABLE", "数据源存储不可用"))
				.findByIdAndIssuerAndSubject(id, actor.issuer(), actor.subject())
				.orElseThrow(() -> new BusinessException(404, "SOURCE_MISSING", "数据源不存在"));
			if (!"document".equals(source.connection().connector()))
				throw new BusinessException(400, "INVALID_SOURCE_TYPE", "仅文档来源可使用默认上传目录");
			name = source.documentSourceName();
		}
		if (name.isEmpty())
			throw new BusinessException(400, "SOURCE_NAME_REQUIRED", "请先填写数据源名称或选择上传目录");
		var tree = lockTree(actor);
		OntSourceFolder target = null;
		for (var folder : tree.values()) {
			if (folder.belongsToDocument(id))
				return folder.getId();
			if (folder.view().parentId() == null && name.equals(folder.view().name()))
				target = folder;
		}
		if (target == null)
			target = insertFolder(actor, tree, null, name);
		target.useForDocument(actor, id);
		return target.getId();
	}

	private OntSourceFolder insertFolder(AuthenticatedIdentity actor, Map<String, OntSourceFolder> tree,
			String parentId, String name) {
		if (tree.size() >= MAX_FOLDERS)
			throw new BusinessException(409, "FOLDER_LIMIT", "个人目录不能超过 500 个");
		var folder = new OntSourceFolder(actor, normalize(parentId), name);
		validate(tree, folder.view());
		RecordAuditUtils.created(folder, actor);
		return writes.save(repository(), actor, folder, true);
	}

	/** 改名和移动按同一个目录版本提交。 */
	@Transactional
	public SourceFolderDTO update(AuthenticatedIdentity actor, String id, long version, String parentId, String name) {
		var tree = lockTree(actor);
		var folder = require(tree, id, version);
		var previous = folder.view();
		String parent = normalize(parentId);
		if (Objects.equals(parent, previous.parentId()) && Objects.equals(name, previous.name()))
			return previous;
		folder.update(parent, name);
		validate(tree, folder.view());
		RecordAuditUtils.updated(folder, actor);
		return writes.save(repository(), actor, folder, false).view();
	}

	/** 仅允许删除空目录，外键阻止并发上传或移动产生孤立文件。 */
	@Transactional
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		var tree = lockTree(actor);
		var folder = require(tree, id, version);
		if (tree.values().stream().anyMatch(node -> folder.getId().equals(node.view().parentId()))
				|| this.files.orElseThrow(() -> new BusinessException(503, "FILES_UNAVAILABLE", "文件记录不可用"))
					.existsByFolderId(folder.getId()))
			throw new BusinessException(409, "FOLDER_NOT_EMPTY", "请先移走目录中的文件和子目录");
		writes.delete(repository(), actor, folder);
	}

	private String normalize(String id) {
		return id == null ? null : UuidIdentifier.normalize(id);
	}

	private Map<String, OntSourceFolder> lockTree(AuthenticatedIdentity actor) {
		var repo = repository();
		repo.lockTree(actor.issuer(), actor.subject());
		var tree = new HashMap<String, OntSourceFolder>();
		for (var node : repo.findByIssuerAndSubjectOrderByNameAscIdAsc(actor.issuer(), actor.subject()))
			tree.put(node.getId(), node);
		return tree;
	}

	private OntSourceFolder require(Map<String, OntSourceFolder> tree, String id, long version) {
		var folder = tree.get(UuidIdentifier.normalize(id));
		if (folder == null)
			throw missing();
		if (folder.view().version() != version)
			throw new BusinessException(409, "FOLDER_CHANGED", "目录已变化，请刷新");
		return folder;
	}

	/** 校验变更后的整棵树，移动父级时也检查其最深子目录。 */
	private void validate(Map<String, OntSourceFolder> tree, SourceFolderDTO target) {
		String name = target.name();
		if (name == null || name.isBlank() || name.length() > 80 || !name.equals(name.strip()) || name.startsWith(".")
				|| name.matches("(?s).*[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}].*"))
			throw new BusinessException(400, "INVALID_FOLDER_NAME", "目录名须为 1 至 80 个字符，不能以点开头或包含路径符号");
		if (target.parentId() != null && !tree.containsKey(target.parentId()))
			throw missing();
		var parents = new HashMap<String, String>();
		for (var entity : tree.values()) {
			var node = entity.view();
			if (!node.id().equals(target.id()) && Objects.equals(node.parentId(), target.parentId())
					&& node.name().equals(name))
				throw new BusinessException(409, "DUPLICATE_FOLDER", "当前目录下已有同名目录");
			parents.put(node.id(), node.parentId());
		}
		parents.put(target.id(), target.parentId());
		for (String id : parents.keySet()) {
			int depth = 1;
			for (String parent = parents.get(id); parent != null; parent = parents.get(parent)) {
				if (parent.equals(id))
					throw new BusinessException(409, "FOLDER_CYCLE", "不能将目录移入自身或其子目录");
				if (++depth > MAX_DEPTH)
					throw new BusinessException(409, "FOLDER_DEPTH", "目录不能超过 8 层");
			}
		}
	}

}
