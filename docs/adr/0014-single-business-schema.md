# ADR-0014：统一业务 Schema 与模块表名前缀

- 日期：2026-12-04
- 状态：public Schema 决定保留；模块表名前缀已由 ADR-0016 替代。以下保留原决策背景。

业务数据库统一使用 public Schema，表名前缀区分模块：access_administrator_grant、access_security_audit_event、system_initialization_state。
模块职责和依赖仍由公开服务及各自 Repository 约束；生成表对象继续按 Java 模块包分离，不依赖数据库 Schema 隔离。
Schema 可用于多租户、权限或命名空间划分，并非多租户专用；当前不为未来多租户预建不同 Schema。

按本次明确要求直接修改 V001/V002，按全新建库验证，不增加旧结构到新结构的迁移脚本，不执行现有数据库删除或重建。
如果本地已执行旧版本迁移，需先明确重建可丢弃开发库；不能在保留数据的环境中直接忽略 Flyway 校验和差异。

表前缀与主键关联的现行决定见[ADR-0016](0016-system-table-ids-and-commands.md)，本文保留原决策背景。
