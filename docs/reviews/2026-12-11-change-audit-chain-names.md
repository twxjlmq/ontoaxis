# 变更审计链路命名复查

日期：2026-12-11。结论：通过；未提交。

上次仅调整实体名，未同步其协作者。本次补齐ChangeAuditLogRepository/JpaChangeAuditLogRepository、ChangeAuditLogService/DefaultChangeAuditLogService、ChangeAuditLogDTO、SystemChangeAuditLogListener、ChangeAuditLogConfiguration及ChangeAuditLogIntegrationTest。方法统一为recordChange、insertChangeLog，成员变量、Bean名称、扫描注册、构造器及调用方同步。

实体继续使用SysChangeAuditLog，表继续使用sys_change_audit_log。业务变更发布、白名单选择、可信操作者、REQUIRES_NEW审计事务及故障隔离不变；业务服务不直接调用审计。现行设计、规范及架构检查同步新名，不保留旧名兼容别名；历史ADR/评审保留历史。

JDK25下Maven clean verify退出0，210项测试失败0、错误0、跳过0，日志.local/change-audit-chain-verify.log；覆盖真实Spring装配、提交后监听、各类资源写入、业务回滚及辅助审计失败隔离。Spring Java Format、check-boundaries.py和git diff --check通过。当前源码、脚本和现行规范中无OperationAudit/operationAudit及旧写方法引用。

本次无数据库结构、HTTP契约或前端行为变化，未操作真实开发数据库、未运行浏览器视觉回归。没有覆盖用户在当前工作区的其他改动。
