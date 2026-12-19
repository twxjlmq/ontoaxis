# Logic 对象集合与 Workshop 函数绑定复查

复查范围包括 [Logic 集合入参](../design/logic.md#对象集合入参)、[Workshop 绑定](../design/workshop.md#函数的对象集合参数)、对象查询与 Automate 的函数版本选择。对照 Palantir 公开文档中的对象集合分组、分段和函数图层交互。未使用 Palantir 租户进行逐屏比对。

## 实现与独立审查

- Logic 的集合输入独立于普通常量和输出，集合运算复用对象模块的权限检查和分页前统计，未新增业务表或将明细复制到函数。
- 函数组件与图层复用参数配置及执行入口。核对草稿、发布快照、函数版本、对象类型、可见属性和派生集合的运算结构。接口保留旧版无集合参数的调用方式。
- 审查后修正仅用于函数的集合在刷新时重复查明细的问题。Automate 暂不提供集合绑定，选择不兼容版本时提前提示。已回归这两个场景。

## 验证结果

- JDK 25 定向 Maven 测试通过 121 项，无失败或跳过。隔离 PostgreSQL 下验证 Logic 关键词、空关键词与缺参，Workshop 计数、差集、空选择、每页一条时取得两个分组，以及错误类型、缺失或额外集合、非法运算结构的拒绝。
- Chrome 使用模拟接口验证 Workshop、Logic、Automate 共 54 项，全部通过。覆盖选择类型、配置计算、绑定与新建集合、保存重开、选择联动、清空、翻页及旧配置。浏览器未连接真实后端或生产数据。
- OpenAPI 重新生成与契约一致性检查、前端类型检查和构建、项目边界、部署产物及差异空白检查通过。构建仍提示 Sass 旧接口弃用及部分包超过 500 kB。
- 集合统计最多 500 组，仍受 Logic 单值 8192 字符限制。固定版本不冻结实例或授权，重新执行样例时需考虑可见数据变化。未做大规模并发压力测试。

## 复验命令

在项目根目录执行。浏览器回归使用已启动的前端开发服务。

```powershell
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+actionLifecycle+logicLifecycle,*Logic*Test,*Workshop*Test,*Automation*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
pnpm --dir frontend check:contract
pnpm --dir frontend build
$env:ONTOAXIS_TEST_BASE_URL='http://[::1]:5175'
pnpm --dir frontend exec playwright test --config playwright.config.ts workshop logic-functions automate --timeout=32000
python scripts/check-boundaries.py
python scripts/check-deployment-artifacts.py
git diff --check
```
