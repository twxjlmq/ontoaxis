package io.ontoaxis.web.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.UUID;

/**
 * 受控文件卷中的隔离区。目录由部署方预建且只允许本服务写入。 不接收原始路径；存储成功不代表内容已审核或可供下载。
 */
public final class QuarantineStore {

	private final Path root;

	/** 只接受已存在的独立目录，拒绝符号链接及文件系统根路径。 */
	public QuarantineStore(Path directory) throws IOException {
		Path absolute = directory.toAbsolutePath().normalize();
		if (absolute.getParent() == null || !Files.isDirectory(absolute, LinkOption.NOFOLLOW_LINKS)
				|| !absolute.equals(absolute.toRealPath()))
			throw new IOException("文件隔离目录无效");
		this.root = absolute;
	}

	/** 文件拥有模块持久化的最小校验信息，不含真实路径。 */
	public record Receipt(UUID key, long size, String sha256) {
	}

	/**
	 * 仅在调用方已预留配额后写入。调用方拥有输入流并设置读取超时。
	 * @param source 有超时限制的输入流
	 * @param reservedBytes 单文件上限及剩余配额的较小值
	 * @param budget 处理时间上限，在分块之间检查
	 * @return 未绑定的原件凭据
	 */
	public Receipt stage(InputStream source, long reservedBytes, Duration budget) throws IOException {
		return stage(UUID.randomUUID(), source, reservedBytes, budget);
	}

	/** 业务模块先持久化随机存储键，避免写入中断后丢失隔离文件位置。 */
	public Receipt stage(UUID key, InputStream source, long reservedBytes, Duration budget) throws IOException {
		if (reservedBytes <= 0 || budget.isZero() || budget.isNegative())
			throw new IllegalArgumentException("文件额度或时限无效");
		long limit = budget.toNanos();
		long start = System.nanoTime();
		MessageDigest digest = digest();

		Path target = resolveStoragePath(key);
		var output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
		try (output) {
			long size = 0;
			byte[] block = new byte[32768];
			while (true) {
				int count = source.read(block);
				if (System.nanoTime() - start >= limit)
					throw new IOException("文件写入超时");
				if (count < 0)
					break;
				if (count == 0 || count > reservedBytes - size)
					throw new IOException("文件超出额度或读取异常");
				output.write(block, 0, count);
				digest.update(block, 0, count);
				size += count;
			}
			if (size == 0)
				throw new IOException("不能存储空文件");
			return new Receipt(key, size, HexFormat.of().formatHex(digest.digest()));
		}
		catch (IOException | RuntimeException failure) {
			try {
				discard(key);
			}
			catch (IOException cleanup) {
				failure.addSuppressed(cleanup);
			}
			throw failure;
		}
	}

	/** 在进入业务内容校验前核对存储身份、字节数和摘要。 */
	public boolean verify(Receipt receipt) throws IOException {
		Path target = resolveStoragePath(receipt.key());
		if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS))
			return false;
		var digest = digest();
		try (var input = Files.newInputStream(target, LinkOption.NOFOLLOW_LINKS)) {
			byte[] block = new byte[32768];
			long size = 0;
			int count;
			while ((count = input.read(block)) != -1) {
				if (count > receipt.size() - size)
					return false;
				digest.update(block, 0, count);
				size += count;
			}
			return size == receipt.size() && HexFormat.of().formatHex(digest.digest()).equals(receipt.sha256());
		}
	}

	/** 打开已经完成权限核验的原件，调用者负责关闭。 */
	public InputStream open(UUID key) throws IOException {
		return Files.newInputStream(resolveStoragePath(key), LinkOption.NOFOLLOW_LINKS);
	}

	/** 仅删除由拥有模块明确释放的隔离文件，支持中断后重试。 */
	public void discard(UUID key) throws IOException {
		Path target = resolveStoragePath(key);
		if (!Files.notExists(target, LinkOption.NOFOLLOW_LINKS)
				&& !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS))
			throw new IOException("隔离文件类型不匹配");
		Files.deleteIfExists(target);
	}

	private Path resolveStoragePath(UUID key) throws IOException {
		if (!this.root.equals(this.root.toRealPath()) || Files.isSymbolicLink(this.root))
			throw new IOException("隔离目录已发生变化");
		return this.root.resolve(key.toString());
	}

	private static MessageDigest digest() {
		try {
			return MessageDigest.getInstance("SHA-256");
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException(exception);
		}
	}

}
