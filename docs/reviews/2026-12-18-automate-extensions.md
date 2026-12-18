# Automate 定时、集合、编排和审批交付复查

依据[自动化需求](../requirements/automation.md)、[审批需求](../requirements/approval.md)、[顺序审批决策](../adr/0046-automation-sequential-approval.md)及[交付规范](../standards/verification.md)，核对[设计与验收场景](../design/automate-extensions.md)。下表记录本轮实际验证范围。

| 范围 | 状态 | 证据 |
|---|---|---|
| 定时、集合、冷却 | 通过 | `AutomationTriggerServiceTest` 验证时区、夏令时、补跑及阈值。`ObjectSetReaderTest` 检查筛选和授权。`automationAdvanced` 在隔离 PostgreSQL 18.7 上回拨游标模拟错过计划，并发判定同一规则的两次触发，只有一次通过冷却检查。 |
| 步骤、权限与恢复 | 修复后通过 | 独立审查发现旧快照缺字段、上游步骤跳过及审批期间属性权限收回问题。`AutomationPlanServiceTest` 覆盖兼容、分支依赖、表达式转义和字段复核。审查复验还检查了死信错误日志。 |
| 逐级审批与动作审核 | 修复后通过 | 修复嵌套参数校验。`automationAdvanced` 实测越级拒绝、决定重放、二级通过、拒绝后不写入、清除中间值、恢复不重复计算，以及动作审核后继续修改同一对象。 |
| 构建、契约与迁移 | 通过 | JDK 25 执行下方 Maven 定向构建，70 项通过。运行 `pnpm --dir frontend check:contract`、`python scripts/check-boundaries.py`、`python scripts/check-deployment-artifacts.py`、`git diff --check` 均通过。 |
| 配置和审批界面 | 修复后通过 | `pnpm --dir frontend build` 含应用和测试类型检查。Playwright 在 Chrome 使用模拟接口运行 automate、automation-approval、object-actions 共 18 项，通过。修复了集合日期输入，并验证拖动排序、只读和窄屏暗色。构建仍提示 Sass 弃用和资源体积。 |
| 部署环境 | 未验证 | 浏览器使用模拟接口，后端使用隔离数据库及 MockMvc。未连接真实部署或在生产库执行迁移。日历时刻和长时间停机用固定时刻或回拨游标验证。 |

## 后端回归命令

```powershell
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#automationAdvanced+automationScheduler+personalNotificationLifecycle+retriesNotificationDeliveryWithoutRepeatingSourceAction+recoversTaskAfterRestart+automationLifecycle+actionLifecycle+logicLifecycle,*Automation*Test,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
```
