package io.ontoaxis.dataconnection.service.impl;

import io.ontoaxis.dataconnection.entity.RemoteAuthType;
import java.util.concurrent.TimeUnit;

import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.OnlineDocumentContentDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentRecordDTO;
import io.ontoaxis.dataconnection.dto.OnlineDocumentRequestDTO;
import io.ontoaxis.dataconnection.dto.RemoteAuthDTO;
import io.ontoaxis.dataconnection.dto.RemoteDocumentDTO;
import io.ontoaxis.dataconnection.dto.ResourceBindingDTO;
import io.ontoaxis.dataconnection.integration.RemoteSourceClient;
import io.ontoaxis.dataconnection.integration.SourceCredentials;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * 组织在线文档实时预览与手动、定时同步。远程读取在本地事务之外执行。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class OnlineDocumentSyncService {

	private static final SafeLogger LOG = SafeLogger.getLogger(OnlineDocumentSyncService.class);

	private final OnlineDocumentService onlineDocumentService;

	private final RemoteSourceClient remoteSourceClient;

	private final SourceCredentials sourceCredentials;

	private final FeishuDocumentService feishuDocumentService;

	/**
	 * 将远程读取与本地提交隔离。
	 * @param onlineDocumentService 快照及历史事务服务
	 * @param remoteSourceClient 受控远程客户端
	 * @param sourceCredentials 凭据读取器
	 * @param feishuDocumentService 飞书读取和授权轮换
	 */
	public OnlineDocumentSyncService(OnlineDocumentService onlineDocumentService, RemoteSourceClient remoteSourceClient,
			SourceCredentials sourceCredentials, FeishuDocumentService feishuDocumentService) {
		this.feishuDocumentService = feishuDocumentService;
		this.onlineDocumentService = onlineDocumentService;
		this.remoteSourceClient = remoteSourceClient;
		this.sourceCredentials = sourceCredentials;
	}

	/**
	 * 实时查看不会生成同步快照。返回前重新校验当前来源。
	 * @param actor 来源负责人
	 * @param id 来源标识
	 * @param version 来源版本
	 * @return 已校验的在线内容
	 */
	public OnlineDocumentContentDTO preview(AuthenticatedIdentity actor, String id, long version) {
		ResourceBindingDTO binding = this.onlineDocumentService.active(actor, id, version);
		OnlineDocumentContentDTO content = fetchDocumentContent(binding);
		this.onlineDocumentService.active(actor, id, version);
		return content;
	}

	/**
	 * 提交快照后返回同步结果。失败时另记受控摘要，保留上次成功快照。
	 * @param actor 入口已授权的来源负责人
	 * @param id 来源标识
	 * @param version 预期来源版本
	 * @param scheduled 是否由调度入口发起
	 * @return 已持久化的同步记录
	 * @throws BusinessException 配置、远程访问或并发异常
	 */
	public OnlineDocumentRecordDTO sync(AuthenticatedIdentity actor, String id, long version, boolean scheduled) {
		long start = System.nanoTime();
		OnlineDocumentRequestDTO request = this.onlineDocumentService.prepare(actor, id, version);
		ResourceBindingDTO binding = request.source();
		LOG.debug("在线文档同步开始 sourceId={} sourceVersion={} scheduled={}", binding.id(), version, scheduled);
		try {
			OnlineDocumentContentDTO content = fetchDocumentContent(binding);
			OnlineDocumentRecordDTO result = this.onlineDocumentService.store(actor, request, content, scheduled,
					elapsed(start));
			LOG.info("在线文档同步完成 sourceId={} recordId={} changed={} bytes={} elapsedMs={}", binding.id(), result.id(),
					result.changed(), result.size(), elapsed(start));
			return result;
		}
		catch (RuntimeException ex) {
			boolean conflict = ex instanceof ConcurrencyFailureException
					|| (request.revision() == -1 && ex instanceof DataIntegrityViolationException);
			int status = ex instanceof BusinessException business ? business.status() : conflict ? 409 : 500;
			try {
				this.onlineDocumentService.failed(actor, binding, scheduled, status, elapsed(start));
			}
			catch (RuntimeException failure) {
				LOG.error("在线文档同步失败记录未保存 sourceId={}", binding.id(), failure);
			}
			LOG.debug("在线文档同步未完成 sourceId={} status={} elapsedMs={}", binding.id(), status, elapsed(start));
			if (conflict) {
				LOG.warn("在线文档提交冲突 sourceId={} sourceVersion={}", binding.id(), version, ex);
				throw new BusinessException(409, "DOCUMENT_SYNC_CONFLICT", "文档已被其他任务同步，请刷新后重试", ex);
			}
			throw ex;
		}
	}

	/**
	 * 解密当前绑定的授权信息并读取原文。
	 * @param binding 当前来源的可信地址与认证绑定
	 * @return 经受控客户端验证的文档
	 */
	private OnlineDocumentContentDTO fetchDocumentContent(ResourceBindingDTO binding) {
		if (binding.authType() == RemoteAuthType.FEISHU)
			return OnlineDocumentContentDTO.fromRemote(feishuDocumentService.read(binding));
		String target = binding.target();
		RemoteAuthDTO credentials = this.sourceCredentials.openRemote(binding);
		RemoteDocumentDTO document = this.remoteSourceClient.fetchDocument(target, credentials);
		return OnlineDocumentContentDTO.fromRemote(document);
	}

	/**
	 * 计算本次操作的耗时。
	 * @param start 单调时钟起点
	 * @return 操作耗时毫秒
	 */
	private static long elapsed(long start) {
		return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
	}

}
