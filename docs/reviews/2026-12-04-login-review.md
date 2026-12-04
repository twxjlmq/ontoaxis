# 首个用户登录功能复查

- 日期：2026-12-04
- 范围：后端 OAuth2 Login、静态稳定身份准入、当前用户、CSRF、退出与前端登录页面。
- 用户已授权配置本地 Keycloak 登录 client，未修改密码、角色、邮箱或身份平台必填校验。

## 已验证

- 完整 Maven verify -Pweb、vue-tsc 与 Vite 构建通过。
- LoginSecurityTest 共9项测试通过：匿名401、合法身份最小响应、非法主体拒绝、CSRF初始化、缺token退出拒绝、外部接口关闭、PKCE启动、未知业务接口拒绝、认证绝对时长。
- 声明依赖检查通过，platform 不反向依赖 access；前端 business 包不互相依赖。
- 会话类型由版本化 OpenAPI生成，重新生成无差异；没有手写跨端类型副本。
- Playwright 真实浏览器负向回调用例通过，未匹配 state/code 不形成认证会话。

## 正常流程验收与已解除阻断

真实 Chrome 已到达 Keycloak 并通过提供账户的密码验证，但身份平台要求 Update Account Information，缺必填邮箱。
用户随后授权补全测试邮箱，已设置 ontoaxis@example.com，未改密码/角色、未发送验证邮件或标记已验证，未关闭资料规则。
当前真实Chrome登录和退出用例已通过；异常回调用例也通过，共2项。会话当前用户、CSRF拒绝、未知/外部接口拒绝和退出后401均有断言。
最初 HTTP 测试客户端未回传 localhost Secure Cookie，已改用真实浏览器；未降低 Keycloak Cookie 安全属性。

## 复查修正

- 过期认证返回401便于重新登录，准入拒绝返回403；两者清理会话。
- 空白准入名单默认拒绝，使用 issuer/sub，不根据用户名或上游身份角色授予管理员。
- 前端退出使用CSRF顶层表单，登录不经AJAX换token；服务端令牌/secret不进入前端业务响应。
- 未来接口和外部JWT/PAT继续关闭；当前不提供数据库用户状态/角色管理、刷新轮换或Back-Channel Logout。
- 本地profile只监听loopback且不连接数据库，不关闭认证或CSRF；缺生产HTTPS/认证新鲜度等契约验证时不对外开放。

## 最终复验

- 最终 clean verify -Pweb 成功，安全链测试9项无失败/错误/跳过；前端类型与生产构建通过。
- Playwright2项真实浏览器用例均通过，无跳过；已人工查看登录成功截图，页面当前用户/退出状态清晰。
- 静态声明边界及生成契约重新生成无差异；作者、@since、导航链接和秘密边界检查通过。
- Windows 中运行中的jar曾阻止repackage；仅停止本任务启动的应用进程，清理构建后复验通过，其他8080服务未动。
- 应用使用login-local在127.0.0.1:8082运行；该无数据库profile不代表数据库功能已验证或批准读取数据库密码。

## 实际环境

Keycloak ontoaxis realm、ontoaxis-web confidential client、PKCE S256；本机8080已占用，当前应用与精确回调采用8082。
client secret与允许主体放在忽略的 .local 配置，测试密码仅通过临时环境变量传递，trace/录屏关闭。
详细运行和测试入口见[登录实现说明](../design/login-implementation.md)。


## 邮箱原因说明

实际realm的email用户资料required规则为 roles=[user]，用户显式requiredActions为空；客户端无浏览器认证flow覆盖，默认scope包含email。
观察到密码验证后进入Update Account Information，因此不是用户名密码错误，也不是OAuth2 Client协议自身要求邮箱。
VerifyProfile可以自动按用户资料规则要求补全，并不需要管理员先往用户requiredActions列表添加；见[官方用户资料说明](https://www.keycloak.org/docs/latest/server_admin/)。
用户此前直接登录的入口未经同条件对照，不推断其realm/SSO/认证上下文必定与本客户端相同。


## 身份源单一配置复验

按用户要求移除自定义issuer字段，标准OAuth2 provider issuer-uri是唯一配置来源。
access通过ClientRegistrationRepository读取keycloak注册信息，再组合稳定subject名单校验；未知注册、缺失签发者或不同issuer默认拒绝。
本地忽略配置与运行示例已迁移，不输出或改变client secret。
完整clean verify -Pweb通过，安全链测试现为10项（新增同主体不同issuer拒绝），真实Chrome两项登录/退出与异常回调用例通过。
本地服务已恢复到8082；不改变主体白名单、权限边界或上游配置。

## 配置职责与接口命名调整复验

- 将准入接口统一为 IdentityAdmissionService，并同步实现、过滤器、登录装配、字段、测试及当前设计说明；platform 定义契约、access 实现的依赖方向不变。
- AccessConfiguration 独立注册 IdentityAdmissionProperties，业务服务只通过构造器使用属性；新增两项独立配置绑定测试，覆盖名单绑定与缺省名单拒绝。
- 后端规范明确职责命名、配置装配归属和协作者字段命名；交付检查表同步，基础静态检查拦截业务类型混入配置注册/扫描/Bean 装配注解的常见写法，不替代完整 Java 语义分析。
- 实际执行 Maven verify -Pweb 成功，最终源码 verify 成功；10 项登录安全测试及 2 项配置绑定测试无失败、错误或跳过，前端类型与生产构建通过。
- 最终应用在 127.0.0.1:8082 启动，Chrome 两项真实登录/退出与异常回调用例通过；未修改 Keycloak 配置或本地秘密。
## 配置包归属调整复验

- AccessConfiguration 与 LoginSecurityConfiguration 分别迁入 access.config、platform.config，调用方及 Javadoc 引用同步更新；测试内部配置保留在测试类内。
- 后端规范与复查清单明确生产 @Configuration 类型归属模块 config 包或其子包；基础检查脚本新增包位置检查。
- clean verify -Pweb 及最终源码 verify 成功，12 项后端测试通过；迁移后的配置被实际应用扫描，8082 启动成功，Chrome 两项登录闭环用例通过。

## 端到端测试目录归属调整复验

登录用例迁入 frontend/apps/ontoaxis-web/e2e，Playwright 的 testDir 同步调整；执行命令仍为 pnpm --dir frontend test:login，产物路径及忽略规则保持有效。
应用与 E2E 分别检查类型，现有 typecheck 统一执行两者。新增 @types/node 24.19.4 为 Node 24 测试环境的类型定义（MIT 开发依赖），锁文件固定版本，不进入浏览器运行包。
前端格式检查、双范围类型检查、生产构建、声明边界检查均通过；迁移后实际发现并运行两项 Chrome 用例，全部通过、无跳过。
测试目录归属要求已写入前端规范，旧 frontend/e2e 空目录已移除；精确版本锁文件安装验证通过。

## 开发代理端口不一致修复复验

页面将会话查询非 401/403 错误及契约不匹配显示为通用连接提示。发现 Vite 开发代理固定指向 8080，而本枢实际后端监听 8082；8080 属于其他服务。
代理默认改为 8082，并支持 ONTOAXIS_BACKEND_URL 启动环境变量覆盖，登录说明同步更新。
核对实际进程：本枢 Vite 监听 5175，5173/5174 属于其他项目，未停止或修改其他项目。
前端格式检查、应用与 E2E 类型检查及生产构建通过；8082 与本枢开发端口 5175 的匿名会话均返回 401。

## 首次部署默认中文配置复查

新增无凭据的 ontoaxis 领域 JSON，启用国际化并默认 zh-CN；Compose 加入只读导入挂载和 --import-realm。部署说明同步首次部署、已有领域跳过及语言偏好优先级。
JSON 解析与默认语言包含关系检查通过；从 docker-compose 目录使用 .env.example 执行 docker compose config --quiet 通过，未读取真实部署凭据。
本次未重启当前容器或修改已有领域，也未在新数据库上验证首次导入；当前已有领域须单独更新语言设置。

## 控制器包归属调整复验

SessionController、CsrfController 分别迁入 access.controller、platform.controller，测试引用同步更新。后端规范明确生产控制器归属模块 controller 包或其子包，交付清单及基础源码检查同步增加此项。
完整 clean verify -Pweb 成功，12 项后端测试通过，旧包产物随 clean 清理。独立临时应用在 18082 启动，CSRF 端点返回 200/no-store，匿名当前用户返回 401，证明迁移后的控制器可实际扫描；验证后仅停止临时进程，未停止用户调试服务。

## 开发登录成功返回 Vite 复验

增加 LoginRedirectProperties，由安全配置注册并装配固定成功处理器。缺省返回 /；开发配置只允许明确端口的本机 HTTP(S) 根地址，拒绝外部地址、userinfo、查询/片段及协议相对 URL，请求目标参数和 Referer 无法覆盖配置。
本机忽略配置已追加 Vite 5175 返回地址（可由环境变量调整），模板和 README/登录说明同步；不改变 Keycloak 回调和 client secret。
新增 11 项测试，先确认待实现类型缺失导致失败，再实现后完整 verify -Pweb 成功；合计 23 项后端测试通过，前端类型和生产构建通过，边界检查通过。最终仅补充测试注释，无行为变更。
真实 Chrome 通过现有 Keycloak 完成登录，最终地址为 Vite 5175，刷新后登录状态仍有效。为保留用户 IDE 进程，使用新构建临时后端 18082，测试浏览器内转发认证/API 和回调；未修改身份平台回调登记，验证后停止临时进程。用户 IDE 后端需自行重启加载新实现。
默认 / 由成功处理器单测验证；本项不调整登录失败或 OIDC 退出后的目标。
