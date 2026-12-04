# 基础模块详细设计索引

需求以[需求索引](../OntoAxis_需求文档.md)为准，本文仅作为实现设计入口，按任务加载，不默认读取全部文档。

| 设计 | 覆盖模块 | 读取场景 |
|---|---|---|
| [登录与 Keycloak 身份集成](foundation-identity.md) | platform、access；app/kernel 接入，system 保持通用管理边界 | OAuth2 Client/Login、回调、会话、CSRF、JWT/PAT 认证隔离、身份映射与退出 |

当前最小闭环实现及未覆盖范围见[登录实现说明](login-implementation.md)。

菜单、字典、参数、通知等继续按[system 需求](../requirements/system.md)及其关联契约实现；本次仅细化身份集成，不宣称其余能力已有详细接口设计。
认证方案变更见 [ADR-0010](../adr/0010-server-oauth2-client.md)，具体实现和版本兼容性仍需验证。

前后端构建、Nginx 统一入口、Docker/Compose 与独立更新见[独立部署说明](separate-deployment.md)。

首次管理员用户名引导、初始化状态表及事务边界见[系统首次初始化](system-initialization.md)。

功能权限编码、Service 注解、单资源/字段授权和数据范围查询的详细契约见[权限控制设计](authorization.md)。

菜单配置、当前用户导航、路由守卫和按钮能力见[菜单、路由与按钮权限](menu-authorization.md)。

角色 CRUD、成员选择、角色权限配置与菜单管理的首期落地范围，见[管理功能实现说明](access-menu-implementation.md)。
