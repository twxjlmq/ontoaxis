package io.ontoaxis.access.repository;

import java.util.List;
import io.ontoaxis.access.entity.OntMcpCall;
import org.springframework.data.repository.Repository;

/**
 * MCP 调用记录只允许追加和按应用查看最近记录。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface McpCallRepository extends Repository<OntMcpCall, String> {

	/**
	 * @param call 调用摘要
	 * @return 保存结果
	 */
	OntMcpCall save(OntMcpCall call);

	/**
	 * @param credentialId 应用标识
	 * @return 最近二十次调用
	 */
	List<OntMcpCall> findTop20ByCredentialIdOrderByCreateTimeDescIdDesc(String credentialId);

}
