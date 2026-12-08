# 权限注解精简交付复查

- 日期：2026-12-08
- 范围：RequiresPermission、功能授权统一请求快照、资源来源解析、角色敏感入口、菜单绑定规则及设计规范。
- 依据：[ADR-0031](../adr/0031-minimal-permission-annotation.md)、[后端规范](../standards/backend.md#requirespermission-的目标参数与数据范围)、[交付规范](../standards/verification.md)。

## 复查结果

| 检查项 | 结果与证据 |
|---|---|
| 注解参数 | 通过：反射测试限定 value、label、resourceId、dataProvider 四个属性；生产控制器及测试入口已移除旧属性。 |
| 数据来源选择 | 通过：ResourceDataProviderResolverTest 验证权限前两段匹配、显式优先、显式错误不回退、缺失/重复拒绝，以及 JDK/类代理。匹配阶段不读取业务记录。 |
| 数据范围与目标 | 通过：PermissionInterceptionTest 验证自动来源仍执行范围、错误目标和无目标的提供者配置拒绝、上下文异常清理。AccessManagementTest 通过真实 PostgreSQL/HTTP 验证五种范围、伪造归属拒绝、身份源隔离、撤权与归属变更冲突。 |
| 角色提权保护 | 通过：Controller 原生 PreAuthorize 调用 access 专用组件，保留委派上限、目标权限覆盖、管理员和可信身份源保护；AccessManagementTest 与 AuthorizationDeltaTest 验证实际拒绝。Service 未增加鉴权。 |
| 菜单绑定 | 通过：允许配置者绑定系统已有权限，创建/修改成功；断言其有效权限没有因此增加。角色实际授予权限仍受委派上限限制。 |
| 请求快照 | 通过：AuthorizationRuntimeContextTest 验证读写统一复用请求快照，结束清理，下一请求重读并拒绝已撤销权限；移除写入口独立刷新分支。 |
| 业务事务及版本 | 通过：通用拦截不强制写入版本或事务；原有业务版本、内置资源、最后管理员、并发和回滚测试继续通过。 |
| 依赖与源码 | 通过：check-boundaries 检查访问层无业务表读取，system/access 无直接依赖，无逐操作策略枚举、全局授权锁或事务存在性判断。局部 Spring Java Format 已执行；完整构建包含格式校验。 |
| 契约 | 通过：OpenAPI/TypeScript 一致性检查成功，HTTP 地址及响应结构不变。 |
| 真实浏览器 | 通过：临时 PostgreSQL、独立 Nginx 和真实 Keycloak 完成登录、角色及菜单操作、CSRF、版本/内置保护、导航、刷新和退出；后端重启后重复登录成功。 |

## 实际验证

- `mvn -f backend/pom.xml clean verify`：退出码0，183项测试，0失败、0错误、0跳过。
- `node frontend/tools/contracts.mjs --check`：退出码0，OpenAPI与TypeScript契约一致。
- `python scripts/check-boundaries.py`：通过。
- 本地隔离浏览器验证脚本：退出码0；运行仓库中的真实服务Playwright管理和工作台用例，完成后清理专用容器。没有重置实际开发数据库或修改身份平台配置。
- 调整文档的相对链接存在性检查：通过。

## 边界

当前角色、菜单为无所属人/部门的系统配置，可信提供者显式返回 dataScoped=false；普通资源默认true。业务模块后续接入时仍须提供可信资源事实并在数据库分页、统计及写入前应用范围，不能把本次单条拦截当作任意业务列表的自动过滤。

复查期间修复测试场景路由重复、原生方法授权异常类型预期和已删除注解属性引用。完整构建还发现已有 SupportLabelValueDescription 的格式不符合要求，仅对该文件执行格式化，未改动行为。
