# OpenAPI 文档与 Agent 接入

## 当前实现

Spring Boot 4.2 配合 springdoc 3.2.1。业务模块负责 Controller 和对外 VO 注解，app 汇总实际映射并提供 Swagger UI。内部 DTO、Model 不因存在于代码中就全部导出；只有实际 HTTP 契约需要文档元数据。

- 文档页面：后端地址 `/swagger-ui/index.html`。
- 全部接口：`/v3/api-docs`；分组：`/v3/api-docs/session`、`/v3/api-docs/management`。
- 文档与 UI 都要求已登录、已准入的浏览器会话。先从前端正常登录，再打开同一主机名下的后端文档地址；localhost 和 127.0.0.1 不混用。
- 写接口仍受原有 CSRF 与功能/数据权限保护。在 UI 中先调用 `/api/session/csrf`，将返回的 `data.token` 填入 Authorize 的 `csrfHeader`；Cookie 由同源浏览器携带。刷新或更换会话后重新取得 token，不把 token 写入文档快照或仓库。
- `ONTOAXIS_API_DOCS_ENABLED=false` 同时关闭在线 JSON/YAML 文档和 UI。关闭文档不影响业务 API；MCP 路径继续由原安全链拒绝。

## 注解职责

对外 VO 类和字段使用 `io.swagger.v3.oas.annotations.media.Schema`，记录含义、必填/可选、可空、枚举及适用的示例。必填是属性必须出现，可空是属性值能否为 null，二者分别描述。响应中固定输出的可空字段声明为必填且可空。Bean Validation 与业务规则执行实际校验，文档不能代替校验。

Controller 使用 Tag 分组；映射方法使用 Operation，显式填写稳定、全局唯一的 operationId 和概要。路径、查询参数补充 Parameter；分页对象展开为查询参数，不向客户端暴露 OidcUser、CsrfToken、Servlet、已校验入口上下文等框架参数。统一响应继承、分页和嵌套对象必须保留实际结构。

RequiresPermission 的 value 是授权编码，label 是权限目录名称；operationId 是客户端操作标识，summary 是接口说明。四者职责独立，不因文案修改改变授权编码，不从 URL 或方法名猜测权限。

## 契约生成与校验

```powershell
# 在项目根目录执行；环境中需有项目指定的 JDK、Maven、Node、pnpm
pnpm --dir frontend generate:contract
pnpm --dir frontend check:contract
```

运行配置和契约测试共同导入 `backend/app/src/main/resources/openapi.yaml`。分组路径和默认媒体类型由 springdoc 属性统一定义，`OpenApiConfiguration` 通过全局定制器处理所有分组的操作说明。

生成命令先在独立测试配置下装配实际 MVC 和 springdoc，再更新 `docs/contracts/session.openapi.json`、`management.openapi.json`，最后通过 openapi-typescript 更新 frontend/packages/contract 中的生成类型。测试使用离线 OIDC 客户端和真实的权限目录服务。无数据库时不装配目录同步任务，数据库写入和回滚由 PostgreSQL 集成测试验证。

普通 Maven test/verify 会验证 OpenAPI 与快照一致，不修改源文件；只有显式 `-Dontoaxis.openapi.update=true` 才更新快照。`check:contract` 同时比较 OpenAPI 和重新生成的 TypeScript，失败时不改文件，可直接用于 CI。接口或注解变更后，运行生成命令，审查快照及类型差异，再提交。禁止手写快照或直接修改生成类型来绕过失败。

契约只保留固定相对服务地址、公开模型和稳定元数据，不包含运行端口、数据库连接、client secret、身份 claims 或真实会话值。

## MCP 与 CLI 后续接入

OpenAPI 是共同的接口契约，不会仅凭 Schema 注解就自动提供新的通信协议。springdoc 官方已有将 HTTP 操作转换为 MCP 工具的 Starter；本次未引入或启用。CLI 可从 OpenAPI 生成 SDK，再封装业务命令。

未来接入时：

1. 按实际用途选择允许暴露的操作，使用稳定 operationId 映射工具/命令；Schema 提供参数和结果说明，不另建手工契约副本。
2. 单独实现适合 Agent 的身份认证及身份委托；现有浏览器 OAuth2 Client 会话不等于机器 API 凭据。遵循已有身份设计，不使用 Keycloak 管理员账户作为业务调用身份。
3. 调用真实 HTTP API 时沿用现有 Controller 权限拦截和业务校验；若选择直接调用服务，必须按非 HTTP 入口的具体场景实现授权，不能认为服务自行鉴权。
4. MCP/CLI 不越过访问控制、数据范围和审计；写操作按具体动作实现确认、幂等与版本语义。CLI 使用结构化 JSON、明确错误及退出码。
5. app 负责最终装配与安全链；AIP 负责其产品及工具场景，通用接口文档不依赖 AIP 或模型是否启用。落地时再决定适配模块，不预建空模块。

## 依赖依据

- [springdoc 官方兼容矩阵](https://springdoc.org/#_what_is_the_compatibility_matrix_of_springdoc_openapi_with_spring_boot)：Boot 4.2 对应 springdoc 3.2.1。
- [springdoc MCP 集成及安全责任](https://springdoc.org/#_mcp_support)。
- [OpenAPI Generator Bash 客户端](https://openapi-generator.tech/docs/generators/bash/)。

springdoc 为 Apache-2.0；Swagger Core/Annotations 为 Apache-2.0，Swagger UI 为 Apache-2.0。starter 固定3.2.1、注解固定3.0.0，与其 Swagger Core 版本一致。运行时组件仅在 app 装配，platform 只引入注解依赖；无新常驻服务。依赖可撤销但撤销须保留契约产物并调整生成入口，不影响业务持久化。
