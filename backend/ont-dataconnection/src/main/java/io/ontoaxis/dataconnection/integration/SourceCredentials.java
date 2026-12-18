package io.ontoaxis.dataconnection.integration;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.regex.Pattern;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.CredentialCipher;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.config.TrinoProperties;
import io.ontoaxis.dataconnection.dto.CatalogDTO;
import io.ontoaxis.dataconnection.dto.DatabaseConnectionDTO;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 加密保存 Trino 和远程请求凭据，绑定来源身份和目标地址。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Component
public class SourceCredentials {

	private static final SafeLogger LOG = SafeLogger.getLogger(SourceCredentials.class);

	private final JsonMapper json = new JsonMapper();

	private final CredentialCipher cipher;

	/**
	 * @param properties 判断本机开发模式
	 * @param configuredKey 部署方提供的 Base64 编码 256 位密钥
	 */
	public SourceCredentials(TrinoProperties properties,
			@Value("${ontoaxis.trino.credential-key:}") String configuredKey) {
		this.cipher = new CredentialCipher(configuredKey, "127.0.0.1".equals(properties.coordinator().getHost())
				? Path.of(".local", "source-credentials.key") : null, SourceCredentials.class);
	}

	/**
	 * @param catalog 服务端生成的唯一标识
	 * @param address 受控源地址
	 * @param input 当次认证信息
	 * @return 仅包含密文的目录绑定
	 */
	public CatalogDTO seal(String catalog, String address, DatabaseConnectionDTO input) {
		String header = catalog + "_user=" + URLEncoder.encode(input.username(), StandardCharsets.UTF_8) + "," + catalog
				+ "_password=" + URLEncoder.encode(input.password(), StandardCharsets.UTF_8);
		if (header.length() > 7000)
			throw new BusinessException(400, "CREDENTIAL_SIZE", "账号或密码编码后过长");
		return new CatalogDTO(catalog, input.connector(), address,
				cipher.encrypt(catalog, input.connector(), address, header), input.parameters());
	}

	/**
	 * 客户端凭据模式只保留申请令牌的配置，飞书登录则加密保存轮换凭据。
	 * @param id 来源或授权草稿标识
	 * @param connector 来源类型
	 * @param address 绑定地址
	 * @param credentials 已校验的授权
	 * @return 加密后的授权，无需授权时为空
	 */
	public String sealRemote(String id, String connector, String address, RemoteAuthDTO credentials) {
		if (credentials == null || credentials.type() == RemoteAuthType.NONE)
			return null;
		return cipher.encrypt("remote:" + id + ":" + credentials.type(), connector, address,
				json.writeValueAsString(credentials));
	}

	/** 仅在原数据源、原类型和原目标上恢复授权。 */
	public RemoteAuthDTO openRemote(ResourceBindingDTO source) {
		if (source.authType() == RemoteAuthType.NONE)
			return null;
		String clear = cipher.decrypt("remote:" + source.id() + ":" + source.authType(), source.connector(),
				source.target(), source.encryptedAuth());
		try {
			var credentials = json.readValue(clear, RemoteAuthDTO.class);
			if (credentials.type() != source.authType())
				throw unavailable("remoteAuth", "TYPE_MISMATCH");
			return credentials;
		}
		catch (tools.jackson.core.JacksonException e) {
			throw unavailable("remoteAuth", e);
		}
	}

	/**
	 * @param catalog 授权通过的目录
	 * @return 仅供协调器请求使用的凭据头
	 */
	public String open(CatalogDTO catalog) {
		return cipher.decrypt(catalog.catalog(), catalog.connector(), catalog.address(),
				catalog.encryptedCredentials());
	}

	/**
	 * @param catalog 已通过编辑权限和归属校验的动态目录
	 * @return 编辑表单使用的账号名，不解码密码字段
	 */
	public String username(CatalogDTO catalog) {
		return URLDecoder.decode(encodedAccount(catalog)[0], StandardCharsets.UTF_8);
	}

	/** 先按服务端写入的凭据名拆分，再按需解码，避免账号中的逗号、加号等字符干扰分隔。 */
	private String[] encodedAccount(CatalogDTO catalog) {
		String header = open(catalog);
		String prefix = catalog.catalog() + "_user=";
		String separator = "," + catalog.catalog() + "_password=";
		if (!header.startsWith(prefix))
			throw unavailable("decrypt", "INVALID_CREDENTIAL_HEADER");
		String[] parts = header.substring(prefix.length()).split(Pattern.quote(separator), 2);
		if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty())
			throw unavailable("decrypt", "INVALID_CREDENTIAL_HEADER");
		return parts;
	}

	/**
	 * 为已核对目标的原连接补全认证信息，显式提供的新密码优先。
	 * @param previous 已授权的原动态目录
	 * @param input 本次申请的连接参数
	 * @return 仅供重建目录使用的连接信息
	 */
	public DatabaseConnectionDTO reuse(CatalogDTO previous, DatabaseConnectionDTO input) {
		String[] parts = encodedAccount(previous);
		String username = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
		String password = input.password().isEmpty() ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
				: input.password();
		return new DatabaseConnectionDTO(input.connector(), input.host(), input.port(), input.database(), username,
				password, input.parameters());
	}

	private BusinessException unavailable(String stage, Object reason) {
		LOG.error("数据源凭据格式无效 stage={} reason={}", stage,
				reason instanceof Throwable e ? e.getClass().getSimpleName() : reason);
		return new BusinessException(503, "SOURCE_KEY_UNAVAILABLE", "无法使用数据源凭据密钥");
	}

}
