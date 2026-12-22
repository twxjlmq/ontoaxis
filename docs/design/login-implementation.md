# 登录功能实现说明

- 日期：2026-12-06
- 范围：ACL-01、ACL-06/11/14 中首个登录闭环；不是完整身份管理模块。
- 设计依据：[身份详细设计](foundation-identity.md)。

## 当前实现

app 装配 OAuth2 Login/PKCE、会话、CSRF 和独立的外部凭据链；platform 提供通用 OIDC、准入及失败清理扩展。
access 通过 OAuth2 ClientRegistrationRepository 的可信 issuer 与稳定 subject 校验身份，当前用户响应包含 subject、username、displayName 和本地 administrator 展示标志。
正常数据库模式以有效业务角色准入，角色停用或成员撤销影响后续请求。首次管理员由显式配置的可信用户名初始化一次，之后授权仅绑定 issuer + sub，详见[首次初始化](system-initialization.md)。

登录验证完成后登记最小身份显示映射，用于管理员选择授权；未分配有效角色仍拒绝准入。角色/菜单管理及登录工作台已实现，使用流程见[管理功能实现说明](access-menu-implementation.md)。个人令牌和机器 JWT 仅适用于明确开放的[外部只读接口](foundation-identity.md#外部访问凭据)，均不能建立浏览器会话。

站内新标签页使用一次性会话交接令牌：当前页面通过 `POST /api/session/handoff` 签发，目标页启动时从地址移除 `token` 并调用 `POST /api/session/handoff/exchange` 核验，成功则确认或建立同身份会话，无效则记录目标并进入统一登录入口。令牌 60 秒有效、单次消费，详见[身份设计](foundation-identity.md#新标签页会话交接)。

登录、首次初始化及角色/菜单管理统一使用业务 PostgreSQL，参考 [PostgreSQL 与首次初始化配置](../../backend/config/application-initialization.properties.example)。不再提供免数据库启动配置。
初始会话空闲超时30分钟、距 ID Token 签发的本地认证最长1800秒，后者可用 ontoaxis.identity.max-authentication-age-seconds 配置。
过期返回401并清理本地会话；准入拒绝返回403并清理会话。Keycloak 侧停用与上游权限变化仍按身份新鲜度契约生效，不承诺天然即时同步。

## 本地运行

项目提供可提交的[本机配置示例](../../backend/config/application-initialization.properties.example)。
实际配置 `config/application.properties` 被 Git 忽略，不会随仓库分发；不需要从其他人机器复制真实凭据。

### 1. 创建本机配置

已有旧版分散配置时，先按[本机配置](../../README.md#本机配置)合并，保留本机密钥和现有覆盖项。

从**仓库根目录**执行以下 PowerShell（不会覆盖已存在的配置）：

```powershell
New-Item -ItemType Directory -Force config | Out-Null
if (-not (Test-Path config/application.properties)) {
    Copy-Item backend/config/application-initialization.properties.example config/application.properties
}
```

打开 `config/application.properties`，填写数据库、OIDC 和首次管理员配置：

| 配置 | 从哪里取得 | 注意 |
|---|---|---|
| client-secret | Keycloak → ontoaxis realm → Clients → ontoaxis-web → Credentials | Client authentication 开启后取得；不是用户密码，不发到聊天或提交到仓库 |
| spring.datasource.url / username / password | 业务 PostgreSQL 的连接地址、账号和密码 | 使用本枢业务库，不连接 Keycloak 数据库 |
| ontoaxis.system.initialization.enabled / admin-username | 首次部署启用初始化，并填写 Keycloak 中已有的管理员用户名 | 与 preferred_username 精确匹配；无需复制用户 ID，完成后按持久授权识别管理员 |
| issuer-uri | 本机可访问的 Keycloak realm 地址，示例 localhost:18080/realms/ontoaxis | 后端和浏览器必须能正确访问，不能填 /admin 地址 |
| server.port / redirect-uri | 示例应用8082、回调 /login/oauth2/code/keycloak | Keycloak 的 Valid redirect URIs 精确登记相同回调；Valid post logout redirect URIs 登记 http://localhost:8082/ |

Keycloak client 使用 confidential/Client authentication On，开启 Standard flow 与 PKCE S256，关闭 Direct access grants/Implicit flow。
不要把示例占位符当真实 secret 或数据库密码；用户的密码只在 Keycloak 登录页面输入。账户必填邮箱、临时密码修改或 MFA 在身份平台正常完成，不能关闭校验绕过。

### 2. 构建并启动

确认 JDK25、Node24 与项目指定 pnpm 可用，业务 PostgreSQL 与 Keycloak 已启动；从仓库根执行：

```powershell
pnpm --dir frontend install --frozen-lockfile
mvn -f backend/pom.xml clean verify
java -jar backend/app/target/ontoaxis-app.jar
```

另运行 `pnpm --dir frontend dev`，访问 Vite 显示的地址（当前 http://localhost:5175），点击“登录 OntoAxis”，在 Keycloak 页面输入测试账户，返回后右上角显示用户头像；点击头像打开面板查看姓名及用户名，选择“安全退出”完成注销。
有旧应用进程运行时先停止自己启动的进程，再重新打包，避免 Windows 对 jar 的占用；不要终止其他服务。

数据库、jOOQ、Flyway 按正常方式自动装配，登录与管理功能共用持久化状态。不得通过排除数据库自动配置绕过首次初始化、角色授权或审计。
HTTP localhost 的 Cookie Secure=false 只用于本地；生产必须 HTTPS/Secure=true，不能直接使用本示例。

### 3. IDE 与排错

IDE 运行 OntoAxisApplication：JDK25，Working directory 设为仓库根（当前 D:/idea_workspaces/ontoaxis），Active profiles 留空；清除旧的 --spring.profiles.active 参数或 SPRING_PROFILES_ACTIVE 中已移除的调试配置。
`./config/` 相对于启动工作目录，不是 application.yaml 所在目录；从 backend 启动又未改工作目录，就会找错位置。
`optional:` 只允许文件缺失本身不报错，不会补齐 secret 或自动允许用户登录。
`docker-compose/.env` 只为 Compose 提供变量，IDE 直接启动 Java 不会自动加载该文件。本地开发默认使用 ontoaxis 用户和密码 `123456789`；其他密码可通过 IDE 环境变量 `ONTOAXIS_DB_PASSWORD` 覆盖，也可显式配置本机 `spring.datasource.password`（该属性会覆盖 application.yaml 中的占位符）。仅在 `.env` 修改 APP_DB_PASSWORD 不会同步修改 Java 数据源；部署环境需显式提供实际密码。

| 现象 | 检查 |
|---|---|
| 缺少 ONTOAXIS_OIDC_CLIENT_SECRET / 无法创建 client | 文件是否复制到正确的 .local 目录；占位 secret 是否已替换；IDE 工作目录是否正确 |
| Keycloak 显示 Invalid redirect URI | 应用端口、registration redirect-uri 与 Keycloak 精确回调是否一致 |
| 密码正确但提示无法访问本枢 | 检查 realm、首次初始化配置和持久角色授权；初始管理员用户名必须与 preferred_username 完全一致，普通用户需分配有效角色 |
| 要求补全邮箱/资料 | 完成 Keycloak 的用户资料规则，不是应用重新收集密码 |
| 出现数据库密码错误 | 检查业务 PostgreSQL 是否启动、数据源账号密码及本机配置是否加载；不能排除数据库配置规避错误 |
| 端口占用 | 换本地端口时同时调整回调和退出地址；不停止无关服务 |

已存在的真实本机配置保持不变。本机之前8080占用，因此示例采用8082；新机器可以按上述一致性规则调整。

## 契约、工具和测试

会话接口的版本化 OpenAPI 来源为 [session.openapi.json](../contracts/session.openapi.json)，前端由 openapi-typescript7.13.0 生成。
目前是设计维护的静态契约，不声称已经由 springdoc 自动导出；后续 app 的全量 OpenAPI 汇总必须与此契约合并并验证一致。
生成命令：pnpm --dir frontend generate:contract；不可手改生成的 session.generated.ts。

测试依赖随 Boot BOM 管理；新增 openapi-typescript 为契约生成叶子工具，@playwright/test 为浏览器验收工具，锁文件固定实际版本。
两个工具不进入 Java 运行包；UI 使用 Element Plus 公开组件，access 只依赖平台包，应用层组合登录入口。

登录端到端用例位于 `frontend/apps/ontoaxis-web/e2e/login.spec.ts`，由 frontend 根目录的 Playwright 配置发现。
真实浏览器验收用 pnpm --dir frontend test:login；先设置 ONTOAXIS_TEST_USERNAME、ONTOAXIS_TEST_PASSWORD，
可用 ONTOAXIS_TEST_BASE_URL 覆盖默认 http://localhost:5175（应指向前端统一入口）。本机 Chrome 通过 Playwright 驱动。
没有测试凭据会跳过正常登录用例；跳过不能记录为通过。密码不在脚本中设置默认值，禁用 trace/录屏，测试产物被忽略。

自动化安全链测试不依赖真实身份平台，真实浏览器测试验证实际登录/退出、最小响应、CSRF 及边界。
浏览器 OAuth 刷新令牌轮换、Back-Channel Logout 和生产恢复仍待对应任务实现；当前已提供最小身份映射及本枢角色/权限管理，Keycloak 继续管理身份账号。

最终验证记录见[登录复查](../reviews/2026-12-04-login-review.md)：10项安全测试、2项真实浏览器用例通过。生产及未实现功能不在此结果范围。

身份源地址仅维护在标准 spring.security.oauth2.client.provider.keycloak.issuer-uri（支持 ONTOAXIS_OIDC_ISSUER 环境变量），不另设自定义 issuer 属性。ontoaxis.identity 只保存准入名单和认证时长等本枢策略。

准入契约统一为 platform 的 IdentityAdmissionService，默认实现位于 access；access.config.AccessConfiguration 单独注册 IdentityAdmissionProperties，Service 不承担配置装配。

### 前端开发服务器与后端端口

`pnpm --dir frontend dev` 的 API、登录及退出代理默认连接 `http://localhost:8082`，与本地登录示例一致。
后端改端口时，在启动 Vite 的终端设置 `ONTOAXIS_BACKEND_URL`，再启动或重启 Vite；例如 `$env:ONTOAXIS_BACKEND_URL='http://localhost:8083'`。
该变量只用于开发服务器代理，不改变 Keycloak 登记的回调和后端 OAuth2 redirect-uri；端口变化时仍须同步后两者。
页面能打开而提示无法连接服务时，检查 Network 中 `/api/session/current` 的实际状态及响应是否来自本枢；匿名正确响应为 401，其他服务返回 200 也可能因契约不符而显示通用错误。

### 开发环境登录后返回 Vite

登录成功地址由 `ontoaxis.security.login.success-url` 配置，未配置时为同源 `/`。
后端 LoginSecurityConfiguration 注册 LoginRedirectProperties 并装配固定成功处理器；OIDC code 回调仍使用标准 OAuth2 `redirect-uri`，两者职责独立。

前后端分开开发时：

1. 启动 Vite，开发地址固定为 `http://localhost:5175/`；strictPort=true使占用时直接启动失败，不自动递增到其它端口。
2. 在被忽略的 `config/application.properties` 中配置 `ontoaxis.security.login.success-url=http://localhost:5175/`，重启 IDE 后端。
3. 从 Vite 地址打开页面并登录；认证经后端回调后返回 Vite，修改前端代码即可热更新。

当前本机该配置支持 `${ONTOAXIS_LOGIN_SUCCESS_URL:http://localhost:5175/}`；IDE 环境变量可调整地址，或用程序参数 `--ontoaxis.security.login.success-url=http://localhost:5175/` 显式覆盖。
返回地址必须是 `/` 或带明确端口、末尾为 `/` 的 localhost/127.0.0.1 HTTP(S) 根地址；拒绝外部主机、协议相对 URL、用户名、查询参数和片段，不读取请求参数、Referer 或 Host 决定跳转。
本机开发的前端、浏览器回调与代理应统一使用 localhost（或统一使用 127.0.0.1），避免 Cookie 主机不一致。

生产前后端独立部署，Nginx 统一入口下采用默认 `/`；后端 JAR 不再托管页面。详见[独立部署说明](separate-deployment.md)。
成功和失败均返回已配置的前端；既有本机后端根路径退出回调通过 LoginLandingController 桥接回 Vite。生产退出回调使用前端公开根地址；本机配置不自动修改 Keycloak client 登记。

### 首次管理员初始化

新部署使用[初始化示例](../../backend/config/application-initialization.properties.example)配置业务 PostgreSQL、启用初始化并填写管理员用户名，不需要 UUID 或 Keycloak Admin API 凭据。登录与管理使用相同的正常数据库启动配置。
当前用户响应新增 administrator 布尔字段，来自本枢持久授权；前端显示系统管理员标识。初始化状态与角色授权在同一业务事务提交，辅助审计提交后独立处理，具体边界见[初始化设计](system-initialization.md)。

## 登录关联诊断日志

登录链由 app.config 将 platform.security.login.OidcLoginDiagnostics 接入标准授权请求仓库及成功/失败处理器。默认 INFO 记录“登录发起”“登录回调”“登录成功”，WARN 记录“登录失败”，无需全局开启 DEBUG。若部署调整过日志等级，只需为 io.ontoaxis.web.security.login.OidcLoginDiagnostics 配置 INFO。

该组件只观察 HttpSessionOAuth2AuthorizationRequestRepository 的结果，不替代或放宽 state、PKCE、nonce、认证和本地准入校验。失败仍清理会话并返回固定前端错误页。每个会话最多一个诊断快照，匹配消费后移除；不新增全局登录请求缓存。

| 字段 | 排查用途 |
|---|---|
| instanceId | 当前诊断实例随机编号；变化可能表示重启或请求落到另一个实例，不单凭此字段认定根因 |
| attemptId | 服务端随机生成的登录尝试编号；关联发起、回调和结果，不是会话ID或OAuth state |
| origin / startOrigin / callbackOrigin | 当前请求来源、发起来源及配置回调来源；仅协议/主机/端口，不含路径、查询参数或用户信息。开发时5175与8082端口不同正常，重点检查localhost与127.0.0.1是否混用 |
| pendingAttemptReplaced / previousAttemptId | 同一会话新请求是否替代未完成请求，并关联旧编号；可能来自重复点击或多个页面，不能仅凭此字段认定用户行为 |
| sessionPresent | 回调时能否取得已有会话 |
| requestedSessionPresent / requestedSessionValid / sessionIdFromCookie | 容器是否收到会话标识、是否识别为有效会话、标识是否来自Cookie；不记录标识本身，也不等于输出全部Cookie |
| statePresent / codePresent / providerErrorPresent | 只记录相应参数是否存在，不输出原值 |
| lookupResult | 标准仓库匹配结果及下面的有界诊断分类 |
| exceptionType / causeType / errorCode | 异常及直接原因类型、白名单错误码；未知错误码归为unrecognized_error，不输出异常原文、堆栈或任意身份平台错误文本 |
| elapsedMs | 从发起至当前阶段的总耗时，包含用户在Keycloak停留时间；缺少诊断快照时为-1 |

| lookupResult | 含义与线索 |
|---|---|
| MATCHED | 标准仓库已匹配并消费本次请求；后续若失败，应继续看令牌/身份/准入阶段的错误分类 |
| SESSION_MISSING | 没有已有会话；结合会话标识存在性和有效性区分Cookie缺失与无效旧会话，但不能仅据此断定是重启或过期 |
| STATE_MISSING | 已有会话，但回调没有state；不消费待处理请求 |
| NO_PENDING_ATTEMPT | 标准仓库未匹配，且没有诊断快照；可能是已消费后的重复回调或没有发起过的新会话，不能据此放行 |
| STATE_MISMATCH | 标准仓库未匹配，回调state与诊断快照摘要不一致；结合pendingAttemptReplaced观察是否有较新的登录尝试 |
| REQUEST_NOT_FOUND | 诊断摘要相符，但标准仓库仍找不到请求；只报告线索，绝不据摘要恢复授权 |
| NOT_PROCESSED | 失败发生时未经过授权请求消费，例如框架先拒绝参数不完整的回调；不伪造已匹配结果 |

没有会话或诊断快照时 attemptId=unknown，无法跨丢失的会话强行关联。会话只保存state的有界摘要用于解释匹配原因，摘要也不输出。日志不包含原始state、授权码、nonce、PKCE verifier、access/refresh/ID token、Cookie/会话ID、密码、client secret、完整URL或身份claims。Host和错误码经过限制，不能注入换行。不能为获得更多日志关闭认证检查或直接记录异常/请求完整对象。

复查与验证见[登录诊断复查](../reviews/2026-12-06-oidc-login-diagnostics-review.md)。
