# 基础服务 Compose 交付复查

日期：2026-12-03。范围：docker-compose/、ADR-0009、技术选型 PG 基线与部署路径、.gitattributes。
依据：用户确认 PG 18 共实例分库；技术选型 §11；安全性能、设计、验证规范。

## 配置检查

- 通过：`docker compose --env-file .env.example config --quiet`。
- 通过：解析 `config --format json`，断言恰有四项服务，全部包含 sha256 digest、健康检查、内存限制，发布端口均为 127.0.0.1。
- 通过：将 POSTGRES_ADMIN_PASSWORD 置空后，Compose 解析明确拒绝；检查后清除临时环境变量。
- 通过：部署文件无 UTF-8 BOM，初始化脚本无 CRLF；本地已有 Linux 镜像覆盖入口执行 `bash -n /init/01-databases.sh`，退出码 0。第一次检查未覆盖镜像 entrypoint 而失败，修正调用后通过。
- 通过：审阅初始化脚本，密码通过 psql 变量作为 SQL 字面量引用；账号非超级用户、两库独立拥有者、撤销 PUBLIC 连接；脚本仅用于空卷初始化。
- 通过：核对官方镜像 manifest/API 的版本与 digest；Keycloak 健康探针依据官方 Bash TCP 示例，Trino 使用对应版本内置脚本。
- 通过：技术选型当前 PG 19 引用已调整为 PG 18，新增 ADR；旧 ADR/历史评审保持历史记录。

## 实际部署检查

- 未验证：四项服务启动、数据库初始化/跨库拒绝、Trino 查询、Keycloak 管理员登录与重启持久化。
- 环境：Docker Engine 29.6.2 在提升权限后可访问。直接 registry 请求发生超时；Docker Hub API 可查询。
- 实际执行 `docker compose --env-file .env.example pull --quiet`，长时间无下载完成结果后主动中止；未创建本次四项服务，未使用示例密码启动。
- 未验证：镜像漏洞/许可证审计、镜像体积、pgvector 与 HNSW、应用兼容性、正式 TLS 与身份契约；README 已明确范围，不宣称 M0 验收通过。

## 不适用

本次未改 Java、Vue、API、业务授权或事务实现，不执行应用构建与 UI 测试。当前目录无 Git 元数据，未生成 Git diff 或提交。
