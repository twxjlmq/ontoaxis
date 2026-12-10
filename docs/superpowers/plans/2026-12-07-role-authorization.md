# Role Authorization Implementation Plan

> For agentic workers: use focused independent tasks and review together against the shared contract.

Goal: 角色通过菜单组织功能授权，并配置五种可执行数据范围，候选来自Keycloak。
Architecture: access持有角色数据范围与目录出站接口，system提供只读菜单目录的公开能力，app组合API，前端按功能拆组件。无跨模块读表，不动已有未提交改动。
Spec: docs/design/sysRole-data-scope.md

- [x] 固定契约、版本、数据归属及范围合并规则；更新OpenAPI生成类型。
- [x] 目录任务：Keycloak只读Admin REST适配器、独立client_credentials、用户分页、部门树与成员关系、超时/缺省/404测试及配置模板。
- [x] 后端任务：每表一脚本、sysRole scope仓储/管理/写入审计、范围解析与jOOQ条件、菜单授权目录接口，使用隔离PG验证。
- [x] 前端任务：授权弹窗三个Tab，菜单树组织同一权限来源；数据范围与远程用户/部门选择拆组件，错误/重试、版本、管理员只读。
- [x] 集成：契约生成一致、Java格式/verify、前端build、针对性Playwright、边界检查、视觉与安全复查。
- [x] 配置：完成可审阅的最小只读Keycloak client设置说明；真实环境需要的管理员授权按既有授权范围核实，不默用网页登录secret。

Global constraints: Java作者乌草坡/@since0.1.0；frontend4空格和项目Prettier；不调用coding-implementation；不提交或覆盖已有工作；不重置真实数据库；新DDL与中文注释一致；数据权限不声称覆盖尚未实现的业务模块。
