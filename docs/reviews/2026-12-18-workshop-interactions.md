# Workshop 高级配置与组件联动复查

范围为 WKS-01、02、04 及对象查询。对照[功能清单](../design/workshop-checklist.md#高级配置和交互增量)和[设计](../design/workshop.md#高级组件配置与联动)。后端、选择控件、图表并行开发，独立审查规范和交互，集成后复验。

| 检查项 | 结果 | 证据及范围 |
| --- | --- | --- |
| 日期和字符串选择 | 修复后通过 | 修正窄卡片日期边框、只有一端日期仍应用条件和超长选项。浏览器覆盖日期初值和清空、无效区间、数组去重、动态候选、多选、赋值、重置、发布后重新打开 |
| 图表与联动 | 修复后通过 | 修正数值系列在明细翻页时重新聚合。验证增加系列后发布、按属性分段、缺失数据、图例与数据视图、键盘和点击联动、清除、明细翻页请求次数 |
| 引用和兼容 | 修复后通过 | 前端依赖图和保存校验覆盖选择器、图表、数组动态选项及集合运算组合成的环。后端校验变量类型、跨集合写入、日期初值、重复度量及属性可用性。保留原单选与单日期快照 |
| 授权和查询 | 通过 | 复用对象服务与参数化条件，不引入新仓储、表或事务。隔离 PostgreSQL 的 MVC 测试验证多选与日期区间交集、空数组拒绝、字段类型与可见性、明细和聚合一致、已发布配置读回与回退 |
| 工程检查 | 通过 | Maven 定向测试 101 项。Chrome 模拟接口先跑 Workshop 全部 20 项，新增设计器图表发布用例后重跑选择控件文件 3 项，合计 21 个不同用例。前端构建、测试类型检查、生成契约一致性、架构边界、部署产物与差异检查通过 |
| 生产与外部环境 | 未验证 | 浏览器使用模拟接口，未以生产身份源联调、压测高并发数据变更或在 Palantir 私有租户逐屏比对。多度量使用相同条件并行请求，未提供跨请求同一时点快照 |

## 复验命令

使用 JDK 25、pnpm、隔离测试容器和本地 Chrome。浏览器测试使用本地 Vite 的 5175 端口。

```powershell
pnpm --dir frontend generate:contract
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+actionLifecycle+logicLifecycle,*Workshop*Test,*Automation*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
pnpm --dir frontend check:contract
pnpm --dir frontend build
pnpm --dir frontend exec playwright test --config playwright.config.ts workshop --timeout=60000 --output=test-results/wka9a55-all
pnpm --dir frontend exec playwright test --config playwright.config.ts workshop-options --timeout=30000 --output=test-results/wka9a55-editor
pnpm --dir frontend typecheck:e2e
python scripts/check-boundaries.py
python scripts/check-deployment-artifacts.py
git diff --check
```
