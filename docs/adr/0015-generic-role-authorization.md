# ADR-0015：通用角色与权限授权模型

- 日期：2026-12-05
- 状态：统一角色模型保留；表名前缀和关联主键细节已由 ADR-0016 替代。以下保留原决策背景。

移除管理员专用授权表和 Repository，统一 public.access_role、access_subject_role、access_permission、access_role_permission。
内置 system_admin 是普通角色定义的一条预置记录；AdministratorService 保留语义入口，委托通用 RoleService，不维护独立持久模型。
初始用户名引导只创建身份角色关联，审计和初始化状态仍同一事务提交。
有效角色决定应用准入，具体功能须查询明确的角色权限关联；角色/权限停用即时生效，管理员没有隐式全资源绕过。
直接调整 V001 初始脚本，不增加兼容迁移。现有开发库按全新结构重建，历史复查记录保持当时事实。
范围为权限基础模型及内部服务，不同时交付完整角色 CRUD 页面、外部赋权 API 或资源范围策略。

表前缀与主键关联的现行决定见[ADR-0016](0016-system-table-ids-and-commands.md)，本文保留原决策背景。
