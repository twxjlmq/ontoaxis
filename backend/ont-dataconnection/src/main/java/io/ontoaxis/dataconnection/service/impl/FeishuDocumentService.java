package io.ontoaxis.dataconnection.service.impl;

import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.RemoteDocumentDTO;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.integration.FeishuClient;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import org.springframework.stereotype.Service;

/**
 * 统一飞书试连、实时预览与同步的授权刷新，先保存轮换凭据再读取正文。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class FeishuDocumentService {

	private static final SafeLogger LOG = SafeLogger.getLogger(FeishuDocumentService.class);

	private final FeishuClient feishuClient;

	private final FeishuRotationService feishuRotationService;

	private final SourceCredentials sourceCredentials;

	/**
	 * @param feishuClient 飞书受控客户端
	 * @param feishuRotationService 刷新令牌并发控制
	 * @param sourceCredentials 来源凭据加解密
	 */
	public FeishuDocumentService(FeishuClient feishuClient, FeishuRotationService feishuRotationService,
			SourceCredentials sourceCredentials) {
		this.feishuClient = feishuClient;
		this.feishuRotationService = feishuRotationService;
		this.sourceCredentials = sourceCredentials;
	}

	/**
	 * 仅对已绑定的令牌执行轮换，草稿在登录有效期内直接验证。
	 * @param source 负责人已核验的当前来源
	 * @return 能用于本次请求的凭据
	 */
	public RemoteAuthDTO current(ResourceBindingDTO source) {
		var auth = sourceCredentials.openRemote(source);
		if (!feishuClient.expiring(auth))
			return auth;
		var until = feishuRotationService.claimRefresh(source);
		LOG.debug("飞书授权开始刷新 sourceId={}", source.id());
		var replacement = feishuClient.refresh(auth);
		var cipher = sourceCredentials.sealRemote(source.id(), source.connector(), source.target(), replacement);
		feishuRotationService.replaceCredential(source, until, cipher);
		LOG.info("飞书授权已刷新 sourceId={}", source.id());
		return replacement;
	}

	/**
	 * @param source 当前文档来源
	 * @return 文档纯文本
	 */
	public RemoteDocumentDTO read(ResourceBindingDTO source) {
		return feishuClient.fetch(source.target(), current(source));
	}

	/**
	 * @param address 待绑定链接
	 * @param auth 已完成登录的飞书凭据
	 */
	public void verify(String address, RemoteAuthDTO auth) {
		feishuClient.fetch(address, auth);
	}

}
