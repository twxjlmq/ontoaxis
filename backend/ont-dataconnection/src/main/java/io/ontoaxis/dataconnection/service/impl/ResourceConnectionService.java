package io.ontoaxis.dataconnection.service.impl;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.DataSourceDTO;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import io.ontoaxis.dataconnection.integration.RemoteSourceClient;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import io.ontoaxis.dataconnection.integration.SourceDocumentReader;
import io.ontoaxis.core.util.SafeLogger;
import org.slf4j.event.Level;

import org.springframework.stereotype.Service;

/**
 * 文档与接口的试连和保存，远程读取在事务外完成。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ResourceConnectionService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ResourceConnectionService.class);

	private final SourceDocumentReader documents;

	private final DataSourceService sources;

	private final RemoteSourceClient remote;

	private final SourceCredentials credentials;

	private final FeishuDocumentService feishuDocumentService;

	public ResourceConnectionService(SourceDocumentReader documents, DataSourceService sources,
			RemoteSourceClient remote, SourceCredentials credentials, FeishuDocumentService feishuDocumentService) {
		this.feishuDocumentService = feishuDocumentService;
		this.credentials = credentials;
		this.documents = documents;
		this.sources = sources;

		this.remote = remote;
	}

	/** 根据来源类型核验可用性，文档验证所有权、状态及存储摘要，不返回原文。 */
	public void test(AuthenticatedIdentity actor, String connector, String target, RemoteAuthDTO auth) {
		long start = System.nanoTime();
		switch (connector) {
			case "document" -> {
				if (auth != null)
					throw new BusinessException(400, "DOCUMENT_AUTH", "本地文档不接受远程授权");
				try {
					documents.verify(actor, target);
				}
				catch (BusinessException ex) {
					LOG.log(ex.status() >= 500 ? Level.ERROR : Level.WARN, "文档试连失败 stage=document code={} elapsedMs={}",
							ex.code(), (System.nanoTime() - start) / 1_000_000, ex);
					throw ex;
				}
			}
			case "online-document" -> {
				if (auth != null && auth.type() == RemoteAuthType.FEISHU)
					feishuDocumentService.verify(target, auth);
				else
					remote.verify(target, false, auth);
			}
			case "rest-api" -> remote.verify(target, true, auth);
			default -> throw new BusinessException(400, "INVALID_SOURCE_TYPE", "不支持该来源");
		}
		LOG.info("数据源试连成功 connector={} elapsedMs={}", connector, (System.nanoTime() - start) / 1_000_000);
	}

	/** 已保存来源按原地址和密文试连，访问完成后复核启停状态及版本。 */
	public void testSaved(AuthenticatedIdentity actor, String id) {
		var source = sources.resource(actor, id, null);
		if (source.authType() == RemoteAuthType.FEISHU)
			feishuDocumentService.read(source);
		else
			test(actor, source.connector(), source.target(), credentials.openRemote(source));
		if (!source.version().equals(sources.resource(actor, id, null).version()))
			throw new BusinessException(409, "SOURCE_CHANGED", "数据源已变化");
	}

	/** 省略授权仅表示沿用同一地址的整组凭据。显式 NONE 则移除授权。 */
	private RemoteAuthDTO resolveRemoteAuth(ResourceBindingDTO previous, String connector, String target,
			RemoteAuthDTO auth) {
		if (!previous.connector().equals(connector))
			throw new BusinessException(400, "INVALID_SOURCE_TYPE", "不能更换数据源类型");
		if (auth != null || previous.authType() == RemoteAuthType.NONE)
			return auth;
		if (!previous.target().equals(target))
			throw new BusinessException(400, "NEW_AUTH_REQUIRED", "更换地址后请重新配置授权");
		return previous.authType() == RemoteAuthType.FEISHU ? feishuDocumentService.current(previous)
				: credentials.openRemote(previous);
	}

	/** 编辑中的试连使用本人当前版本，不保存凭据。 */
	public void testEdit(AuthenticatedIdentity actor, String id, long version, String connector, String target,
			RemoteAuthDTO auth) {
		var previous = sources.resource(actor, id, version);
		test(actor, connector, target, resolveRemoteAuth(previous, connector, target, auth));
		sources.resource(actor, id, version);
	}

	/** 保存前复核授权和连接，失败时保留原绑定。 */
	public DataSourceDTO save(AuthenticatedIdentity actor, String id, long version, String name, String purpose,
			String connector, String target, RemoteAuthDTO auth) {
		return save(actor, id, version, name, purpose, connector, target, auth, false);
	}

	/** 仅登记 API 基础地址时仍校验主机、授权格式及原有凭据的地址绑定。 */
	public DataSourceDTO save(AuthenticatedIdentity actor, String id, long version, String name, String purpose,
			String connector, String target, RemoteAuthDTO auth, boolean baseOnly) {
		boolean creating = id == null;
		boolean reuse = !creating && auth == null;
		if (creating)
			id = java.util.UUID.randomUUID().toString();
		else {
			var previous = sources.resource(actor, id, version);
			auth = resolveRemoteAuth(previous, connector, target, auth);
			reuse = reuse && !"document".equals(connector) && previous.target().equals(target);
		}
		if (baseOnly) {
			if (!"rest-api".equals(connector))
				throw new BusinessException(400, "INVALID_SOURCE_TYPE", "只有接口来源支持单独登记基础地址");
			remote.validateBase(target, auth);
		}
		else
			test(actor, connector, target, auth);
		// 试连期间可能发生令牌轮换，沿用授权时只更新展示信息，不能重新封装并覆盖现有密文。
		if (reuse)
			return sources.update(actor, id, name, purpose, version, null);
		var type = auth == null ? RemoteAuthType.NONE : auth.type();
		var binding = new ResourceBindingDTO(id, connector, target, type,
				credentials.sealRemote(id, connector, target, auth), creating ? null : version);
		return sources.saveResource(actor, name, purpose, binding);
	}

}
