# 系统变更审计日志命名复查

日期：2026-12-11。结论：通过；未提交代码，未修改开发数据库。

SysOperationAudit改为SysChangeAuditLog，表名改为sys_change_audit_log，初始DDL改为V009__create_sys_change_audit_log.sql。同步JPA仓储实体引用、SQL/索引命名、故障注入测试、初始化元数据检查及当前设计文档；历史评审/ADR保留历史原名。

实体与表描述明确为角色、菜单、操作类型、数据范围等资源共用的变更审计日志，resource_type区分资源，operation区分动作；没有改变审计内容、监听选择、独立事务或辅助故障隔离语义，没有新增操作类型专用审计表。

验证：JDK25下Maven clean verify退出0，210项测试失败0、错误0、跳过0，日志.local/change-audit-verify.log。覆盖各资源变更、日志写入/查询、业务回滚与审计故障隔离。clean排除改名后旧class与旧迁移资源残留。Spring Java Format、check-migrations.py、check-boundaries.py与git diff --check均通过；当前源码/DDL及现行设计中不残留旧实体或表引用。

本次无HTTP契约或前端变化，未进行浏览器视觉回归。开发期直接更新初始DDL，不提供旧表兼容迁移；未对真实开发库执行改表或重建。
