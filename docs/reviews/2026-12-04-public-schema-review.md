# public Schema 简化复查

按用户明确要求将当前项目作为全新建库处理，直接修改 V001/V002，不新增结构迁移脚本，不操作现有数据库。
三张业务表统一为 public.access_administrator_grant、public.access_security_audit_event、public.system_initialization_state。
jOOQ 按 public Schema 和模块前缀生成各自 Java 表对象，Repository 及测试引用同步更新；模块依赖和审计事件编码保持一致。
后端规范、初始化设计与 ADR-0014 同步明确单业务 Schema，不预建多租户结构。

验证：clean 重建后生成源码成功；最终 Maven verify 成功，37 项测试无失败、错误或跳过。
其中 9 项 PostgreSQL18 集成测试覆盖全新 public 建库、无模块 Schema、并发一次初始化、跨模块事务回滚及状态持久化。
模块边界、独立产物检查和 git diff --check 通过。历史已执行旧脚本的开发库需重建，不忽略 Flyway 校验和差异。
