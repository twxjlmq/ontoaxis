# HTTP 权限注解目录复查

- 日期：2026-12-08
- 范围：RequiresPermission.label、Controller 声明收集、目录初始化与数据库同步；不改变接口地址、角色授权结构、前端路由或数据库结构。

| 检查项 | 证据与结果 |
|---|---|
| 单一声明来源 | 实际 Controller 映射方法统一声明 value、label；移除配置类权限清单及 ModuleCapabilityProvider、NavigationEntry。相同编码同名合并、冲突拒绝 |
| 生命周期与代理 | 全部单例装配后扫描，不提前创建 Controller；测试覆盖懒加载、接口映射及 JDK 代理原始类型元数据，真实管理接口验证现有代理装配 |
| 同步安全 | 真实 PG 测试覆盖名称刷新、ID 和停用状态保留、重复同步及普通角色授权不变；内置 system_admin 仅补齐声明且已启用的权限 |
| 职责与规范 | Controller 声明、platform 收集元数据、system 持久化、access 执行鉴权；未向业务 Service 添加安全上下文或鉴权判断；注释和显式导入按项目规范复查 |
| 完整构建 | backend/pom.xml 的 Maven clean verify 通过，166 项测试，0 失败、0 错误、0 跳过 |
| 模块边界 | python scripts/check-boundaries.py 通过 |
| 实际部署闭环 | 使用最新打包产物、隔离 PostgreSQL 和独立 Nginx，真实 Keycloak 登录、角色 CRUD/授权/成员、菜单 CRUD、停用父导航、页面刷新和退出通过；后端重启后重复通过 |
| 文档一致性 | 权限设计、菜单实现、后端规范及验证要求已同步；旧计划标记为历史方案 |

前端未修改，不重复执行无关的前端构建。无数据库结构或迁移脚本修改，无需重建数据库。复查未发现待解决问题。
