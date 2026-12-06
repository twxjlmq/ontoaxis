# 前端技术基础包更名复查

## 范围与职责

按用户确认，将frontend/packages/kernel改为frontend/packages/platform，包名改为@ontoaxis/platform，测试入口改为test:platform。迁移原源码与测试，不新增另一套实现或旧包兼容壳。应用/业务包依赖、import、边界检查、README、当前设计/需求/规范/SOP同步，锁文件由pnpm重建。

后端ont-core与ont-platform未改。前端contract对应各模块公开生成契约，不再简单标注对应后端core；前后端platform表示相近技术职责，不共享源码/运行时。四个基础包保持平铺，未将UI/renderer放入platform目录。ADR-0021解释更名，历史ADR/计划/复查保留当时名称，当前规范与代码使用新名称。

## 检查结果

- 目录使用原地Rename-Item，实际绝对父目录核对位于预期frontend/packages，目标原本不存在；没有覆盖其他目录，旧包目录已不存在。
- 静态扫描当前源码、工作区manifest、pnpm锁文件、脚本和活动文档无旧名称；package.json名称与目录一致，边界检查约束基础包完整及包名对应关系。
- pnpm install更新链接及锁文件，install --frozen-lockfile --ignore-scripts通过；未手改生成锁文件，未沿用旧包名的转发实现。
- pnpm test:platform的6项Axios/CSRF/错误/超时取消/地址边界测试通过；前端应用与E2E类型检查及生产构建通过。
- 独立5187端口运行management.spec.ts，5项页面交互通过，含CRUD、授权/成员、菜单、401/403及增量授权；本次临时开发服务已关闭。
- Prettier、check-boundaries.py、check-deployment-artifacts.py、git diff --check及更新文档本地链接检查通过。README前端依赖图节点更名后仍指向同一平台能力，不增加嵌套层级。

本次仅包命名与引用变化，没有后端或HTTP行为变更，不重复后端全量或真实Keycloak回归，也不宣称本次执行过它们。生产构建原有大包提示、开发服务ResizeObserver提示仍存在，本次未扩大范围处理。没有操作原业务数据库、未提交代码；此前未提交的控制器、功能目录与Axios调整完整保留。
