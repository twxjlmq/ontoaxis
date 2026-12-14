# Spring 装配、授权与管理功能复查

按[验证与交付](../standards/verification.md)、[后端规范](../standards/backend.md)和[模块边界](../adr/0037-core-web-basic-modules.md)复查现有登录、授权、角色、菜单和工作台。未增加业务模块、数据库迁移或对外接口。

## 复查结论

| 范围 | 结果 | 依据 |
| --- | --- | --- |
| 条件装配与事务 | 修复后通过 | 用独立配置启动打包后的应用，发现无数据源时权限配置仍开启事务代理，启动同步因缺少事务管理器失败。改由 Spring Boot 自动配置事务，JPA 可用时才注册同步任务。重新启动成功，契约测试移除权限目录替身，PostgreSQL 测试通过启动任务执行同步。 |
| 入口授权 | 通过 | PermissionInterceptionTest、AccessManagementTest 和 AuthorizationDeltaTest 验证代理顺序、嵌套与异常恢复、目标变化、撤权和权限委派。保留敏感角色委派时对目标权限的复查，业务层继续核对受保护版本。 |
| 数据访问与并发 | 通过 | PostgreSQL 集成测试覆盖数据范围跨批查询、身份字面搜索与分页、角色和菜单并发、首次初始化、事务回滚及提交后审计隔离。成员增删保留幂等性，不推进角色权限集合版本。 |
| 接口与前端 | 通过 | OpenAPI 和 TypeScript 生成结果一致。管理端和工作台复用菜单分组逻辑，浏览器测试覆盖授权、菜单恢复、路由、窄屏和错误状态。 |
| 模块边界 | 通过 | 在内存中分别加入 11 个违规样本，检查脚本均拒绝。样本包括双向跨模块导入、业务服务直接使用 JPA、私有方法事务、手工创建仓储、业务类注册 Bean 和权限配置强制开启事务。 |

## 验证命令与限制

- `mvn -o -f backend/pom.xml clean verify` 使用 JDK 25 和 PostgreSQL 18 Testcontainers，207 项通过，无跳过。
- `pnpm --dir frontend test:web` 通过 7 项。`pnpm --dir frontend format:frontend:check`、`pnpm --dir frontend build` 和 `pnpm --dir frontend check:contract` 通过。构建仍提示部分 JavaScript 分块超过 500 kB。
- `pnpm --dir frontend exec playwright test --config playwright.config.ts --output test-results/refactor-browser` 使用本地预览和隔离的后端进程。48 项通过，其中 47 项使用模拟接口，未关联的授权回调经打包后的 Spring Security 链验证，未建立会话。缺少专用测试账号，真实 Keycloak 登录退出与管理员操作两项未验证。
- `python scripts/check-boundaries.py`、`python scripts/check-migrations.py`、`python scripts/check-deployment-artifacts.py` 和 `git diff --check` 通过。
