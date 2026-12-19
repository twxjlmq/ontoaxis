# 保存集合、数据血缘与应用联动复查

范围包含对象浏览器、AIP 查询、数据血缘、Workshop 运行与发布、Automate 成员评估及引用保护。前五项的逐项记录见 [Wiki](2026-12-19-wiki.md) 和 [AIP](2026-12-19-aip.md)。

## 业务复查

| 检查 | 证据与结论 |
|---|---|
| [保存集合](../design/saved-object-sets.md) | 通过。SavedSetFixtures 覆盖版本和归属。对象浏览器验证固定历史版本、动态与静态模式和读取失败阻断。 |
| [血缘](../design/workflow-lineage.md) | 修复后通过。使用各业务模块的可见资源，隐藏端点没有对应的连线。历史数据集直接列出当时的表，引用版本不匹配时停止递推。LineageFixtures、WorkflowLineageTest 和浏览器覆盖路径、循环与空结果。 |
| [Workshop](../design/workshop.md) | 修复后通过。服务端核对保存条件，前端读取失败时阻断并可重试。独立审查发现函数结果可写入其他函数的静态输入，统一使用全局写入校验，WorkshopInteractionTest 覆盖冲突。 |
| [Automate](../design/automate-extensions.md) | 修复后通过。验证逐个处理、加入和退出、固定版本及独立冷却。审查发现停用或发布新版可能漏掉在途引用，已按原发布版本检查排队、运行、待审和重试状态，人工重试重新锁定集合。AutomationFixtures 覆盖旧版运行保护。 |
| 事务、授权与兼容 | 修复后通过。发布和删除通过同一集合行锁串行处理。配置与事务由 Spring 服务装配。旧版可选字段保留默认行为。动作重放测试增加撤权后拒绝读取原结果，已完成的请求不重复提交。 |

## 联合验证

- JDK 25 执行 `mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+automationObjectSets+automationAdvanced+automationScheduler+savedObjectSets+workflowLineage+aipChatLifecycle+wikiLifecycle+actionLifecycle+logicLifecycle+linkLifecycle,*Workshop*Test,*Automation*Test,*Saved*Test,*Lineage*Test,CapabilityRegistryTest,PermissionInterceptionTest,EnumValueValidationTest,MenuManagementTest#migratesMenuTreeAndDescriptions,*Chat*Test,*Wiki*Test,ModelGatewayTest,*Logic*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,OpenApiContractTest" "-Dsurefire.failIfNoSpecifiedTests=false" package`，专项 170 项通过，无跳过。使用隔离 PostgreSQL，包含 12 项 AccessManagementTest 流程及 Flyway 迁移。
- `pnpm --dir frontend exec playwright test --config playwright.config.ts automate.spec workshop-runtime.spec wiki.spec aip-chat.spec lineage.spec object-explorer.spec object-actions.spec` 通过 49 项。血缘画布在初次测量端口时触发重复尺寸通知，已给出卡片和连接端口的初始尺寸。增加浏览器错误监听断言后，两项血缘用例连续两次通过。使用 Chrome 和模拟 HTTP 响应。
- `pnpm --dir frontend check:contract`、`build`、`typecheck:e2e`、`format:frontend:check` 通过。生产构建提示部分资源超过 500 kB，Element Plus 的 Sass 存在弃用警告。
- `python scripts/check-boundaries.py`、`python scripts/check-deployment-artifacts.py` 和 `git diff --check` 通过。检查覆盖模块依赖、事务归属、102 个迁移版本和 78 张表的审计分类。
- 未验证外部模型服务、客户存量库迁移、生产规模并发及真实 Palantir 租户视觉对照。外部模型由测试替身提供，交互对照依据为设计中链接的公开文档。
