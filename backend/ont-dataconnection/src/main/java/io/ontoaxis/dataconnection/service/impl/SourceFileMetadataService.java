package io.ontoaxis.dataconnection.service.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import io.ontoaxis.core.audit.RecordAuditUtils;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.pagination.AccessPage;
import io.ontoaxis.core.repository.ResourceLockOperations;
import io.ontoaxis.core.repository.UuidIdentifier;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.config.SourceFilePolicy;
import io.ontoaxis.dataconnection.dto.SourceFileDTO;
import io.ontoaxis.dataconnection.dto.SourceFileReservationDTO;
import io.ontoaxis.dataconnection.dto.SourceFileVersionDTO;
import io.ontoaxis.dataconnection.entity.OntSourceFile;
import io.ontoaxis.dataconnection.repository.SourceFileRepository;
import io.ontoaxis.dataconnection.repository.SourceFolderRepository;
import io.ontoaxis.dataconnection.repository.impl.JpaSourceWriteRepository;
import io.ontoaxis.web.storage.QuarantineStore.Receipt;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 仅管理数据库内的短事务，文件读写不持有业务行锁。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceFileMetadataService {

	private final JpaSourceWriteRepository writes;

	private final Optional<SourceFileRepository> repository;

	private final SourceFilePolicy policy;

	private final Optional<SourceFolderRepository> folders;

	private final ResourceLockOperations locks;

	private final SourceFolderService directory;

	public SourceFileMetadataService(Optional<SourceFileRepository> repository, SourceFilePolicy policy,
			ResourceLockOperations locks, Optional<SourceFolderRepository> folders, SourceFolderService directory,
			JpaSourceWriteRepository writes) {
		this.writes = writes;
		this.directory = directory;
		this.folders = folders;
		this.repository = repository;
		this.policy = policy;
		this.locks = locks;
	}

	private SourceFileRepository files() {
		return this.repository.orElseThrow(() -> new BusinessException(503, "FILES_UNAVAILABLE", "文件记录不可用"));
	}

	private BusinessException missing() {
		return new BusinessException(404, "FILE_NOT_FOUND", "文件不存在");
	}

	private OntSourceFile lock(AuthenticatedIdentity actor, String id) {
		return files()
			.findForUpdateByIdAndIssuerAndSubject(UuidIdentifier.normalize(id), actor.issuer(), actor.subject())
			.orElseThrow(this::missing);
	}

	/** 按当前身份过滤后分页。 */
	@Transactional(readOnly = true)
	public AccessPage<SourceFileDTO> list(AuthenticatedIdentity actor, String query, String folderId,
			boolean allFolders, boolean pdfOnly, int page, int size) {
		var data = files().search(actor.issuer(), actor.subject(), query.strip(),
				allFolders ? null : folder(actor, folderId), allFolders, pdfOnly, PageRequest.of(page - 1, size));
		return new AccessPage<>(data.map(OntSourceFile::view).getContent(), data.getTotalElements());
	}

	/** 计算包含上传中与删除中原件的占用量。 */
	@Transactional(readOnly = true)
	public long occupied(AuthenticatedIdentity actor) {
		return files().occupied(actor.issuer(), actor.subject());
	}

	/** 在同一短事务中校验剩余额度并持久化占用。 */
	@Transactional
	public SourceFileReservationDTO reserve(AuthenticatedIdentity actor, String name, String folderId, long bytes,
			String documentSourceId, String documentSourceName) {
		validateName(name);
		boolean automatic = documentSourceId != null || documentSourceName != null;
		if (automatic && folderId != null)
			throw new BusinessException(400, "INVALID_FOLDER", "请选择一种上传位置");
		String target = automatic ? directory.documentFolder(actor, documentSourceId, documentSourceName)
				: folder(actor, folderId);
		if (bytes < 1 || bytes > this.policy.limit())
			throw new BusinessException(413, "FILE_TOO_LARGE", "文件大小不符合限制");
		this.locks.lockResource("file:quota");
		if (bytes > this.policy.quota() - files().occupied(actor.issuer(), actor.subject()))
			throw new BusinessException(409, "QUOTA_EXCEEDED", "个人存储空间不足");
		var upload = new OntSourceFile(actor, name, bytes, target);
		RecordAuditUtils.created(upload, actor);
		var file = files().saveAndFlush(upload);
		return new SourceFileReservationDTO(file.getId(), file.getStorageKey(), file.view().version());
	}

	/** 只有已完成内容校验的原件才能转为待绑定。 */
	@Transactional
	public SourceFileDTO complete(AuthenticatedIdentity actor, String id, Receipt receipt) {
		var file = lock(actor, id);
		file.complete(receipt);
		RecordAuditUtils.updated(file, actor);
		return writes.complete(files(), actor, file).view();
	}

	/** 下载时只允许读取当前用户的有效原件。 */
	@Transactional(readOnly = true)
	public Receipt receipt(AuthenticatedIdentity actor, String id) {
		return files().findByIdAndIssuerAndSubject(UuidIdentifier.normalize(id), actor.issuer(), actor.subject())
			.orElseThrow(this::missing)
			.receipt();
	}

	/** 先阻止新增引用，再执行存储释放。 */
	@Transactional
	public UUID release(AuthenticatedIdentity actor, String id, long version, boolean aborted) {
		var file = lock(actor, id);
		file.release(version, aborted);
		RecordAuditUtils.updated(file, actor);
		return file.getStorageKey();
	}

	/** 确认外部删除已完成。 */
	@Transactional
	public void removed(AuthenticatedIdentity actor, String id, boolean aborted) {
		var file = lock(actor, id);
		file.removed();
		if (aborted)
			RecordAuditUtils.updated(file, actor);
		else
			writes.saveFile(files(), actor, file, true);
	}

	private void validateName(String name) {
		if (name == null || name.length() > 180 || !name.equals(name.strip()) || name.startsWith(".")
				|| !name.toLowerCase(Locale.ROOT).matches(".+\\.(csv|txt|md|pdf)")
				|| name.matches("(?s).*[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}].*"))
			throw new BusinessException(400, "INVALID_FILENAME", "请选择名称合法的 CSV、TXT、Markdown 或 PDF 原件");
	}

	private String folder(AuthenticatedIdentity actor, String folderId) {
		if (folderId == null)
			return null;
		String id = UuidIdentifier.normalize(folderId);
		if (!this.folders.orElseThrow(() -> new BusinessException(503, "FOLDERS_UNAVAILABLE", "文件目录不可用"))
			.existsByIdAndIssuerAndSubject(id, actor.issuer(), actor.subject()))
			throw new BusinessException(404, "FOLDER_NOT_FOUND", "目录不存在，请刷新");
		return id;
	}

	/** 同时拒绝重复、已移除、无权访问或版本过期的批次。 */
	private Map<OntSourceFile, Long> selected(AuthenticatedIdentity actor, List<SourceFileVersionDTO> items) {
		if (items.isEmpty() || items.size() > 100)
			throw new BusinessException(400, "INVALID_SELECTION", "每次请选择 1 至 100 个文件");
		var versions = new LinkedHashMap<String, Long>();
		for (var item : items) {
			if (versions.put(UuidIdentifier.normalize(item.id()), item.version()) != null)
				throw new BusinessException(400, "DUPLICATE_FILE", "不能重复选择同一个文件");
		}
		var rows = files().lockFiles(actor.issuer(), actor.subject(), List.copyOf(versions.keySet()));
		if (rows.size() != items.size())
			throw missing();
		var selected = new LinkedHashMap<OntSourceFile, Long>();
		for (var row : rows)
			selected.put(row, versions.get(row.getId()));
		return selected;
	}

	/** 同步更新显示名称和版本，不改原件。 */
	@Transactional
	public void rename(AuthenticatedIdentity actor, String id, long version, String name) {
		validateName(name);
		var file = lock(actor, id);
		if (file.rename(version, name))
			writes.saveFile(files(), actor, file, false);
	}

	/** 同批文件全部移入当前用户的同一目录。 */
	@Transactional
	public void move(AuthenticatedIdentity actor, List<SourceFileVersionDTO> items, String folderId) {
		var target = folder(actor, folderId);
		selected(actor, items).forEach((file, version) -> {
			if (file.move(version, target))
				writes.saveFile(files(), actor, file, false);
		});
	}

	/** 任一原件不允许删除时整批回滚，不进行物理清理。 */
	@Transactional
	public Map<String, UUID> releaseBatch(AuthenticatedIdentity actor, List<SourceFileVersionDTO> items) {
		var keys = new LinkedHashMap<String, UUID>();
		selected(actor, items).forEach((file, version) -> {
			file.release(version, false);
			RecordAuditUtils.updated(file, actor);
			keys.put(file.getId(), file.getStorageKey());
		});
		return keys;
	}

}
