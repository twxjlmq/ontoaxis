# Workshop 双轴、多图层及日期时间区间复查

## 范围

对照 [Workshop 需求](../requirements/workshop.md) 和[功能清单](../design/workshop-checklist.md)，检查图层配置、快照兼容、对象属性访问与联动、时间精度、契约生成和前端交互。沿用现有组件、聚合与变量绑定，无需迁移应用表。

## 独立审查与修正

- 切换度量属性时保存原来的数值轴。设计器回归覆盖新增、移除图层及发布重开。
- 用真实分组键区分空值和文字「（空）」，避免显示标签相同导致数据点或筛选目标错位。
- 应用日期时间区间时，仅重新解析编辑过的端点。覆盖保留毫秒及夏令时回拨期间的原始偏移量。

## 验证

- 后端定向测试 104 项通过，无跳过。隔离 PostgreSQL 上通过 MVC 请求验证纽约回拨时两次 01:30 的先后关系，以及截止时刻前移 1 毫秒对明细和聚合的影响。
- Workshop 浏览器回归 26 项通过，覆盖图层切换、双轴负值与缺失值、图例、键盘操作、分层联动、日期时间精度与时区。浏览器使用模拟接口，未连接生产环境。
- 前端构建、类型检查及 OpenAPI 与 TypeScript 契约一致性检查通过。跨层聚合请求不保证同一数据库快照。

```powershell
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+actionLifecycle+logicLifecycle,*Workshop*Test,*Automation*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
pnpm --dir frontend check:contract
pnpm --dir frontend build
pnpm --dir frontend exec playwright test --config playwright.config.ts workshop --timeout=60000
```
