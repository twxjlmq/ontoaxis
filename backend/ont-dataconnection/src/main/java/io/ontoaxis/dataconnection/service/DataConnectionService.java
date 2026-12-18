package io.ontoaxis.dataconnection.service;

import java.util.List;
import java.util.function.Consumer;
import io.ontoaxis.core.security.identity.AuthenticatedIdentity;
import io.ontoaxis.dataconnection.dto.RawInputDTO;
import io.ontoaxis.dataconnection.dto.QueryResultDTO;

/**
 * 向受信任的规则编译器提供来源解析与有界查询，不接受客户端 SQL。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
public interface DataConnectionService {

	/** 在发布事务中保留固定版本的原始表引用，阻止破坏性删除。 */
	void retain(AuthenticatedIdentity actor, String sourceId, String tableId, long sourceVersion, String fingerprint,
			String flowId, long release);

	/** 解析当前用户的登记，live 为真时比对 Trino 的实际字段。 */
	RawInputDTO resolve(AuthenticatedIdentity actor, String sourceId, String tableId, boolean live);

	/** 请求 Trino 验证计划中的语法、类型与来源引用，不读取业务行。 */
	void validate(AuthenticatedIdentity actor, List<RawInputDTO> inputs, String sql, List<String> parameters);

	/** 执行后端编译器产生的只读查询，按参数出现顺序绑定字符串值。 */
	QueryResultDTO query(AuthenticatedIdentity actor, List<RawInputDTO> inputs, String sql, List<String> parameters,
			int limit);

	/**
	 * 在同一条 Trino 查询内顺序交付只读批次。消费方返回后才读取后续结果。
	 * @return 是否存在超出总量上限的行，异常或截断均不得提交为完整结果
	 */
	boolean queryBatches(AuthenticatedIdentity actor, List<RawInputDTO> inputs, String sql, List<String> parameters,
			int batchSize, int maxRows, Consumer<List<List<String>>> consumer);

}
