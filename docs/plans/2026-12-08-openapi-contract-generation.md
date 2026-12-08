# OpenAPI 契约生成实施计划

用户已确认：补充对外 VO、Controller 文档注解，app 汇总 OpenAPI，前端类型由契约生成；MCP、CLI 本次记录接入方案，不实现新入口。

1. app 引入与 Boot 4.2 匹配的 springdoc 3.2.1，platform 暴露所需文档注解依赖；配置统一版本、session Cookie 安全声明和 session/management 分组。
2. 实际 HTTP 请求/响应 VO、公共响应及嵌套对外对象补齐 Schema；Controller 补齐 Tag、稳定唯一 operationId、说明及参数描述。保留 HTTP、权限、事务及 JSON 行为。
3. 使用无外部身份平台/数据库依赖的完整 MVC 测试上下文生成两份快照，验证路由覆盖、名称唯一、泛型分页、必填/可选/空值及隐藏框架参数。正常测试对比快照，显式更新参数才写入源文件。
4. 从快照生成 TypeScript，提供生成与只检查命令；前端适配生成类型名称，不维护第二份 Schema。文档页面需要登录，Swagger UI 支持既有 CSRF；MCP 拒绝策略保持。
5. 更新项目规范、使用说明及 Agent 接入设计，运行后端 clean verify、契约无差异检查、前端类型/构建、边界检查及真实登录回归，记录实际结果。

依赖依据：springdoc 官方兼容矩阵 https://springdoc.org/#_what_is_the_compatibility_matrix_of_springdoc_openapi_with_spring_boot 。Apache-2.0，已有选型，固定3.2.1；不引入新服务，不接入MCP Starter。
