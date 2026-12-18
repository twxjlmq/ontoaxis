package io.ontoaxis.aip.repository.impl;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.aip.entity.OntLlmProvider;
import io.ontoaxis.aip.repository.LlmProviderRepository;
import io.ontoaxis.core.audit.ResourceAuditService;
import io.ontoaxis.core.exception.BusinessException;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;

import org.springframework.stereotype.Repository;

/**
 * 持久化提供商并发布不含接入参数的变更事实。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@Repository
public class ModelProviderStore {

	private final Optional<LlmProviderRepository> providers;

	private final ResourceAuditService audit;

	/**
	 * @param providers 业务数据库可用时提供的仓储
	 * @param audit 提交后交付的资源审计
	 */
	public ModelProviderStore(Optional<LlmProviderRepository> providers, ResourceAuditService audit) {
		this.providers = providers;
		this.audit = audit;
	}

	/**
	 * @return 模型注册仓储
	 */
	private LlmProviderRepository store() {
		return this.providers.orElseThrow(() -> new BusinessException(503, "MODEL_STORAGE", "模型注册服务不可用"));
	}

	/**
	 * @return 按名称排序的注册清单
	 */
	public List<OntLlmProvider> list() {
		return store().findAllByOrderByNameAsc();
	}

	/**
	 * @param id 提供商标识
	 * @return 当前记录
	 */
	public Optional<OntLlmProvider> find(String id) {
		return store().findById(id);
	}

	/**
	 * @param actor 当前操作人
	 * @param row 提供商配置
	 * @param creating 是否注册
	 * @return 更新后记录
	 */
	public OntLlmProvider save(AuthenticatedIdentity actor, OntLlmProvider row, boolean creating) {
		var saved = store().saveAndFlush(row);
		this.audit.record(actor, "LLM_PROVIDER", saved.getId(), creating ? "CREATE" : "UPDATE");
		return saved;
	}

	/**
	 * @param actor 当前操作人
	 * @param row 经版本核对的目标
	 */
	public void delete(AuthenticatedIdentity actor, OntLlmProvider row) {
		store().delete(row);
		this.audit.record(actor, "LLM_PROVIDER", row.getId(), "DELETE");
	}

}
