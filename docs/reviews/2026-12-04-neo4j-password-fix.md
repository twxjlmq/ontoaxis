# Neo4j 辅助密码变量启动修复复查

## 根因与修改

用户日志报告 Unrecognized setting: PASSWORD。Compose 将用于健康检查的 NEO4J_PASSWORD 直接注入容器，镜像按 NEO4J_ 配置转换规则生成了不存在的 PASSWORD 设置。
移除该容器变量，改用 ONTOAXIS_NEO4J_PASSWORD，并同步健康检查与 README 查询命令；.env 的 NEO4J_PASSWORD 和官方 NEO4J_AUTH 保持原有含义，凭据及数据卷未改。
不禁用严格配置校验。

## 配置检查

- 通过：Compose config 解析。
- 通过：断言容器不再包含 NEO4J_PASSWORD，NEO4J_AUTH 与辅助变量引用的密码一致，健康检查使用新变量。
- 通过：仅重建本项目 Neo4j，保留原命名卷，不修改其他项目容器。

## 实际运行检查

- 通过：Neo4j 5.26.34 启动日志出现 Started，无 PASSWORD 配置错误。
- 通过：neo4j-admin server validate-config 对 Neo4j 和两份日志配置均报告 No issues found。
- 通过：使用现有密码执行 Bolt 认证查询 RETURN 1，返回 1。
- 通过：容器状态 running healthy。
- 通过：日志公布的 HTTP 地址为 http://localhost:17474/，Bolt 仍使用容器内部 7687。

本次不涉及业务图数据修改、应用代码或前端交互，不执行应用构建。
