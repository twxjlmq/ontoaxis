# 本地启动数据库认证失败复查

- 日期：2026-12-06
- 范围：用户提供的启动日志、本机数据源配置与 Compose 密码传递。
- 根因证据：日志底层 PostgreSQL 返回28P01，ontoaxis密码认证失败；本机 properties 未配置数据源，默认 application.yaml 的密码依赖 ONTOAXIS_DB_PASSWORD。Compose 的 APP_DB_PASSWORD 不会自动成为 IDE Java 环境变量。

| 检查项 | 结果与证据 |
|---|---|
| 实际凭据 | 使用 Compose 已配置的业务库凭据，容器本地 TCP 和宿主机15432端口均只读认证成功；未改数据库密码 |
| 修复范围 | 仅补充被忽略的 .local/application-login.properties 中数据源URL、用户名和密码；不改Keycloak秘密、准入名单或初始化开关 |
| 配置加载和真实连接 | 采用日志中的项目及Maven依赖类路径，调用 Spring ConfigDataEnvironmentPostProcessor 加载配置，DriverManager 连接目标库，readOnly连接执行 SELECT current_user,current_database，确认两者均为ontoaxis |
| 秘密与Git | git check-ignore确认本机配置被忽略；不向日志或文档保存真实密码，临时验证源码和参数文件已清理 |
| 文档 | 登录说明补充Compose环境文件与IDE环境变量不互通的边界，说明两种数据源密码配置来源 |
| 其他验证范围 | 无Java生产代码、API、前端或DDL变更，不重复编译及浏览器测试；git diff --check通过。未执行完整应用启动或Flyway迁移，未重启用户服务，完整启动结果需重启后确认 |

本次修复及复查依据：用户启动报错、systematic-debugging根因取证流程，以及项目验证交付与秘密管理要求。业务库只读验证成功，不把连接成功声明成完整业务启动成功。代码未提交。
