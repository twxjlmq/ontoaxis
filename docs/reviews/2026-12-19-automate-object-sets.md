# Automate 的 Logic 对象集合绑定复查

依据 [AUT-02、04、05](../requirements/automation.md)、[集合绑定设计](../design/automate-extensions.md#函数的对象集合入参)和 [Logic 输入约束](../design/logic.md#对象集合入参)复查。交互参考 [Palantir 对象集合条件](https://www.palantir.com/docs/foundry/automate/condition-objects)对效果开放条件输入的方式，沿用本项目现有向导。未在 Palantir 租户逐屏验证。

## 交付范围与独立审查

- 单函数与多步编排复用原有绑定映射和固定版本校验。普通值与集合分别传入 Logic，触发取样与集合查询共用相同的属性条件。类型由已发布函数声明，调用权限限于受信任的服务端入口。没有新增迁移、依赖或接口字段。
- 向导按签名过滤集合来源，保留显式选择。更换版本、触发器、类型及重新打开时检查旧值。标量数量表示首次取样，普通文本按现有规则转义。
- 独立审查指出，定时和数据集触发也可能需要对象权限，审批或重试恢复时不能只依赖首次计算时的授权。已增加规则级实时权限检查，多步执行恢复函数输出前复核类型和聚合属性。复查通过。

## 验证证据

- JDK 25 定向测试 129 项通过，零失败、零跳过。包括 28 项自动化模块测试及应用层的调度、审批和规则执行回归。隔离 PostgreSQL 配合 MVC 验证事件对象取一条、定时规则取两条、非法来源和类型拒绝。审批前取样一条，等待期间新增一条，另有一条不匹配筛选。放行后函数以当前匹配数减去首次计数，得到一并触发条件通知。
- Chrome 模拟接口首轮一项审批重排用例超时。代码稳定后重跑 Automate、审批与 Logic 全部 20 项通过，包含多参数、保存重开、类型读取失败后重试、版本切换和 720 像素深色界面。未将 Chrome 连接到生产环境或真实后台。
- Maven 打包、OpenAPI 契约测试、前端类型检查和构建、修改文件格式检查、边界及部署产物检查通过。前端构建仍有 Sass 弃用与部分包大于 500 kB 的提示。
- 当前集合按步骤执行时的权限和数据计算，未保存历史成员快照。此次未增加集合成员进出事件、逐对象批量调用或新的调度机制。

## 复验命令

在仓库根目录执行，浏览器测试前启动本地开发服务。

```powershell
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+automationObjectSets+automationAdvanced+automationScheduler+actionLifecycle+logicLifecycle,*Logic*Test,*Workshop*Test,*Automation*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
pnpm --dir frontend build
$env:ONTOAXIS_TEST_BASE_URL='http://[::1]:5175'
pnpm --dir frontend exec playwright test --config playwright.config.ts automate.spec automation-approval logic-functions --timeout=32000
python scripts/check-boundaries.py
python scripts/check-deployment-artifacts.py
git diff --check
```
