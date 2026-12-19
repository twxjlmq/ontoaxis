package io.ontoaxis.dataconnection.service.impl;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.config.SourceFilePolicy;
import io.ontoaxis.dataconnection.dto.SourceFileDTO;
import io.ontoaxis.dataconnection.dto.SourceFileVersionDTO;
import io.ontoaxis.web.storage.QuarantineStore;

import io.ontoaxis.core.util.SafeLogger;
import org.springframework.stereotype.Service;

/**
 * 组织原件存储、校验及失败补偿，独立事务由元数据服务提供。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class SourceFileService {

	private static final SafeLogger logger = SafeLogger.getLogger(SourceFileService.class);

	private final SourceFilePolicy policy;

	private final SourceFileMetadataService metadata;

	public SourceFileService(SourceFilePolicy policy, SourceFileMetadataService metadata) {
		this.policy = policy;
		this.metadata = metadata;
	}

	/** 先预留再流式写入，失败仅清理未绑定的本次上传。 */
	public SourceFileDTO upload(AuthenticatedIdentity actor, String name, String folderId, long bytes,
			InputStream content) {
		return upload(actor, name, folderId, bytes, content, null, null);
	}

	/** 文档来源未选目录时，随配额预留自动分配目录。普通文件上传沿用原目录语义。 */
	public SourceFileDTO upload(AuthenticatedIdentity actor, String name, String folderId, long bytes,
			InputStream content, String documentSourceId, String documentSourceName) {
		var store = this.policy.store();
		var reservation = this.metadata.reserve(actor, name, folderId, bytes, documentSourceId, documentSourceName);
		try {
			var receipt = store.stage(reservation.key(), content, bytes, Duration.ofMinutes(3));
			if (receipt.size() != bytes)
				throw new BusinessException(400, "INCOMPLETE_UPLOAD", "文件传输不完整");
			if (!store.verify(receipt))
				throw new BusinessException(422, "INVALID_CONTENT", "原件内容校验失败");
			try (var input = store.open(receipt.key())) {
				if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".csv"))
					CsvContentValidator.validate(input);
				else if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf"))
					validatePdf(input, bytes);
				else
					validateText(input);
			}
			return this.metadata.complete(actor, reservation.id(), receipt);
		}
		catch (IOException | RuntimeException failure) {
			try {
				discard(actor, reservation.id(), reservation.version(), true, store);
			}
			catch (RuntimeException cleanup) {
				logger.warn("隔离文件清理待重试，文件标识={}", reservation.id());
			}
			if (failure instanceof BusinessException business)
				throw business;
			throw unavailable();
		}
	}

	/**
	 * 上传阶段只验证格式边界。原件下载保持附件语义，不在服务端执行文档脚本。
	 * @param input 已核对摘要的隔离文件流
	 * @param bytes 已校验的原件长度
	 * @throws IOException 读取原件失败
	 */
	private static void validatePdf(InputStream input, long bytes) throws IOException {
		var encoding = java.nio.charset.StandardCharsets.ISO_8859_1;
		if (bytes >= 16 && new String(input.readNBytes(8), encoding).matches("%PDF-(1\\.[0-7]|2\\.0)")) {
			input.skipNBytes(Math.max(0, bytes - 8 - 1024));
			if (new String(input.readNBytes(1024), encoding).stripTrailing().endsWith("%%EOF"))
				return;
		}
		logger.warn("PDF 原件格式校验未通过 bytes={} code=INVALID_PDF", bytes);
		throw new BusinessException(422, "INVALID_PDF", "请选择完整的 PDF 原件");
	}

	/** 纯文本和 Markdown 只校验 UTF-8 内容，不在页面渲染原文。 */
	private static void validateText(InputStream input) throws IOException {
		var reader = new java.io.InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8.newDecoder());
		var buffer = new char[8192];
		boolean content = false;
		try {
			for (int n; (n = reader.read(buffer)) != -1;) {
				for (int i = 0; i < n; i++) {
					char ch = buffer[i];
					if (ch == '\ufeff' || Character.isWhitespace(ch))
						continue;
					if (Character.isISOControl(ch))
						throw new BusinessException(422, "INVALID_TEXT", "请选择纯文本文件");
					content = true;
				}
			}
		}
		catch (java.nio.charset.CharacterCodingException e) {
			throw new BusinessException(422, "INVALID_ENCODING", "文档须使用 UTF-8 编码");
		}
		if (!content)
			throw new BusinessException(422, "EMPTY_DOCUMENT", "文档内容为空");
	}

	/** 每次读取前重新检查所有者及摘要，调用方负责关闭流。 */
	public InputStream download(AuthenticatedIdentity actor, String id) {
		var receipt = this.metadata.receipt(actor, id);
		var store = this.policy.store();
		try {
			if (!store.verify(receipt))
				throw new BusinessException(409, "INTEGRITY_FAILED", "文件缺失或内容校验失败");
			return store.open(receipt.key());
		}
		catch (IOException ex) {
			throw unavailable();
		}
	}

	/** 已绑定文件拒绝删除。 */
	public void delete(AuthenticatedIdentity actor, String id, long version) {
		discard(actor, id, version, false, this.policy.store());
	}

	/** 批量删除先在数据库中统一校验并标记，外部清理失败可从待清理状态重试。 */
	public void deleteBatch(AuthenticatedIdentity actor, List<SourceFileVersionDTO> items) {
		var store = this.policy.store();
		var keys = this.metadata.releaseBatch(actor, items);
		for (var entry : keys.entrySet())
			clean(actor, entry.getKey(), entry.getValue(), store, false);
	}

	private void discard(AuthenticatedIdentity actor, String id, long version, boolean aborted, QuarantineStore store) {
		var key = this.metadata.release(actor, id, version, aborted);
		clean(actor, id, key, store, aborted);
	}

	private void clean(AuthenticatedIdentity actor, String id, UUID key, QuarantineStore store, boolean aborted) {
		try {
			store.discard(key);
		}
		catch (IOException ex) {
			throw unavailable();
		}
		this.metadata.removed(actor, id, aborted);
	}

	private BusinessException unavailable() {
		return new BusinessException(503, "FILE_STORAGE_UNAVAILABLE", "文件读写失败，请检查存储卷");
	}

}
