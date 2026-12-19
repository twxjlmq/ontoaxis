package io.ontoaxis.dataconnection.service.impl;

import java.util.Map;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.core.util.SafeLogger;
import io.ontoaxis.dataconnection.dto.ApiEndpointReadDTO;
import io.ontoaxis.dataconnection.dto.ApiEndpointResultDTO;
import io.ontoaxis.dataconnection.integration.RemoteSourceClient;
import io.ontoaxis.dataconnection.integration.SourceCredentials;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * 在两次短事务间执行受控请求，测试和预览不改变快照，POST 仅接受手动确认。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Service
public class ApiEndpointFetchService {

	private static final SafeLogger LOG = SafeLogger.getLogger(ApiEndpointFetchService.class);

	private final ApiEndpointService apiEndpointService;

	private final RemoteSourceClient remoteSourceClient;

	private final SourceCredentials sourceCredentials;

	/**
	 * 注入接口事务、出站客户端和凭据服务。
	 * @param apiEndpointService 接口事务服务
	 * @param remoteSourceClient 受控远程请求客户端
	 * @param sourceCredentials 来源凭据解密器
	 */
	public ApiEndpointFetchService(ApiEndpointService apiEndpointService, RemoteSourceClient remoteSourceClient,
			SourceCredentials sourceCredentials) {
		this.apiEndpointService = apiEndpointService;
		this.remoteSourceClient = remoteSourceClient;
		this.sourceCredentials = sourceCredentials;
	}

	/**
	 * 已保存接口的实时预览或同步结果。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识
	 * @param endpointVersion 接口配置版本
	 * @param confirmPost 是否明确确认 POST 副作用
	 * @param sync 是否保存提取结果
	 * @return 已保存接口的实时预览或同步结果
	 */
	public ApiEndpointResultDTO execute(AuthenticatedIdentity actor, String sourceId, long sourceVersion,
			String endpointId, long endpointVersion, boolean confirmPost, boolean sync) {
		var read = apiEndpointService.begin(actor, sourceId, sourceVersion, endpointId, endpointVersion, false,
				confirmPost);
		return fetchEndpointPages(actor, read, sync, false);
	}

	/**
	 * 调度执行时重新校验版本、状态和 GET 限制。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @param endpointId 接口标识
	 * @param endpointVersion 接口配置版本
	 */
	public void syncScheduled(AuthenticatedIdentity actor, String sourceId, long sourceVersion, String endpointId,
			long endpointVersion) {
		var read = apiEndpointService.begin(actor, sourceId, sourceVersion, endpointId, endpointVersion, true, false);
		fetchEndpointPages(actor, read, true, true);
	}

	/**
	 * 是否找到并成功检查已启用 GET 接口。
	 * @param actor 已认证负责人
	 * @param sourceId 来源标识
	 * @param sourceVersion 来源版本
	 * @return 是否找到并成功检查已启用 GET 接口
	 */
	public boolean checkFirstGet(AuthenticatedIdentity actor, String sourceId, long sourceVersion) {
		var candidate = apiEndpointService.firstGet(actor, sourceId, sourceVersion);
		if (candidate.isEmpty())
			return false;
		var read = candidate.get();
		request(read, new ApiEndpointPageCollector(read).buildQuery());
		apiEndpointService.verify(actor, read);
		return true;
	}

	/**
	 * 按保存时已验证的子路径访问同一来源，查询参数仅由客户端逐项编码。
	 * @param read 已核实权限、状态和版本的请求上下文
	 * @param query 本页需要发送的查询参数
	 * @return 经受控客户端校验的 JSON 对象或数组
	 */
	private JsonNode request(ApiEndpointReadDTO read, Map<String, String> query) {
		var endpoint = read.endpoint();
		var source = read.source();
		String address = source.target();
		if (!endpoint.path().isEmpty())
			address += (address.endsWith("/") ? "" : "/") + endpoint.path();
		LOG.debug("开始读取接口 sourceId={} endpointId={} method={}", source.id(), endpoint.id(), endpoint.method());
		return remoteSourceClient.fetchApi(address, endpoint.method(), query, endpoint.rules().body(),
				sourceCredentials.openRemote(source));
	}

	/**
	 * 在版本复核后可返回的提取结果。
	 * @param actor 已认证负责人
	 * @param read 执行前核实的接口和来源
	 * @param sync 是否保存提取结果
	 * @param scheduled 是否由调度器触发
	 * @return 在版本复核后可返回的提取结果
	 */
	private ApiEndpointResultDTO fetchEndpointPages(AuthenticatedIdentity actor, ApiEndpointReadDTO read, boolean sync,
			boolean scheduled) {
		var pages = new ApiEndpointPageCollector(read);
		while (true) {
			String stage = "remote";
			ApiEndpointResultDTO page;
			boolean more;
			try {
				var response = request(read, pages.buildQuery());
				stage = "extract";
				page = pages.extractPage(response, !sync);
				more = sync && pages.appendPage(page, response);
			}
			catch (BusinessException ex) {
				LOG.warn("接口采集未完成 stage={} sourceId={} endpointId={} page={} code={}", stage, read.source().id(),
						read.endpoint().id(), pages.pageCount(), ex.code(), ex);
				throw ex;
			}
			if (!more && sync) {
				var result = apiEndpointService.complete(actor, read, pages.finishBatch(), scheduled);
				LOG.info("接口同步完成 sourceId={} endpointId={} pages={} records={}", read.source().id(),
						read.endpoint().id(), pages.pageCount(), result.recordCount());
				return result;
			}
			apiEndpointService.verify(actor, read);
			if (!sync)
				return page;
		}
	}

}
