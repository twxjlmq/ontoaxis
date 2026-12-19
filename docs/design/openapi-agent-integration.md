# OpenAPI 文档与 Agent 接入

## 当前实现

Spring Boot 4.2 配合 springdoc 3.2.1。业务模块负责 Controller 和对外 VO 注解，app 汇总实际映射并提供 Swagger UI。内部 DTO、Model 不因存在于代码中就全部导出；只有实际 HTTP 契约需要文档元数据。

- 文档页面：后端地址 `/swagger-ui/index.html`。
- 全部接口：`/v3/api-docs`；分组：`/v3/api-docs/session`、`/v3/api-docs/management`。
- 文档与 UI 都要求已登录、已准入的浏览器会话。先从前端正常登录，再打开同一主机名下的后端文档地址；localhost 和 127.0.0.1 不混用。
- 写接口仍受原有 CSRF 与功能/数据权限保护。在 UI 中先调用 `/api/session/csrf`，将返回的 `data.token` 填入 Authorize 的 `csrfHeader`；Cookie 由同源浏览器携带。刷新或更换会话后重新取得 token，不把 token 写入文档快照或仓库。
- `ONTOAXIS_API_DOCS_ENABLED=false` 同时关闭在线 JSON/YAML 文档和 UI。关闭文档不影响业务 API，MCP 由单独开关控制。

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

## MCP 工具

通用模块职责、模型调用及工具扩展步骤见 [ADR-0049](../adr/0049-shared-llm-mcp.md)。

按 [ADR-0048](../adr/0048-stateless-mcp.md) 设置 ONTOAXIS_MCP_ENABLED=true 并重启。外部非浏览器客户端使用预先签发的 Bearer，按 JSON-RPC 向 /mcp 发送 POST，Content-Type 为 application/json，Accept 同时包含 application/json 和 text/event-stream。先 initialize，再 tools/list，按返回的工具输入约束发 tools/call。服务无状态，每次请求都要携带凭据。不支持浏览器 Origin、压缩或超过 64 KiB 的请求。

| 工具 | 委派权限 | 范围 |
|---|---|---|
| list_object_types | object:type:read、object:instance:read | 按名称或编码搜索本人可浏览的类型，仅返回标识、编码、名称和版本 |
| describe_object_type | 同上 | 按类型标识查询当前可见的属性编码、名称和数据类型 |
| query_objects、get_object、aggregate_objects | 同上 | 列表、指定对象详情、计数或按一至两个明文属性分组统计 |
| list_link_types、query_links、get_linked_objects | 对象查询权限、object:link:read | 按端点类型查关联类型，按关联类型及起点查可见关系和对端对象 |
| search_knowledge、read_knowledge | wiki:article:read | 按生效词条标题搜索，按发布版本读取摘录，保留原来源授权 |
| list_functions、describe_function、run_function | logic:function:read、logic:function:execute | 查询已发布只读标量函数、查看签名、按固定版本调用 |
| list_action_types、describe_action_type、preview_action | 个人令牌、关联查询权限、object:action:read、object:action:execute | 发现动作、查看签名和预检，不能提交 |
| execute_action | 个人令牌、预检所需权限及 mcp:action:execute | 先申请，用户在浏览器确认后按动作审批规则执行 |

只授予实际需要的范围。修改角色、撤销或轮换凭据后重新验证，不支持由调用方传入身份。查询对象示例参数为 typeId、query 和 page，其中仅 typeId 必填。目录不可见的工具不能通过直接指定名称访问。

### 第三方智能体接入

使用支持自定义 Bearer 凭据和无状态 HTTP 的服务端客户端，地址为 `https://<站点>/mcp`。按 [MCP 传输规范](https://modelcontextprotocol.io/specification/2025-11-25/basic/transports)完成握手，调用时使用协商后的协议版本。令牌放在请求头，不写入提示词。机器凭据使用专属应用和服务账号。以个人身份委派时使用可撤销的最小范围个人令牌。服务端不会接收工具参数中的用户身份。

个人令牌只申请对象类型和实例读取时可调用五个工具，下列三个请求展示一次查询。示例为 [tools/call](https://modelcontextprotocol.io/specification/2025-11-25/server/tools) 的 params，每次取返回结果 content 中的 JSON 文本。前一条结果的实际 id 替换示例中的占位符。每页最多十项，page 从 1 开始。类型和属性目录都支持分页。

```json
{"name":"list_object_types","arguments":{"query":"订单","page":1}}
```

```json
{"name":"describe_object_type","arguments":{"typeId":"<上一步返回的类型 id>","page":1}}
```

```json
{"name":"query_objects","arguments":{"typeId":"<同一类型 id>","query":"A0001","page":1}}
```

机器应用在「应用接入管理」打开 MCP 工具配置。先授予业务角色和凭据范围，再选工具及具体资源。对象还须在[对象类型安全页](object-data-security.md)为相同客户端授予行范围和属性读取。授权清单为空即拒绝，原有应用升级后也必须显式配置。每次保存使用当前应用版本，页面显示最近二十次调用摘要。

| 资源 | 授权标识 | 额外约束 |
|---|---|---|
| 对象 | `OBJECT:<类型 UUID>` | 应用策略需绑定当前服务账号 |
| 关联 | `LINK:<关联类型 UUID>` | 两端类型同时授权，保留关联负责人限制 |
| 函数 | `FUNCTION:<函数 UUID>:<发布版>` | 限服务主体本来可用的只读标量函数 |
| 知识 | `KNOWLEDGE:<词条 UUID>:<发布版>` | 保留负责人和知识来源授权 |

应用不会继承登记人、管理员或资源选择人的个人资源。允许列表只能收窄范围。机器账号没有自有的关联、函数或词条时，这些目录可能为空。

### 个人动作申请

动作列表按当前授权过滤。目录只表示可以尝试提交，预检、本人确认及审批恢复仍依次验证当前对象和属性权限。已启用对象安全策略的类型须明确授予对应操作。使用 [对象写入权限](object-data-security.md#动作与可编辑属性) 时，应按以下方式提供参数。

| 动作 | 目标与版本 | 属性参数 |
| --- | --- | --- |
| 创建 | 不传目标 | `values` 提供允许初始化的参数，包括主键 |
| 编辑 | `objectId`、`objectVersion` | `values` 只传动作声明的可写字段 |
| 删除 | `objectId`、`objectVersion` | 空对象 |
| 建立关联 | 来源和目标的 `objectId`、`objectVersion`、`targetId`、`targetVersion` | 空对象 |
| 解除关联 | 上述两端标识和版本，另传 `linkId`、`linkVersion` | 空对象 |

所有请求都使用目录中的 `actionId` 和动作发布版本 `version`。不同请求不要复用同一请求号。确认前权限被撤回时不会写入实例或建立关系。

单独委派执行权限后，先调用 `preview_action`。再用相同参数和新的 UUID `requestId` 调用 `execute_action`。收到 `WAITING_CONFIRMATION` 后请本人在个人中心打开 MCP 动作确认页，也可按 `/profile/mcp-confirmations?id=<返回的 id>` 定位。在 10 分钟内核对影响并确认，需审批的动作继续进入原审批流程。重复请求使用同一个请求 ID 和相同参数查询状态。确认或拒绝会清除参数，过期待处理参数在后续新申请时分批清理。旧令牌、机器应用及客户端传入的确认标志均不能代替本人确认。

## OpenAPI 与 CLI

OpenAPI 是共同的接口契约，不会仅凭 Schema 注解就自动提供新的通信协议。springdoc 官方已有将 HTTP 操作转换为 MCP 工具的 Starter；本次未引入或启用。CLI 可从 OpenAPI 生成 SDK，再封装业务命令。

未来接入时：

1. 按实际用途选择允许暴露的操作，使用稳定 operationId 映射工具/命令；Schema 提供参数和结果说明，不另建手工契约副本。
2. 单独实现适合 Agent 的身份认证及身份委托；现有浏览器 OAuth2 Client 会话不等于机器 API 凭据。遵循已有身份设计，不使用 Keycloak 管理员账户作为业务调用身份。
3. 调用真实 HTTP API 时沿用现有 Controller 权限拦截和业务校验；若选择直接调用服务，必须按非 HTTP 入口的具体场景实现授权，不能认为服务自行鉴权。
4. MCP/CLI 不越过访问控制、数据范围和审计；写操作按具体动作实现确认、幂等与版本语义。CLI 使用结构化 JSON、明确错误及退出码。
5. app 负责最终装配与安全链。ont-mcp 提供工具注册、鉴权和记录，ont-aip 统一实现具体工具、领域服务适配和动作确认。通用接口文档与 MCP 服务均不依赖助手或模型是否启用。

## 依赖依据

- [springdoc 官方兼容矩阵](https://springdoc.org/#_what_is_the_compatibility_matrix_of_springdoc_openapi_with_spring_boot)：Boot 4.2 对应 springdoc 3.2.1。
- [springdoc MCP 集成及安全责任](https://springdoc.org/#_mcp_support)。
- [OpenAPI Generator Bash 客户端](https://openapi-generator.tech/docs/generators/bash/)。

springdoc 为 Apache-2.0；Swagger Core/Annotations 为 Apache-2.0，Swagger UI 为 Apache-2.0。starter 固定3.2.1、注解固定3.0.0，与其 Swagger Core 版本一致。运行时组件仅在 app 装配，platform 只引入注解依赖；无新常驻服务。依赖可撤销但撤销须保留契约产物并调整生成入口，不影响业务持久化。
