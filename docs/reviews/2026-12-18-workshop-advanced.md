# Workshop 高级布局、变量及事件交付复查

范围是 [W02、W04—W06、W08](../design/workshop-checklist.md) 的本轮增量和同一类型内的对象集合查询。参照[技术选型](../OntoAxis_技术选型.md) §3、§11、[项目验证规范](../standards/verification.md)及[编辑器设计](../design/workshop.md)。布局、变量及事件编辑、后端契约并行开发，独立审查员只读检查引用、权限、布局、计算和生命周期，集成方修复并回归。

| 项目 | 结果 | 验证依据 |
|---|---|---|
| 兼容和结构校验 | 通过 | WorkshopInteractionTest 覆盖省略新增字段的旧定义、快照往返、布局层级、跨页事件、变量依赖循环、类型和集合复杂度，验证可写变量与静态函数入参隔离 |
| 布局与导航 | 修复后通过 | Chrome 新标签页创建子分区、设置条件和默认折叠、配置弹窗和尺寸。关闭弹窗回写状态变量并隐藏绑定分区，重新预览恢复初值 |
| 变量和事件 | 修复后通过 | 编辑转换、插入变量、排序保存并预览。手动选行、赋值、打开抽屉和跨页选择联动。复核文本仅展开一次并限制总长，保存前定位不合法的事件目标，主动重算会使标量缓存失效 |
| 集合与授权 | 修复后通过 | WorkshopFixtures 在隔离 PostgreSQL 中创建两个实例，按每页一条验证并集总数、交集和差集。无效后缀与不可用属性返回 422。浏览器验证首次展示组件卸载后，修改源范围仍提交正确的差集条件。监听归属工作区，失效请求通过 AbortController 取消 |
| 事务和存储 | 通过 | 发布、回退及审计继续复用原有事务与发布快照。查询条件和分页统计共用授权范围，按参数绑定谓词组合。未引入跨模块表访问或新的迁移 |
| 构建与契约 | 通过 | Maven 定向 92 项通过，Chrome 11 项通过，OpenAPI 与生成类型一致，生产构建、类型检查、依赖边界、部署产物、差异检查通过。构建仍提示 Sass 弃用及分块大小 |
| 生产和外部比对 | 未验证 | 浏览器用模拟接口，服务端使用测试容器。未连接生产身份源、未对生产规模的数据压测、未在 Palantir 租户中逐屏比对。动作表单复用原有提交结果，未联调外部审批流程 |

## 执行命令

使用 JDK 25、pnpm、本地 Vite 与 Chrome，在项目根目录执行。

```powershell
pnpm --dir frontend generate:contract
pnpm --dir frontend check:contract
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+actionLifecycle+logicLifecycle,*Workshop*Test,*Automation*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
pnpm --dir frontend build
pnpm --dir frontend exec playwright test --config playwright.config.ts workshop --timeout=60000 --output=test-results/wks493a-final
python scripts/check-boundaries.py
python scripts/check-deployment-artifacts.py
git diff --check
```
