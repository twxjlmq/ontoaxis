package io.ontoaxis.core.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.util.SafeLogger;

/**
 * 使用 AES-GCM 将凭据绑定到所属记录、用途及目标地址。兼容既有数据源的密文格式。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public final class CredentialCipher {

	private final SafeLogger log;

	private final Path localFile;

	private final String configuredKey;

	private final SecureRandom random = new SecureRandom();

	private SecretKeySpec key;

	/**
	 * @param configuredKey 部署提供的 Base64 编码 256 位密钥
	 * @param localFile 本机开发的密钥文件，禁止自动创建时传空
	 * @param owner 调用方的日志分类
	 */
	public CredentialCipher(String configuredKey, Path localFile, Class<?> owner) {
		this.configuredKey = configuredKey;
		this.localFile = localFile;
		this.log = SafeLogger.getLogger(owner);
	}

	/** 使用随机初始向量加密，返回包含初始向量、密文和认证标签的 Base64 字符串。 */
	public String encrypt(String id, String purpose, String address, String plaintext) {
		try {
			byte[] iv = new byte[12];
			random.nextBytes(iv);
			var cipher = cipher(Cipher.ENCRYPT_MODE, iv, id, purpose, address);
			var data = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
			byte[] sealed = Arrays.copyOf(iv, iv.length + data.length);
			System.arraycopy(data, 0, sealed, iv.length, data.length);
			return Base64.getEncoder().encodeToString(sealed);
		}
		catch (GeneralSecurityException | IOException | IllegalArgumentException ex) {
			throw unavailable("encrypt", ex);
		}
	}

	/** 仅当记录、用途和地址均匹配时恢复原始凭据。 */
	public String decrypt(String id, String purpose, String address, String encrypted) {
		try {
			var bytes = Base64.getDecoder().decode(encrypted);
			if (bytes.length < 28)
				throw unavailable("decrypt", "INVALID_CIPHERTEXT");
			var cipher = cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(bytes, 12), id, purpose, address);
			return new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8);
		}
		catch (GeneralSecurityException | IOException | IllegalArgumentException ex) {
			throw unavailable("decrypt", ex);
		}
	}

	/** 将记录、用途和目标绑定到认证标签，防止密文在记录间被替换。 */
	private Cipher cipher(int mode, byte[] iv, String id, String purpose, String address)
			throws GeneralSecurityException, IOException {
		Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
		SecretKeySpec credentialKey = loadCredentialKey(mode == Cipher.ENCRYPT_MODE);
		cipher.init(mode, credentialKey, new GCMParameterSpec(128, iv));
		cipher.updateAAD((id + "|" + purpose + "|" + address).getBytes(StandardCharsets.UTF_8));
		return cipher;
	}

	/** 仅本机开发允许首次加密时生成持久化密钥，解密失败不覆盖旧密钥。 */
	private synchronized SecretKeySpec loadCredentialKey(boolean create) throws IOException {
		if (key != null)
			return key;
		byte[] bytes;
		if (!configuredKey.isBlank())
			bytes = Base64.getDecoder().decode(configuredKey);
		else {
			if (localFile == null)
				throw unavailable("key", "KEY_NOT_CONFIGURED");
			Path file = localFile;
			if (create && Files.notExists(file)) {
				Files.createDirectories(file.getParent());
				var secret = new byte[32];
				random.nextBytes(secret);
				if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
					Files.createFile(file,
							PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
					Files.write(file, secret, StandardOpenOption.WRITE);
				}
				else
					Files.write(file, secret, StandardOpenOption.CREATE_NEW);
			}
			if (Files.size(file) != 32)
				throw unavailable("key", "INVALID_LOCAL_KEY_SIZE");
			bytes = Files.readAllBytes(file);
		}
		if (bytes.length != 32)
			throw unavailable("key", "INVALID_KEY_SIZE");
		key = new SecretKeySpec(bytes, "AES");
		return key;
	}

	/**
	 * @param stage 失败阶段
	 * @param reason 受控错误分类
	 * @return 保留内部原因且对外隐藏密钥的错误
	 */
	private BusinessException unavailable(String stage, Object reason) {
		var failure = new BusinessException(503, "SOURCE_KEY_UNAVAILABLE", "无法使用集成凭据密钥");
		log.error("集成凭据不可用 stage={} code=SOURCE_KEY_UNAVAILABLE reason={} configuredKey={}", stage,
				reason instanceof Throwable e ? e.getClass().getSimpleName() : reason, !configuredKey.isBlank(),
				failure);
		return failure;
	}

}
