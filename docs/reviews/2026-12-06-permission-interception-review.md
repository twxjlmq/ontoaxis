# 功能权限拦截与动态菜单复查

- 日期：2026-12-06
- 范围：RequiresPermission、Spring 方法代理与事务顺序、管理 Service 入口、菜单入口契约、标准 Vue Router 配置、动态导航及当前设计说明。
- 依据：用户要求（拦截式权限、仅一份前端路由、按权限动态菜单）、后端/前端规范、设计原则、安全性能规范、验证交付规范，以及 coding-implementation 的交付复查循环；具体实现和命令以本项目规范为准，不套用其他项目目录。

| 检查项 | 结果与证据 |
|---|---|
| 权限能力复用与依赖 | platform 公开 RequiresPermission/PermissionEvaluator，PermissionAdvisor 复用既有 Spring AOP；access 的 AuthorizationService 提供实时决策。没有新增第三方依赖、HTTP 安全链或 platform 到业务模块反向依赖 |
| 入口覆盖与职责 | 角色、权限、成员、身份目录查询、菜单管理公共方法均声明权限；PermissionInterceptionTest 强制覆盖所有当前公开管理入口，排除可信身份观察和本人导航。Controller/业务服务无主动 requirePermission 调用 |
| 代理方法解析 | 实现方法优先、接口回退；接口代理、类代理实际调用通过。新增注解、SPI、advisor、配置均有中文概要、作者及 since 0.1.0；实现方法不添加 inheritDoc 占位注释 |
| 事务与撤权 | 事务 advice order=0、权限 order=100；测试断言事务内先锁定授权再查权限，拒绝无事务写入，重复调用读取实时授权；拒绝发生在目标方法之前 |
| 业务边界 | 保留委派范围、内置角色、最后管理员、CAS/幂等、菜单树锁、成功审计同事务。首次初始化/可信观察/启动同步不要求尚不存在的管理员权限；原有可信来源和锁保持 |
| 失败关闭 | 未登录、无权限、缺失授权实现、非法编码及无事务写注解均拒绝；功能拦截不宣称已实现对象/字段/范围授权 |
| 路由单一来源 | apps/ontoaxis-web/src/router/index.ts 唯一定义 name/path/component/meta；移除临时 page-entries。导航、恢复入口按 name 跳转，不重复写 path；未知路由无链接，缺失权限元数据不开放受保护页面 |
| 动态菜单 | 数据库仍保存名称、目录、排序、启停及 entry_code；后端用当前授权过滤导航。MenuManagementTest 验证父级隐藏和实时权限；新增浏览器测试验证名称刷新、命名路由跳转、撤权后导航及页面隐藏 |
| 契约与序列化 | 后端 NavigationEntry 移除 path，OpenAPI、生成类型、前端解析与测试 fixture 同步。菜单表和种子无结构修改，不需重建数据库 |
| 格式与文档 | Spring Java Format、前端 Prettier 检查通过；修正导入分组及文档“显式鉴权/尚无注解”的旧状态，区分当前功能注解和未来资源表达式。没有包含密钥的新增配置或日志 |
| 后端全量验证 | Maven verify：94 项测试，失败0、错误0、跳过0；PostgreSQL 18 隔离容器覆盖并发、回滚、初始化与菜单规则。纯导入清理后补跑8项权限代理测试通过 |
| 前端验证 | pnpm build（含应用与测试类型）、最终 typecheck:e2e 和格式检查通过；management.spec.ts 共6项浏览器测试通过。前端热更新服务已实际加载新路由，无需后端打包 |
| 真实集成 | 临时独立 Nginx + 后端 + 隔离 PostgreSQL，真实 Keycloak 登录及已存管理浏览器用例通过；后端重启再次通过。未修改现有开发库或真实 Keycloak 配置 |
| 自动边界检查 | scripts/check-boundaries.py 全部通过，新增禁止业务服务主动调用功能门禁规则；源码规则只作补充，不替代真实代理测试 |

已修复并复验：导航链接可空路径类型错误（改为标准命名路由后消除）；测试格式、导入分组及前后端入口 path 重复；当前说明与资源权限未来示例混淆。

非本次范围：对象实例/数据范围/字段授权、动态 Workshop 页面发布。现存前端包体积提示及开发模式 ResizeObserver 提示仍可见，浏览器断言全部通过；本次未调整分包或布局策略；不宣称已完成这些能力。没有新增表或持久化实体，不需新增 SQL 脚本。

本次证据：.local/permission-verify-final.log、.local/permission-review-test.log、.local/permission-front-build.log、.local/permission-front-check-final.log、.local/permission-browser.log、.local/permission-real.log（本地忽略文件，不提交）。代码尚未提交。
