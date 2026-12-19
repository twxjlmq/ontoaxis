# 本地基础服务

本目录部署 PostgreSQL、Keycloak、Trino、Neo4j Community。使用 Docker Engine（Linux 容器）与 Docker Compose v2+，建议分配至少 10 GiB Docker 内存，宿主机 16 GiB 起。四服务内存上限合计 7 GiB，实际容量需压测。

当前 Compose 默认包含 Neo4j 并要求配置其密码。[ADR-0042](../docs/adr/0042-lightweight-graph-projection.md) 将轻量级图投影与固定三跳查询纳入首期，联调覆盖启用和关闭两种模式。容器健康只说明图库服务可连接，应用的投影和查询能力需单独验收。

这是本地开发配置：Keycloak 使用官方快速开始的 `start-dev`，连接 PostgreSQL 持久化；Trino 未启用认证。所有发布端口只监听 127.0.0.1。正式部署须另行配置域名、TLS、认证与备份，不直接将监听地址改为公网。

## 启动

在本目录执行（PowerShell）：

```powershell
Copy-Item .env.example .env
# 编辑 .env，替换全部 replace-* 密码；Neo4j 密码至少 8 个字符。
docker compose config --quiet
docker compose pull
docker compose up -d --wait --wait-timeout 300
docker compose ps
```

`.env` 已忽略，不提交真实凭据。密码建议使用随机字母数字；包含 `$` 的密码在 .env 中使用单引号。不要共享 `docker compose config` 的完整输出，其中含密码。

| 服务 | 宿主机入口（默认） | 容器网络地址 | 账号/数据库 |
|---|---|---|---|
| PostgreSQL | localhost:15432 | postgresql:5432 | ontoaxis / ontoaxis；keycloak / keycloak |
| Keycloak | http://localhost:18080/admin/ | keycloak:8080 | `.env` 中初始管理员 |
| Trino | http://localhost:18081 | trino:8080 | 本地无认证，查询用户名自行指定 |
| Neo4j | http://localhost:17474 | neo4j:7687 | neo4j / `.env` 密码 |

Neo4j 驱动地址为 bolt://localhost:17687。宿主端口可在 .env 修改，容器间端口不变。Neo4j 向浏览器公布的 HTTP/Bolt 地址也随端口变量同步调整。

默认采用非标准宿主端口，避开已有同类容器；启动前仍需确认端口未被其他进程占用。当前未部署 MySQL，已有 MySQL 容器无需调整。
若已有 .env，请同步更新其中的端口变量（以 .env.example 为准），不要覆盖原有密码。修改后执行 `docker compose up -d` 重建受影响容器，`restart` 不会应用端口映射变化。

## 数据库与账号

同一个 PostgreSQL 18 实例创建两个独立数据库，各有独立的非超级用户拥有者，撤销 PUBLIC 的数据库连接权限。`postgres` 仅用于初始化和运维；应用和 Trino 使用 `ontoaxis`，Keycloak 使用 `keycloak`。Trino 的凭据通过环境变量引用，目录未挂载 Keycloak catalog。Trino 当前使用业务库账号用于本地连通性验证，正式源接入应使用按源授权的最小权限账号。

数据库初始化脚本仅在数据卷为空时执行。修改 .env 不会更新已有 PG 角色密码、Keycloak 管理员密码或 Neo4j 密码；需要通过各服务受支持的管理方式修改，并同步更新 .env 和重建相关容器。若首次初始化中断，检查日志和已创建的库/角色后修复，单纯重启不会补跑初始化脚本。

PostgreSQL 18 的数据卷挂载到 `/var/lib/postgresql`，保留镜像默认版本化 PGDATA 布局。数据库对象与用户权限不能替代正式数据库备份。

## 对象同步和 Neo4j 图投影

独立启动后端时，默认仅用 PostgreSQL 查询。设置 `ONTOAXIS_GRAPH_ENABLED=true` 和 `ONTOAXIS_NEO4J_PASSWORD` 即可连接本机 `bolt://localhost:17687`。合并 `compose.app.yaml` 启动应用时默认启用投影，使用容器内地址和现有 `NEO4J_PASSWORD`。自动投影还需要 `ontoaxis.tasks.enabled=true`。切勿将实际密码写入受版本控制的文件。

修改 `ONTOAXIS_DATA_READ_MAX_ROWS` 和 `ONTOAXIS_DATA_READ_BATCH_SIZE` 调整同步规模。资源上限及联动关系见[分批读取配置](../docs/requirements/data-build.md#分批读取配置)。图投影每批事件数由 `ONTOAXIS_GRAPH_BATCH_SIZE` 单独控制。变更环境变量后重建后端容器使其生效。图库中断及重建操作见[图投影恢复说明](../docs/design/object-query-and-graph-projection.md#写入停用和恢复)。

## Trino 动态 catalog

[数据源管理](../docs/design/data-sources.md)可直接填写源库地址和认证信息。程序动态创建的目录使用查询请求携带的凭据，下面的手工演示仅用于验证 Trino 部署。

已启用 `catalog.management=dynamic`、`catalog.store=file`，catalog 目录以可写方式挂载到宿主机 `trino/catalog/`。可以通过 SQL 创建和删除 catalog，无需重启；新建文件会保留在宿主机，重建容器后仍会加载。动态生成文件已忽略，不提交到 Git；`ontoaxis.properties` 是受版本管理的初始配置，请勿删除 `ontoaxis` catalog，删除会同时移除该文件。

Trino 484 动态模式的配置分为两份：`config.properties` 设置 `catalog.management` 与 `catalog.store`；`catalog-store.properties` 设置 `catalog.config-dir` 与 `catalog.read-only`，后者单独只读挂载到 `/etc/trino/catalog-store.properties`。将存储参数放入主配置会触发 `Configuration property ... was not used` 并导致启动失败。

Linux 主机需确保该目录可由容器内 Trino 用户（UID/GID 1000）写入，可按实际宿主账号配置目录属主或 ACL；不要设置所有人可写。Docker Desktop 需允许共享项目目录。动态配置文件需要与其他部署配置一起备份。

已有容器应用本次配置时执行：

```powershell
docker compose up -d --no-deps --force-recreate trino
docker compose exec trino trino --server http://localhost:8080 --user local
```

在 Trino CLI 内执行以下 SQL（CLI 内的环境变量引用由 Trino 解析，勿在 PowerShell 双引号字符串中直接拼接）：

```sql
CREATE CATALOG dynamic_pg USING postgresql
WITH (
  "connection-url" = 'jdbc:postgresql://postgresql:5432/ontoaxis',
  "connection-user" = 'ontoaxis',
  "connection-password" = '${ENV:APP_DB_PASSWORD}'
);
SHOW CATALOGS;
SHOW SCHEMAS FROM dynamic_pg;
```

退出 CLI，执行 `docker compose restart trino`，等待服务健康后重新进入 CLI，确认 `SHOW SCHEMAS FROM dynamic_pg` 仍成功，再执行 `DROP CATALOG dynamic_pg;`，确认宿主机生成的 `dynamic_pg.properties` 已移除；再次重启后确认 catalog 不再存在。不要删除默认的 `ontoaxis` catalog。

动态 catalog 在 Trino 484 中仍属实验功能。完整 CREATE CATALOG SQL 会出现在日志和 Web UI，凭据必须使用环境变量/受支持的 secret provider 引用，不写密码原文。当前配置仅用于本地开发；正式接入必须限制 catalog 管理权限和连接目标，动态 catalog 不替代应用的数据连接授权。增加新的环境变量引用时，需要先给容器注入对应变量并重建；已有的 APP_DB_PASSWORD 可直接引用。

## 验证

```powershell
docker compose ps
docker compose exec postgresql psql -U postgres -d postgres -c '\l'
docker compose exec trino trino --server http://localhost:8080 --user local --execute 'SELECT 1'
docker compose exec trino trino --server http://localhost:8080 --user local --execute 'SHOW SCHEMAS FROM ontoaxis'
docker compose exec neo4j bash -ec 'cypher-shell -a bolt://localhost:7687 -u neo4j -p "$ONTOAXIS_NEO4J_PASSWORD" "RETURN 1"'
```

Keycloak 管理控制台使用 .env 中配置的 bootstrap 管理员登录。首次部署通过 `--import-realm` 和只读导入目录自动创建 `ontoaxis` 业务领域，启用国际化，支持 `zh-CN`/`en`，默认 `zh-CN`。配置文件为 [ontoaxis-realm.json](keycloak/import/ontoaxis-realm.json)，不包含账户、密码或 client secret。随后创建 OIDC client、用户及密码；当前登录契约与操作步骤见[登录实现说明](../docs/design/login-implementation.md)。浏览器与应用必须使用一致且可访问的 issuer，不随意混用 localhost 和容器名。

**已有领域不会被启动导入覆盖。** 当前数据库若已存在 ontoaxis，重新创建容器也不会更新它的语言；请在 ontoaxis 的 Realm settings → Localization 中开启国际化、加入简体中文并将默认语言设为 zh-CN。不要通过删除领域或数据库来应用语言设置。管理控制台账户的界面语言与业务领域登录页语言分别配置，本文件不修改 master 领域。

默认中文是没有更高优先级语言偏好时的默认值；用户选择、用户资料、ui_locales、语言 Cookie 及浏览器 Accept-Language 可能影响实际显示。若要仅提供中文，可将支持语言限定为 zh-CN，并核对现有用户偏好。给容器设置 LANG 或 JVM 的 user.language 不能替代领域的国际化配置。

导入机制和已有领域跳过行为见 [Keycloak 官方说明](https://www.keycloak.org/server/importExport)，语言规则见[官方管理指南](https://www.keycloak.org/docs/latest/server_admin/#_user_locale_selection)。

健康检查：PG 检查就绪和两库存在；Keycloak 检查管理端口 9000 的 `/health/ready`（含数据库检查，9000 不发布）；Trino 使用镜像内置健康脚本；Neo4j 执行带认证的 `RETURN 1`。健康检查失败只标记 unhealthy，不会自动重启容器；restart 策略仅处理进程退出等场景。

Neo4j 的 `.env` 密码仍名为 `NEO4J_PASSWORD`，Compose 将其用于官方 `NEO4J_AUTH`，并通过容器变量 `ONTOAXIS_NEO4J_PASSWORD` 供健康检查使用。不要把辅助变量直接以 `NEO4J_PASSWORD` 注入容器：镜像会将其转换为无效的 `PASSWORD` 配置项并拒绝启动。

## 停止、数据与故障

```powershell
docker compose logs --tail 100 keycloak
docker compose stop
docker compose start
docker compose down
```

`down` 默认保留 PG 与 Neo4j 命名卷，以及宿主机上的 Trino catalog 文件。不要在有需保留数据时使用 `down -v`，该选项会删除 PG 与 Neo4j 数据。升级 PG 大版本需走备份恢复或官方升级流程，不能直接替换镜像复用旧数据目录。

| 故障 | 影响与处理 |
|---|---|
| PostgreSQL 不可用 | 业务库和身份库同时不可用；检查磁盘、日志与备份恢复，不删除卷重试 |
| Keycloak 不可用 | 登录与刷新失败；已有 token 的后续行为由应用验证契约决定 |
| Trino 不可用 | 数据集刷新停止，已有物化结果保留；检查后重试刷新 |
| Neo4j 不可用 | 按目标设计仅暂停图加速。PG 核心查询与动作独立运行，启用图后需从 PG 追平或重建。当前未实现投影重放 |

## 镜像与兼容性记录

2026-12-03 查询官方 registry/Docker Hub API，Compose 固定如下精确版本及 manifest digest：

| 组件 | 版本 | 许可证 |
|---|---|---|
| PostgreSQL | 18.7-bookworm | PostgreSQL License |
| Keycloak | 26.8.2 | Apache-2.0 |
| Trino | 484 | Apache-2.0 |
| Neo4j | 5.26.34-community | GPLv3 |

digest 见 compose.yaml。镜像体积按平台不同，以实际 pull 后的 inspect 结果为准，尚未测量；未完成镜像漏洞扫描与许可证清单审计。若离线分发 Neo4j 镜像，须随附 GPLv3 许可证及源码获取方式。

Keycloak 官方支持 PostgreSQL 18.x；本项目已按用户决定从 PG 19 调整为 PG 18，见 [ADR-0009](../docs/adr/0009-compose-postgresql18.md)。本次使用 PostgreSQL 官方原版镜像，**未包含 pgvector**；pgvector 构建、扩展创建、HNSW、应用依赖、真实登录和跨源查询仍须单独验收，不代表 M0 完成。

## 官方资料

本次已通过 Compose 静态解析、必填凭据拒绝检查及初始化脚本 Bash 语法检查。镜像拉取长时间未完成后已中止，四服务启动、数据库连通和真实登录尚未验收，见[复查记录](../docs/reviews/2026-12-03-compose-review.md)。

2026-12-04 补充：已修正 Trino 484 动态文件存储参数的配置归属，实际验证启动健康、PostgreSQL catalog 查询、动态 catalog 创建/查询、重启保留、删除及再次重启不恢复；临时 catalog 已清理，见[修复复查](../docs/reviews/2026-12-04-trino-catalog-store-fix.md)。其他服务的完整验收仍按各自记录推进。

同日修正 Neo4j 辅助密码环境变量前缀，实际验证配置校验成功、密码认证查询成功、容器 running healthy，见[Neo4j 修复复查](../docs/reviews/2026-12-04-neo4j-password-fix.md)。

- [Keycloak Docker 快速开始](https://www.keycloak.org/getting-started/getting-started-docker)
- [Keycloak 数据库支持与配置](https://www.keycloak.org/server/db)
- [Keycloak 健康检查](https://www.keycloak.org/observability/health)
- [PostgreSQL 官方镜像与数据目录](https://hub.docker.com/_/postgres)
- [Trino Docker 部署](https://trino.io/docs/current/installation/containers.html)
- [Trino 环境变量引用](https://trino.io/docs/current/security/secrets.html)
- [Trino 动态 catalog 配置](https://trino.io/docs/current/admin/properties-catalog.html)
- [CREATE CATALOG](https://trino.io/docs/current/sql/create-catalog.html)
- [Neo4j Docker 配置](https://neo4j.com/docs/operations-manual/current/docker/configuration/)

## 独立前后端应用

基础 compose.yaml 继续只编排基础设施；合并 compose.app.yaml 并启用 application profile 可部署独立 frontend/backend 容器。先分别构建 dist 与后端 JAR，配置公共 issuer/精确回调、秘密和业务库，再启动。完整入口见[独立部署说明](../docs/design/separate-deployment.md)。

## 第三方智能体

应用栈默认关闭 MCP。在部署环境设置 `ONTOAXIS_MCP_ENABLED=true` 并重建后端容器后，非浏览器客户端可通过站点的 `/mcp` 地址连接。公网或跨网络访问使用 HTTPS。按应用单独分配凭据，勿把令牌放入 Compose、地址或提示词。详见[工具范围及调用顺序](../docs/design/openapi-agent-integration.md#mcp-工具)。
