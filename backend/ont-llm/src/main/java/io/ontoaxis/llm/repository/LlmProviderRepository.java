package io.ontoaxis.llm.repository;

import java.util.List;
import java.util.Optional;

import io.ontoaxis.llm.entity.OntLlmProvider;
import org.springframework.data.repository.Repository;

/**
 * 模型提供商注册表。持久化模型连接和使用范围。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface LlmProviderRepository extends Repository<OntLlmProvider, String> {

	List<OntLlmProvider> findAllByOrderByNameAsc();

	Optional<OntLlmProvider> findById(String id);

	OntLlmProvider saveAndFlush(OntLlmProvider row);

	void delete(OntLlmProvider row);

}
