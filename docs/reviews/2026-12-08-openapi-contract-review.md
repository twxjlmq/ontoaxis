# OpenAPI 文档与契约生成复查

- 日期：2026-12-08
- 范围：HTTP 对外结构与操作注解、springdoc 汇总、受保护文档入口、可复现契约及前端消费。MCP/CLI 仅记录接入方案，未增加新入口。

| 检查项 | 结果与依据 |
|---|---|
| 职责/依赖 | springdoc 3.2.1 运行时放 app，platform 仅引入 Swagger 注解3.0.0；无 access/system 直接依赖，无持久化变更；配置位于 config 包 |
| 契约来源 | 真实 Controller/VO 是唯一来源，session/management 两组覆盖当前33个HTTP操作；前端不手写模型副本，表单仅细化自身列表状态 |
| 文档质量 | 自动检查操作标识全局唯一、概要、字段含义、引用有效、实际API覆盖、分页泛型、可空父级和角色编码可选；隐藏身份/Servlet/CSRF框架参数与可信业务元数据 |
| 安全 | 文档及UI匿名请求401；现有登录、准入和CSRF保持；统一描述Cookie和写请求CSRF头；MCP路径继续关闭 |
| 可复现性 | 显式 generate:contract 更新快照与TypeScript，check:contract 只比较；无真实Keycloak/业务数据库依赖，不读取.local登录配置 |
| 后端 | 完整 clean verify 通过，168项测试、0失败、0错误、0跳过；最终文档/导入整理后相关契约测试和打包通过 |
| 前端 | pnpm --dir frontend build 通过，包含应用及e2e类型检查；受影响源文件Prettier检查通过 |
| 模块边界 | python scripts/check-boundaries.py 通过；无新增业务层权限检查 |
| 真实闭环 | 最新jar、隔离PG及独立Nginx，真实Keycloak登录后可读OpenAPI并加载Swagger UI；角色CRUD/授权/成员、菜单CRUD、CSRF/版本/内置资源保护、刷新及退出通过，后端重启后重复通过 |
| 注释与变更范围 | 新类型含作者乌草坡、@since 0.1.0、职责及参数说明；已清理新增未使用导入。现有AccessAuthorizationConfiguration仅修正格式，保持原逻辑 |

前端构建仍提示既有产物分块超过500kB，构建成功；本次不扩展为打包性能重构。没有其他待解决问题。在线文档使用、CSRF填写、关闭配置和Agent后续接入见[设计说明](../design/openapi-agent-integration.md)。
