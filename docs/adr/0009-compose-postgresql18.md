# ADR-0009：基础服务共用 PostgreSQL 18 实例

- 日期：2026-12-03
- 状态：已接受（用户明确确认）

## 背景与决定

Keycloak 当前官方支持矩阵列出 PostgreSQL 18.x，不包含项目原候选 PG 19。
用户确认将 PostgreSQL 基线改为 18，同一实例按不同数据库部署。

四类服务由 docker-compose/compose.yaml 管理：PostgreSQL、Keycloak、Trino、Neo4j Community。
PostgreSQL 创建 ontoaxis 与 keycloak 两库，分别由独立非超级用户拥有；初始化管理账号仅供运维。
Keycloak 不与业务共享表或数据库账号，Trino 仅配置业务库连接。

## 替代方案与代价

- 独立 PG 19 与 PG 18 实例：隔离较强，但增加常驻容器和维护成本，用户未选择。
- 共用 PG 19：超出当前 Keycloak 官方支持矩阵，不采用。
- 共用实例意味着数据库故障同时影响业务和身份服务，资源与备份需统一规划。

## 验证与回退

Compose 面向本地开发，Keycloak 使用 start-dev，端口仅绑定回环地址。
精确镜像及验证状态记录于 docker-compose/README.md；锁定 digest 不代表通过兼容性或漏洞验收。
pgvector 安装、HNSW、业务依赖兼容性与真实登录仍属于 M0 后续验证。
若后续需要独立身份库实例，先备份恢复并校验 Keycloak 数据，切换连接地址；不得直接挂载跨大版本数据卷。

官方依据：[Keycloak 数据库支持](https://www.keycloak.org/server/db)、
[Docker 快速开始](https://www.keycloak.org/getting-started/getting-started-docker)。
