# JPA 原生仓储与基础 Service 交付复查

日期：2026-12-10。状态：修复后通过；尚未提交。

## 范围与结论

移除 AbstractJpaCrudRepository，AbstractJpaRepository 实现 BaseRepository，并复用 SimpleJpaRepository 完成持久化。BaseRepository 对齐 JpaRepository 的保存返回值，公共服务由 AbstractService 实现 BaseService。角色、菜单、操作类型已实际接入，不是仅新增未使用的基础设施。

save 支持新增/合并；显式 update 要求存在。统一覆盖保存、批量保存、刷新和全部删除入口。Service 不负责通知或审计；不可变快照、可信来源、版本、聚合关联、提交后监听及辅助故障隔离保留。特殊复合键/初始化状态使用 JpaOperations，不伪造 String 主键；当前具体仓储仍通过 @Repository 管理，不能把任意新派生查询接口当成自动事件仓储。

为保证快照和版本，InBatch 删除在事件仓储中使用有界实体删除；批量 SQL 与仅脏检查不会自动产生仓储事件。这些边界已记录在 ADR-0038、持久化设计与后端/验证规范。jOOQ 原有场景不调整。

## 发现并修正

- 用户工作区中的 JPA 接口已改为返回实体/集合，旧实现仍返回 void；统一签名并补齐原生入口。
- 角色实体 SysRole 保留命名，映射纠正为 Flyway 现有 ont_role / SystemRole，恢复实际服务仍使用的角色专用查询契约。
- 菜单和操作类型的业务快照查询与原生 findAll/findById 冲突；业务查询使用明确资源名称。
- 部分 SQL 权限码误含 Java 类型名 sysRole，与 Controller 稳定编码 role 不一致；纠正编码，未变更表结构或增加迁移脚本，未清理开发数据库。
- 仓储类级只读事务会在无数据库场景提前要求事务管理器；读取保留原有受控缺省语义，写入方法明确 REQUIRED。
- 基础 Service 的测试使用真实 Spring 事务代理，按公开接口取得 Bean，覆盖 JDK 代理下的委托、回滚和不重复事件。
- 架构检查中的角色页面路径恢复为实际 role 目录，新增原生仓储入口与 Service 无事件职责的检查。

## 验证证据

- JDK 25：Maven `-f backend/pom.xml verify`，退出 0；Surefire 共 206 项，失败 0、错误 0、跳过 0。日志 `.local/jpa-native-verify.log`。
- 真实 PostgreSQL 18 Testcontainers：覆盖原生保存/合并、混合批量、所有类型删除、版本、不可变历史快照、记录信息、约束失败、Service 委托、外层事务回滚及辅助审计失败隔离。
- `node frontend/tools/contracts.mjs --check`：通过，OpenAPI 与 TypeScript 契约一致。日志 `.local/jpa-native-contract.log`。
- `python scripts/check-boundaries.py`：通过；`python scripts/check-migrations.py`：18 个脚本通过。
- Spring Java Format 及 `git diff --check`：通过。

本次没有前端 UI 改动，未运行浏览器视觉回归；未以本次检查宣称其他未提交的前端改动已通过全部测试。原始基类备份保存在忽略目录 `.local/jpa-native-backup`。没有执行 git 提交。
