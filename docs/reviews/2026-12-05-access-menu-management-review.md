# 角色、菜单与权限配置交付复查

- 日期：2026-12-05
- 范围：角色增删改查、功能权限目录与角色授权、最小身份映射/成员、菜单配置/导航、工作台与共享安全入口。
- 依据：requirements/access.md、requirements/system.md、design/authorization.md、design/menu-authorization.md 与 standards 分篇规范。
- 结论：首期管理闭环通过；对象/字段/数据范围授权、Workshop 动态入口等扩展仍未实现，不纳入本次通过范围。

## 核对结果

| 检查 | 状态与证据 |
|---|---|
| 身份与准入 | 通过：issuer+sub授权，用户名仅选择展示；OIDC验证后登记但未授权仍拒绝；观察故障不建立会话 |
| 角色及权限 | 通过：CRUD/分页、版本条件写入、权限目录为代码声明；普通角色与管理员同源判定，无隐式通配 |
| 管理委派与管理员保护 | 通过：拒绝超范围授权及普通管理者分配管理员；内置角色不能修改/删除/停用；并发撤销保留至少一个本地管理员关联 |
| 撤权与并发 | 通过：固定授权事务锁后重新鉴权；菜单随后取得树锁；角色停用/成员撤销影响后续请求 |
| 菜单与导航 | 通过：受控入口，500项/8层、移动后代深度、环、父级、图标、版本、引用检查；停用父级与空目录过滤 |
| 事务审计 | 通过：角色权限快照及菜单前后状态与写入同事务，故障注入验证回滚；角色成功日志在事务提交后记录 |
| 数据库与生成 | 通过：PG18.7实际迁移V001—V004；public Schema及中文表/列元数据；typed jOOQ按模块生成，无跨模块持久层引用 |
| API与浏览器安全 | 通过：默认拒绝未实现入口、CSRF、401/403安全JSON、no-store；直接API/Service不可凭菜单显示或administrator字段放行 |
| 前端交互与异常 | 通过：CRUD/成员/授权、加载失败/重试、深链/404、窄屏、401清理、403不重试写入；unknown响应边界校验 |
| 格式与注释 | 通过：Spring Java Format、Prettier；Java类型概要/作者乌草坡/@since与参数说明；控制器controller、装配config |
| 模块及产物边界 | 通过：声明与源码import检查；前端包不互相引用业务包；独立dist/JAR，后端不内嵌页面 |

## 实际执行证据

- `mvn -q -B -Dmaven.repo.local=D:/maven/repository -f backend/pom.xml verify`：57项测试，失败0、错误0、跳过0。JDK25；Testcontainers通过临时 TESTCONTAINERS_HUB_IMAGE_NAME_PREFIX=docker.m.daocloud.io/ 拉取锁定digest镜像，未读取真实部署数据库凭据。
- `pnpm --dir frontend build`：应用及E2E类型检查与生产构建通过。
- `pnpm --dir frontend exec playwright test --config playwright.config.ts management.spec.ts`：4项通过，明确为模拟HTTP交互证据，含错开双403回归。
- `management-real.spec.ts`：在隔离PG与Nginx、真实Keycloak测试账号下通过；覆盖角色/权限/成员、菜单、版本冲突、隐藏导航后的合法深链、刷新与退出，并清理所建数据。
- 独立隔离脚本再验证缺CSRF拒绝、内置角色保护、目录循环、菜单旧版本、父目录停用；后端重启并更换初始化用户名后重复登录及管理闭环通过。临时数据库、容器、网络及凭据文件均清理，没有改动真实client/用户角色。
- `python scripts/check-boundaries.py`、源码持久层/前端业务import检查、`python scripts/check-deployment-artifacts.py`及`git diff --check`通过。
- 契约重新生成前后SHA256一致；前端格式检查通过；新增Java注释整理后格式及打包复验通过。

## 复查修复

1. 停用/取消注册的历史权限可能锁死角色清理：旧权限仅比较仍有效且仍注册部分，新授权仍严格限定委派范围，已补真实PG验证。
2. 两个并发能力请求错开403导致自动刷新循环：等待全部settle并跟踪在途刷新，100ms/200ms错开回归证明请求数量稳定。
3. 同来源同名重建身份显示歧义：选项及成员表显示只读稳定主体，组合key包含issuer与sub。
4. 菜单名称前后端长度不一致：统一80字并前端提交前检查。
5. 无数据库模式的503曾被错误类型限制：扩展受控错误状态范围并补验证；登录与CSRF失败响应统一code/message。

## 限制与不适用

- 正常管理需要业务PostgreSQL；login-local仅登录调试，管理功能失败关闭。
- 最后管理员保护指本地角色关联，不宣称已实时探测Keycloak侧账号可用性；上游身份停用仍遵循现有身份新鲜度契约。
- 没有执行生产容量压测、真实部署备份恢复或供应链全面扫描；不据此声称达成生产性能指标。
- 部分模块测试先行尝试被并行源码/格式与参数问题阻断，未取得有效的实现前业务红灯；只报告最终行为证据，不伪称全流程TDD。
- 未提交Git、未推送远程。
