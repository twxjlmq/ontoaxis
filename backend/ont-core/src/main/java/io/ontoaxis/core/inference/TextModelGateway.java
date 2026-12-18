package io.ontoaxis.core.inference;

import java.util.Map;
import java.util.function.Function;

/**
 * 取得已授权的文本模型。实现方管理连接、密钥和调用配额，调用方负责校验数据访问权限并限定输入字段。
 *
 * @author 乌草坡
 * @since 0.1.0
 */
@FunctionalInterface
public interface TextModelGateway {

	/**
	 * 检查当前使用权限和模型版本，不执行推理。
	 * @param providerId 注册标识
	 * @param version 注册版本
	 * @param model 供应商模型名称
	 * @param prompt 文本处理指令
	 * @return 本次调用上下文的文本处理函数，连续调用共享预算
	 */
	Function<Map<String, String>, String> open(String providerId, long version, String model, String prompt);

}
