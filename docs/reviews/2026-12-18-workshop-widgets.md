# Workshop 组件库扩充复查

范围为 WKS-01、02、04 的设计器、运行组件、对象聚合与选择范围。参见[组件清单](../design/workshop-checklist.md#组件库增量)与[设计](../design/workshop.md#组件库扩充)。后端、设计器、运行控件分工开发，独立审查代码规范、引用边界与交互风险，集成后复验。

| 项目 | 结论 | 依据 |
| --- | --- | --- |
| 编辑与发布 | 通过 | 复用变量引用、事件编辑、发布校验和快照。检查组件种类和配置匹配、变量类型与可写性、多选结果的唯一写入者和循环引用。浏览器验证组件搜索、选项编辑、按钮事件保存、旧模板、预览及发布 |
| 选择与输入 | 修复后通过 | 审查发现刷新时可能将跨页选择替换为首行、隐藏的下拉选项影响空状态、按钮重名可能复用节点。修正后回归跨页选择、刷新、空搜索结果、清空、多选关闭触发、十进制输入及按钮条件 |
| 透视与图表 | 修复后通过 | 排除明细分页和排序引起的重复聚合。浏览器检查透视表交换行列、图表数据、明细翻页请求数和显式刷新。旧柱状图保持原来的当前页范围 |
| 授权与存储 | 通过 | 复用对象服务访问校验与 jOOQ 过滤条件，不增加实例副本、数据表或独立事务。隔离 PostgreSQL 的 MVC 用例验证指定标识与检索条件交集、显式空集、一维和二维分组、五种聚合、隐藏字段拒绝 |
| 工程检查 | 通过 | 后端定向测试 97 项，Chrome 模拟接口 Workshop 用例 17 项，前端构建、OpenAPI 生成和一致性检查、边界、部署产物与差异空白检查 |
| 生产环境和外部比对 | 未验证 | 未接入 Palantir 私有租户逐屏比对。浏览器使用模拟接口，未进行生产身份源联调、生产规模的高基数压测或全设备验证 |

## 复验命令

在项目根目录使用 JDK 25、pnpm、本地 Vite、Chrome 和测试容器执行。

```powershell
pnpm --dir frontend generate:contract
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+actionLifecycle+logicLifecycle,*Workshop*Test,*Automation*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
pnpm --dir frontend check:contract
pnpm --dir frontend build
pnpm --dir frontend exec playwright test --config playwright.config.ts workshop --timeout=60000 --output=test-results/wks6b79-all
python scripts/check-boundaries.py
python scripts/check-deployment-artifacts.py
git diff --check
```
