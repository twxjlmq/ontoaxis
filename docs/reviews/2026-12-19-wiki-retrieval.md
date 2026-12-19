# 知识检索复查

- 独立复查发现模型维度变更、无关命中、历史版本入口和对照返回前的权限变化。已加入固定维度、最小相似度、版本门禁和二次校验。摘要批量核对，避免逐条请求正文。
- WikiRetrievalServiceTest 八项通过，临时 PostgreSQL 的 wikiLifecycle 验证版本隔离、关键词倒序、嵌入召回、对照、废止和来源撤权。ModelGatewayTest 用本机 HTTP 模拟同一端点的模型、目录和嵌入响应，验证无权限、无效向量和尺寸限制。
- 类型检查及 Chrome 的 wiki.spec 八项通过，使用模拟接口覆盖 UTF-8 选段、文件限制、关键词检索、向量对照和历史入口。未接入真实付费模型或 pgvector 扩展，未验证 HNSW 或大规模性能。详见 [ADR-0047](../adr/0047-wiki-embedding.md)。
