package io.ontoaxis.dataconnection.integration;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.security.permission.RequiresPermission;
import io.ontoaxis.dataconnection.service.impl.SourceFileService;
import org.springframework.stereotype.Component;

/**
 * 文档来源读取入口，复用文件查看权限和原件完整性校验。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class SourceDocumentReader {

	private final SourceFileService files;

	public SourceDocumentReader(SourceFileService files) {
		this.files = files;
	}

	/** 核验本人原件可读性，不对数据源调用方提供下载能力。 */
	@RequiresPermission(value = "dataconnection:file:read", label = "查看接入文件")
	public void verify(AuthenticatedIdentity actor, String target) {
		try (var stream = files.download(actor, target)) {
			if (stream.read() == -1)
				throw new BusinessException(422, "EMPTY_DOCUMENT", "文档为空");
		}
		catch (java.io.IOException e) {
			throw new BusinessException(503, "FILE_UNAVAILABLE", "无法读取原件", e);
		}
	}

}
