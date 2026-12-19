# Workshop 函数聚合、对数轴及散点图复查

对照 [Workshop](../requirements/workshop.md)、[Logic](../requirements/logic.md) 和 [Palantir XY Chart](https://www.palantir.com/docs/foundry/workshop-widgets/xy-chart/)，检查图层来源、单层配置、轴显示和选择行为。沿用 Logic 内置计算块、Workshop 保存快照及函数执行入口，复用原有图层、图例、选择和数据视图。未新增数据库表、事务或第三方绘图库。

## 独立审查与修正

- 普通函数和图层共享参数编辑。修正参数来源切换、固定值连续输入失焦和版本名称显示，改为通过事件更新父级绑定。
- 切换或新建对象来源时清除旧属性参数。函数图层引用的静态变量同样参与删除检查和写入限制。
- 函数为主层时，附加对象层仍需一致的横轴类型。对数非正值和无法定位的横轴值显示略过提示，表中保留原值。
- 后端按应用快照复核函数版本、输入、可见属性和返回类型。核对旧函数请求及自动化布尔条件的兼容性。

## 验证结果

- JDK 25 下定向 Maven 测试 116 项通过，无跳过。覆盖隔离 PostgreSQL 下的发布与执行、非法层号、二维及三维聚合、重复键、输入长度和输出预算。
- Chrome 使用模拟接口运行 Workshop 和 Logic 共 42 项测试，全部通过。覆盖发布重开、键盘与鼠标、窄屏、混合图层、无对象选择、空结果与失败重试。未对生产数据或 Palantir 租户作联调。
- 前端构建、类型检查及接口契约校验通过。构建器报告部分包超过 500 kB 的提示。

```powershell
mvn -o -f backend/pom.xml "-Dtest=AccessManagementTest#workshopLifecycle+automationLifecycle+actionLifecycle+logicLifecycle,*Logic*Test,*Workshop*Test,*Automation*Test,PublishedAppReferencesTest,ObjectTypeServiceTest,ObjectSetReaderTest,DefaultActionExecutionServiceTest,MenuManagementTest#migratesMenuTreeAndDescriptions,CapabilityRegistryTest,OpenApiContractTest,PermissionInterceptionTest,EnumValueValidationTest" "-Dsurefire.failIfNoSpecifiedTests=false" package
pnpm --dir frontend check:contract
pnpm --dir frontend build
pnpm --dir frontend exec playwright test --config playwright.config.ts workshop logic-functions --timeout=32000
python scripts/check-boundaries.py
python scripts/check-deployment-artifacts.py
```
