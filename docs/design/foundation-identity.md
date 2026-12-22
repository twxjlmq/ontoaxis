# 基础模块详细设计：登录与 Keycloak 身份集成

- 版本：1.0
- 日期：2026-12-04
- 状态：设计基线；首个登录闭环已有实现，当前范围及未覆盖项以[实现说明](login-implementation.md)为准，不能将其余设计视为已实现。
- 覆盖需求：ACL-01、ACL-06—ACL-14 及系统管理中的身份接入边界。
- 关联：[技术选型](../OntoAxis_技术选型.md)、[访问需求](../requirements/access.md)、[系统基础能力](../requirements/system.md)、[ADR-0010](../adr/0010-server-oauth2-client.md)。

## 1. 接入方案与边界

本枢采用 Servlet Spring Security OAuth2 Client，通过 oauth2Login 的 OIDC 授权码流程接入 Keycloak。
本枢后端是 confidential client，client secret 只在后端；浏览器使用同源服务端会话 Cookie 访问本枢。
登录请求、授权请求关联、回调处理、代码换令牌及 ID Token 验证由 Spring Security 提供的协议组件完成。
不能只开启 oauth2Client 而遗漏用于交互登录的 oauth2Login；OAuth2 Client 与 Resource Server 分别承担不同职责。

对外 JWT/PAT API 与浏览器会话分链处理，认证后统一进入 access 业务授权，不因会话存在就信任客户端自报角色。
不建设自有授权服务器，不使用密码模式，不把用户密码通过本枢转交 Keycloak，不使用旧版 Keycloak Spring 安全适配器。

## 2. 模块、服务与依赖

| 归属 | 负责内容 | 禁止越界 |
|---|---|---|
| Keycloak/上游 | 账号、密码、MFA、身份组、认证会话、身份角色、OIDC 端点与签发 | 不替代本枢数据/字段/动作授权 |
| ont-web | OIDC通用用户服务、准入过滤器、会话/CSRF基础能力、可信安全上下文、认证扩展契约；不声明应用最终安全链 | 不依赖 access/system，不拥有业务角色或身份映射表 |
| ont-access | 身份接入规则、登录成功后的业务授权检查、请求/方法门禁、当前用户、Keycloak只读目录适配及安全诊断 | 不复制密码/身份组成员目录，不直接写 Keycloak 库 |
| ont-basic-service | 身份显示投影、角色/组业务映射、授权及范围配置、菜单、操作类型、字典、参数、偏好和通知 | 不承担 OAuth 回调、认证令牌或认证会话存储 |
| app | 装配最终SecurityFilterChain、URL规则/链顺序、登录退出策略及access扩展，汇总接口与部署参数 | 不编写身份映射/权限业务规则 |
| packages/web | 同源请求、CSRF 获取/附加、401/403 处理及身份缓存清理 | 不保存、解析或刷新 Keycloak 登录令牌，不配置 secret |
| packages/access | 登录引导、登录失败、无应用访问权限、身份源诊断和个人安全运行入口；角色及身份映射管理页面归packages/basic | 不实现密码校验或 Keycloak 认证页面 |
| apps/ontoaxis-web | 注册页面路由、全局登录守卫与登录成功后的页面组合 | 不处理 OAuth code/verifier 或直接请求 token 端点 |

access → platform；platform 定义 IdentityAdmissionService 等稳定扩展契约，access实现准入与运行时授权；system实现身份引用/授权数据提供端，app 装配。
准入接口采用职责命名；access.config.AccessConfiguration 注册准入属性，业务 Service 不承担配置注册。输入使用可信 issuer/sub/必要 claims 的不可变描述，不传出供应商 SDK 或 DAO。
准入适配器只依赖 access 自身数据和授权能力，不反向调用 platform 登录服务，避免 Bean 构造器循环。

技术 OidcUserService 委托 Spring 标准实现完成用户信息处理，再调用准入端口验证本地状态及初始化规则，
返回最小身份引用。身份源管理和业务授权服务分别按职责划分，不建立万能 AuthService。
回调失败、准入拒绝和访问停用均留安全审计，不记录 code、token、secret 或完整 claims。

## 3. 依赖和配置

后端依赖使用 spring-boot-starter-oauth2-client；JWT API 使用 spring-boot-starter-oauth2-resource-server，
具体模块化 starter 名称与 Boot 发布组合在 M0 核实。依赖按既定 Boot BOM 管理，业务 PG18/jOOQ 选型不变。

| 配置 | 设计值/来源 |
|---|---|
| registrationId | keycloak，供本枢本地路由匹配使用，不等于 realm/clientId |
| client-id | ontoaxis-web，代表服务端交互登录 client；部署时显式配置 |
| client-secret | 秘密引用/环境注入，仅后端可用，管理页面不可回显 |
| authorization-grant-type | authorization_code |
| client-authentication-method | client_secret_basic，与 Keycloak client 认证设置一致 |
| scope | openid、profile；email、groups/组织/角色仅按实际映射需求申请，不能默认全量下发 |
| issuer-uri | Keycloak 对外稳定 realm issuer；发现地址与签发 issuer 一致 |
| redirect-uri | {baseUrl}/login/oauth2/code/keycloak，生产固定可信 origin，不能由任意 Host/转发头决定 |
| PKCE | confidential client 也显式启用 S256，按所选 Security 版本的授权请求定制/requireProofKey 支持实现并验证，不假定 secret 会自动开启 PKCE |

配置属性位于 spring.security.oauth2.client.registration.keycloak 与 provider.keycloak；
敏感接线以部署配置为准，access 配置页只管理被允许的映射/诊断，不允许运行时任意修改 issuer、redirect 或 secret。
issuer/发现地址变更需受控发布、SSRF 白名单及连接验证；不接入客户端任意指定的身份提供者。
不在浏览器构建变量、前端仓库、OpenAPI 示例或日志中包含 client secret。

单进程首期使用 HttpSession 保存 SecurityContext、授权请求关联与服务端 authorized client，
明确选择会话关联的 authorized-client repository；不默认把 token 长期保存到数据库。
授权请求及 authorized client 不得放入前端可解码 Cookie。会话重启失效，用户重新登录；
如将来需要持久会话，按 ADR 评估加密、清理、撤权与跨节点方案，不为本设计默认增加 Redis/Spring Session。

## 4. 登录与访问流程

```mermaid
sequenceDiagram
  participant B as 浏览器
  participant P as app 安全链
  participant K as Keycloak
  participant A as access
  B->>P: GET /oauth2/authorization/keycloak
  P->>P: 保存 state、nonce、PKCE 关联
  P-->>B: 302 到 Keycloak
  B->>K: 登录/单点登录/MFA
  K-->>B: 302 回调，code + state
  B->>P: GET /login/oauth2/code/keycloak
  P->>K: 服务端 code 换令牌，client 认证 + verifier
  K-->>P: ID/access/refresh token（按授权返回）
  P->>P: 框架验证 state、ID token 与 nonce
  P->>A: 可信身份准入、映射与本地状态检查
  A-->>P: 允许或拒绝
  P-->>B: 安全会话 Cookie，重定向站内页面
  B->>P: GET /api/session/current
  P->>A: 查询当前身份与有效权限
  A-->>B: 最小当前用户信息，不返回 OAuth token
```

1. 登录入口由浏览器顶层导航触发；不要通过 fetch 跟随跨域授权跳转。
2. 框架校验登录请求关联和 OIDC 响应，issuer + sub 作为稳定身份，不把 username/email 当作不可变主键。
3. access 拒绝本地停用、来源不匹配或不符合准入规则的身份。新身份默认没有业务权限；仅在数据库状态为未初始化且可信用户名精确匹配时，按显式引导规则原子建立首次管理员。详见[系统初始化](system-initialization.md)。
4. 准入失败清理临时授权请求、authorized client 与已建立的安全上下文/会话，不能留下可访问业务 API 的半成功登录。
5. 成功后旋转会话身份，校验站内返回路径；仅允许本站相对路径，拒绝外部 URL、协议相对地址和认证回调自循环。
6. 每次业务请求仍检查本地访问门禁与当前策略；不能把登录时映射的 authorities 视为永久业务权限。
7. 当前用户响应只包含身份引用、显示信息、本地状态、有效功能权限及必要版本；不返回 ID/access/refresh token、secret 或完整上游声明。

### 登录后恢复页面

登录前和会话过期后，登录组件留在当前页面地址，用户点击登录时由应用在当前标签页的 `sessionStorage` 记录已注册路由名、应用标识 `application`、菜单恢复标记 `recovery` 和时间。记录有效期为 15 分钟。登录失败后直接重试可沿用原目标。

后端保持固定成功地址。前端确认新会话后一次性取出并删除记录，只在首页通过 Vue Router 按已注册路由名替换当前历史项。新打开的明确页面优先。目标过期、无效或浏览器拒绝存储时按普通登录处理。工作台重新加载权限和菜单，无权访问时显示原有拒绝提示。该记录不包含完整 URL、OAuth 参数、表单内容或待重放的请求。

### 新标签页会话交接

Pipeline、Logic、自动化、Workshop 设计器及血缘、知识等站内新标签页入口，先向当前已认证会话申请一次性交接令牌，再在地址查询参数 `token` 中携带打开目标页面。令牌为高熵随机值，仅保存在后端当前进程内存的摘要索引中，有效期 60 秒且只能消费一次，不自成登录凭据，不包含 OAuth token、会话标识或用户信息。

目标页面启动时统一读取并立即从地址移除 `token`（保留目标路径、其他查询参数和片段），再调用 `POST /api/session/handoff/exchange` 核验。核验通过后，必要时为当前标签页建立同一可信认证的会话（已有会话时轮换会话标识），页面正常进入目标路由；令牌缺失、无效、过期、已使用或认证已失效时，按原目标记录登录返回页并转到统一登录入口，登录后回到目标页面。令牌不写入 `localStorage`、`sessionStorage` 或日志，Nginx 访问日志不记录查询参数。服务重启或多实例未共享令牌存储时按无效令牌处理并进入重新登录流程。

### 外部身份引用的用途及登录日志边界

本枢通过ont_identity保存已验证外部账号的issuer、subject和最近用户名，主要用于解释其他表中的身份标识：角色成员列表需要展示“这个用户ID是谁”，审计查询需要解释“谁操作、对谁授权”。关联必须使用issuer+subject，不能只用用户名，也不另建一套账号ID取代Keycloak身份。

同一外部身份多次验证只更新同一条引用记录；它不保存每次登录事件，也不能作为登录日志或登录统计来源。用户名改名后解析的是最近登记名称，不保证还原历史事件当时的名称。映射的存在与显示名不赋予权限；有效角色及权限关联才决定本枢访问能力。

字段、角色成员关联示例、审计身份关联、显示信息缺失与同名账号重建的处理规则，统一见[身份引用详细说明](access-persistence.md#为什么需要身份引用表)。该文同时区分角色授权审计、菜单审计与登录日志，避免把不同记录混成一套数据。

## 5. 安全过滤链与接口契约

| 顺序/边界 | 认证与行为 |
|---|---|
| 优先：/api/integration/**、/mcp/** | Resource Server 验证 JWT access token，或专用 PAT 认证器；STATELESS，不读取/创建浏览器安全会话，不以 Cookie 兜底；无凭据返回 401 JSON |
| 其次：浏览器页面、/api/**、登录协议端点 | oauth2Login + 会话，SessionCreationPolicy.IF_REQUIRED；API 401 JSON、无权 403，只有显式登录入口跳转身份平台 |

对外接口由拥有模块提供薄协议适配，与浏览器 API 共用服务和生成契约，不复制业务规则。
外部链仅在确认不接受 Cookie 认证后按路径关闭 CSRF；JWT 和 PAT 不能在 Cookie 中充当隐式凭据。
外部链按明确的 PAT 前缀/格式选择认证器，其余走 JWT 验证；识别为某类后失败即拒绝，不轮流尝试降低要求的认证器。
凭据只从 Authorization 等已批准请求头解析，不从 URL、查询参数或 Cookie 自动提取；细节在生成契约中固定。唯一例外是新标签页交接令牌 `token`：仅在站内新标签页打开时通过查询参数传递，启动时立即移除并一次性核验，不用于一般 API 认证或外部凭据链。
会话链不接受任意 Bearer 作为额外登录方式；外部链收到无效 Bearer 不回退浏览器会话。
最后兜底安全规则拒绝未知受保护端点；精确放行授权入口、回调、登录错误页、CSRF 初始化和必要静态资源，不放行全部 /api/**。

| 方法/路径 | 实现归属 | 输入输出及状态 |
|---|---|---|
| GET /oauth2/authorization/keycloak | Spring OAuth2 Client 过滤器 | 开始授权，无自写换令牌 Controller |
| GET /login/oauth2/code/keycloak | Spring OAuth2 Login 过滤器 | 消费 code/state，完成校验后站内重定向，失败到固定错误页 |
| GET /api/session/current | access HTTP 适配 | 已认证返回最小用户视图；未登录 401，明确停用按门禁拒绝 |
| GET /api/session/csrf | platform HTTP 适配 | 返回 token、headerName/parameterName，触发实际生成；允许匿名，Cache-Control: no-store |
| POST /api/session/handoff | access HTTP 适配 | 仅已认证会话可签发 60 秒一次性新标签页交接令牌；未登录 401，未准入 403 |
| POST /api/session/handoff/exchange | access HTTP 适配 | 允许匿名携带令牌与 CSRF 头核验；通过后确认或建立同身份会话并返回最小当前用户，无效 401 |
| POST /logout | Spring LogoutFilter | 需要 CSRF，清理本地会话及其 authorized client 后发起 RP-Initiated Logout |
| 登录失败/禁止访问页面 | packages/access，app 注册 | 展示稳定原因码和 traceId，不回显上游错误原文或秘密 |

路径是本设计拟定的契约，生成 OpenAPI 时区分过滤器协议端点与业务 Controller；所有业务 GET 不产生业务写入。
OAuth 协议 GET 回调可建立认证会话，是安全协议特例；不能把它推广成 GET 变更业务数据的许可。
/api/session/current、csrf、handoff、登录错误响应及认证回调禁止缓存；敏感 code 参数在应用/代理访问日志中脱敏。

## 6. 会话与 CSRF

- 生产会话 Cookie 使用 Secure、HttpOnly、SameSite=Lax 与受限 Path，不设置不必要的跨子域 Domain；
  Lax 配合顶层 GET 授权回调，若改 form_post 必须重新设计 Cookie 策略，不能直接改为不受控跨站 Cookie。
- 启用会话固定攻击防护、空闲超时和绝对认证时长。具体时长、并发会话数和高风险重认证要求在部署安全参数中确认。
- 浏览器使用 HttpSessionCsrfTokenRepository；platform 请求 /api/session/csrf 获取框架产生的 token，
  对 POST 等不安全请求按返回的 headerName 附加 token。会话 Cookie 仍不可由 JS 读取，CSRF token 本身不是登录凭据。
- 登录成功、退出后旧 CSRF token 不再复用；前端重新初始化。按框架默认编码/解析契约回传，不能混用 Cookie 原始 token 与编码 token。
- 会话 API 未登录返回 401，不把 XHR 请求缓存成登录后的跳转目标；403 区分业务拒绝与 CSRF 失效，不对写请求自动重放。
- 开发 Vite 同源代理必须同时覆盖 /api、/oauth2、/login/oauth2 和 /logout 等安全路径，回调使用注册的浏览器 origin。
  生产由同一应用托管前端；代理只信任已配置转发来源，避免 Host/Forwarded 伪造回调。

## 7. 服务端令牌生命周期与退出

OAuth2AuthorizedClient 保存访问/刷新令牌的生命周期，由服务端 repository 与授权管理器控制，不由 platform 刷新。
仅在确需代表用户访问上游时使用 OAuth2AuthorizedClientManager 和 refresh-token provider；普通同源业务 API 通过本地会话进入服务，
不为了调用同进程服务而重新换令牌。不能假定 oauth2Login 会自动刷新所有会话或同步 Keycloak 停用。
刷新并发按会话/registration 串行或去重，处理旋转后的 refresh token，invalid_grant 时移除失效授权并要求重新认证，禁止无限重试。

应用会话、ID token、上游 access token、Keycloak SSO 会话有效期分别定义；
浏览器 API 不通过重复解析过期 ID token 来延长身份有效性，也不能把 access token 未过期等同于本地会话有效。
浏览器会话沿用登录新鲜度和本地准入策略。个人令牌与机器 JWT 每次请求都在线核对身份及当前授权。

退出使用带 CSRF 的顶层 POST 表单提交 /logout，使用 OidcClientInitiatedLogoutSuccessHandler 发起标准 RP-Initiated Logout。
成功返回地址在 Keycloak 和本枢同时限制；本地清理先完成，上游退出失败不恢复本地会话。
前端清空身份/权限/CSRF 缓存并显示真实状态；再次进入身份平台是否自动登录取决于上游 SSO 是否已退出。
本地退出不自动撤销该用户所有 PAT、机器凭据或已签发 JWT；全局停用与逐凭据撤销走独立管理契约。

上游注销通知可采用 Spring OIDC Back-Channel Logout，接入前验证 Keycloak 配置、注销令牌签名/issuer/audience/sid/sub、
会话索引与 Cookie 名称适配及故障重投递；未启用且未验证时不宣称即时单点退出。
回调端点仅在该功能启用时开放，使用已验证框架处理器，不接受普通 JSON 请求按 userId 强制注销。

## 8. Keycloak 部署与管理集成

交互 client 开启 Client authentication、Standard flow，关闭 Direct access grants、Implicit flow 和该 client 的服务账号。
精确注册 Valid redirect URIs 与 post logout redirect URIs，不能以 * 开放任意回调；按请求配置 PKCE S256。
机器调用方和 Admin REST 适配器使用独立 client/服务账号及最小授权，不能复用网页登录 secret 获取身份管理权限。
管理适配器归 access/integration，platform 仅提供 HTTP/秘密保护等技术能力。

部署保持 PostgreSQL18 的 ontoaxis/keycloak 分库分账号；登录会话与 OAuth token 不写入业务身份投影表。
浏览器、应用容器访问 discovery/JWKS/token/logout 必须使用一致 issuer，配置可达的稳定主机名和信任证书；
不能把浏览器 localhost issuer 偷换成容器内部 issuer 来绕过验证。
当前 Compose 的 start-dev 仅用于本地开发；realm/client/回调/账号初始化是本设计的后续实施项，不能把现有服务启动视为已集成。

### 外部访问凭据

个人中心的“管理个人访问令牌”支持创建、轮换和撤销。默认 7 天，允许 1 至 30 天。轮换沿用原范围和有效天数，从轮换成功时重新计时，旧值同时失效。原权限不再满足所选范围时拒绝轮换，事务回滚。明文仅随创建或轮换成功返回一次。

通过“应用接入管理”登记外部应用。

1. 在当前 Realm 创建独立机密客户端，启用服务账号，关闭标准登录、直接密码授权及隐式流程。将访问令牌寿命设为最多 300 秒。为 access token 配置受众映射，默认目标为 `ontoaxis-api`，可通过后端 `ontoaxis.integration.audience` 指定。核对签发者与网页登录配置一致。
2. 配置[只读目录](identity-platform-directory.md)，允许读取相关客户端及其服务账号。为应用创建启用的普通业务角色并授予所需的只读功能。系统管理员在“系统管理 → 应用接入管理”按 Client ID 搜索尚未登记的客户端，选择负责人并填写用途。业务角色显示本枢所有启用的普通角色，缺少外部读取权限或当前账号无权授予时置灰并说明原因。选择角色时默认勾选双方权限交集中的外部读取范围，可按需缩小，至少保留一项。编辑时保留原有范围中仍然有效的部分，不能更换客户端。
3. 应用以 Client Credentials 向 Keycloak 获取访问令牌。生产只使用 HTTPS，通过 `Authorization: Bearer <令牌>` 发起请求。后端使用已配置的 JWKS 验签，校验签发者、受众、类型、签发及到期时间、客户端和服务主体。Keycloak 和后端需同步时钟。签发时间精确到秒，在登记、更新、启用或使旧令牌失效后，应越过该秒再换取新令牌。未来签发、已过期或早于本地生效时刻的 JWT 均被拒绝。
4. 常规轮换在 Keycloak 完成，随后在本枢执行“失效旧令牌”。单独更换 secret 后已签发 JWT 仍可能有效至到期。若疑似泄露，先在本枢停用，吊销旧密钥并确认旧密钥无法再换取令牌，再重新启用。目录不可用时仍可在本地停用。

机器接入 MCP 还需在应用行中配置[工具及资源范围](openapi-agent-integration.md#第三方智能体接入)，再由对象类型负责人授予应用对应的行和属性读取。应用不会继承登记人的个人权限。个人令牌另可显式申请动作，原有预检权限不允许申请。

外部凭据支持下表两个 GET 接口。启用 [MCP](openapi-agent-integration.md) 后，另允许受限客户端使用 POST /mcp。浏览器会话、URL 参数和 Cookie 均不能代替 Bearer。其他路径保持拒绝。

| 路径 | 授权上限 | 返回值 |
|---|---|---|
| `/api/integration/dictionary/{id}/options` | `system:dictionary:read` | 当前字典及各级上级均启用的选项，仅编码和名称 |
| `/api/integration/operation-type/options` | `system:operation-type:read` | 已启用的操作类型，仅编码和名称 |

每次请求校验凭据状态、Keycloak 用户或服务账号及本地停用状态。个人权限取令牌范围与用户当前权限的交集，机器权限取登记范围与当前普通角色权限的交集。身份未知、目录不可用时拒绝，权限减少和停用在下一请求生效。只读列表的展示缓存不参与授权。凭据所有权与并发规则见 [ADR-0040](../adr/0040-access-credentials.md)。

## 9. 故障、审计与验收

| 场景 | 预期 |
|---|---|
| 初次登录、已有 SSO、MFA、取消登录 | 正常会话或固定错误页；无密码中转，回调不可重放 |
| state/nonce/issuer/签名错误、code 重放、非法返回路径 | 拒绝认证，无可用半成功会话，无秘密日志 |
| 登录成功后本地停用或减少业务角色 | 下次受保护操作按门禁/生效窗口拒绝，不信任缓存角色 |
| 会话过期或服务重启 | API 401，由前端显式引导登录，无重定向循环和静默写重放 |
| 缺失/伪造/过期 CSRF、跨站 POST、登录后旧 token | 拒绝写入；重新初始化后合法请求可用，退出同样保护 |
| refresh token 旋转、并发刷新、invalid_grant | 去重/串行、更新服务端状态，失败后受控重认证 |
| 本地退出、上游退出失败、可选 back-channel | 本地会话/authorized client 清理；分别展示上游结果，伪造注销被拒绝 |
| JWT/PAT 调浏览器 API，Cookie 调外部 API，无效 Bearer 加有效 Cookie | 不跨链混用或兜底；外部验证 issuer/audience/有效期并统一授权 |
| Keycloak 不可用 | 新登录/刷新失败；现有会话仅在必要身份状态新鲜度、本地门禁和策略可验证时允许对应操作，未知状态拒绝 |
| 管理 API 失败、机器 secret 轮换 | 部分失败如实记录，不泄漏凭据，不使用网页登录 client 自我提权 |

交付记录须证明前端业务响应、JS 存储和应用日志无 OAuth token 或 client secret；协议 code/标准退出 hint 仅按规范在受控跳转中传递并脱敏，
真实 Keycloak 登录、退出、CSRF、跨链隔离和执行时授权均通过。对应 E2E-15/16/17/18/30 及新增会话场景见[交付](../requirements/delivery.md)。

## 10. 官方依据与待验证项

核对日期：2026-12-04。以下资料用于协议和框架行为依据；模块归属、路径、会话策略与存储选择为本项目设计。
实施时根据实际 Boot BOM 核对 Security 精确版本，不能将 latest 文档的新 API 直接视为锁定版本可用。

- [Spring OAuth2 Login 配置](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/core.html)：客户端注册与服务端登录接线。
- [Spring Security 7.0 授权码支持](https://docs.spring.io/spring-security/reference/7.0/servlet/oauth2/client/authorization-grants.html)：授权入口、请求定制与 PKCE 配置。
- [Spring CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)：SPA token 获取与认证/退出后的更新。
- [Spring OIDC Logout](https://docs.spring.io/spring-security/reference/servlet/oauth2/login/logout.html)：本地、RP 发起与 back-channel 退出分工。
- [Keycloak OIDC 接入](https://www.keycloak.org/securing-apps/oidc-layers)：发现、授权、令牌与退出端点。

仍待确认的部署值：realm、client/域名、回调清单、会话时长、身份状态新鲜度、上游注销模式、代理/证书和管理委派范围。
confidential client + 服务端会话已定，不能再把“浏览器保存令牌方式”列为同一方案内的待选项。

认证及准入之后的HTTP入口功能/数据范围及通用约束、业务前置版本、单条数据修改/删除和查询范围约束，以[权限控制设计](authorization.md)为准；登录成功不代表获得业务操作权限。

## 最终安全链的装配归属

LoginSecurityConfiguration位于io.ontoaxis.app.config，由应用决定浏览器、集成接口和MCP的匹配规则、链顺序、白名单与默认拒绝，以及最终登录/退出处理器接线。app使用platform公开的AdmittedOidcUserService、IdentityAdmissionFilter和身份扩展契约；access提供准入、目录及角色实现。

LoginRedirectProperties仍在platform，负责复用的安全目标校验及配置契约，由app配置注册绑定；platform不引用app配置类。Landing Controller等通用入口继续消费该契约。模块内部数据源、仓储、服务和属性配置仍由所属模块config维护，不因安全装配迁移全部上收app。

迁移只调整安全策略拥有者，不改变任何请求匹配、过滤器顺序、CSRF、会话隔离、OIDC重定向或错误协议。浏览器登录链与外部凭据链的真实行为必须回归，不能仅以包名变更视为安全已验证。
