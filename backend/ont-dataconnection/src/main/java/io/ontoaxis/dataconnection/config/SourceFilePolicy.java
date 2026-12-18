package io.ontoaxis.dataconnection.config;

import java.io.IOException;
import java.nio.file.Path;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.web.storage.QuarantineStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 仅使用管理员指定的持久卷，不回落至临时目录。 */
@Component
public class SourceFilePolicy {

	private final String root;

	private final long max;

	private final long quota;

	public SourceFilePolicy(@Value("${ontoaxis.files.root:}") String root,
			@Value("${ontoaxis.files.max-bytes:0}") long max, @Value("${ontoaxis.files.quota-bytes:0}") long quota) {
		this.root = root;
		this.max = max;
		this.quota = quota;
	}

	public long limit() {
		return Math.min(this.max, this.quota);
	}

	public long quota() {
		return this.quota;
	}

	/** 校验卷和配额，配置缺失时禁用文件操作。 */
	public QuarantineStore store() {
		if (!this.root.isBlank() && limit() > 0) {
			try {
				Path path = Path.of(this.root);
				if (path.isAbsolute() && java.nio.file.Files.isWritable(path) && java.nio.file.Files.isReadable(path))
					return new QuarantineStore(path);
			}
			catch (IOException | IllegalArgumentException ignored) {
				// 响应不暴露主机路径。
			}
		}
		throw new BusinessException(503, "FILES_DISABLED", "请检查接入文件存储目录和配额配置");
	}

	public boolean available() {
		try {
			store();
			return true;
		}
		catch (BusinessException ex) {
			return false;
		}
	}

}
