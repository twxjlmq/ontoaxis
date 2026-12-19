# 前端统一HTTP请求

## 归属与依赖

业务功能api.ts继续调用@ontoaxis/web的requestJson，只有platform的http.ts创建Axios实例。直接依赖精确锁定axios 1.22.0，许可证MIT，工作区锁文件记录解析与完整性；不向业务包暴露Axios实例或AxiosRequestConfig。

依赖核实依据为[官方发行说明](https://github.com/axios/axios/releases/tag/v1.22.0)、[固定版本Fetch adapter源码](https://github.com/axios/axios/blob/v1.22.0/lib/adapters/fetch.js)及[请求配置](https://axios-http.com/docs/req_config)。Axios本身不替代CSRF、会话和业务授权。

## 公共调用契约

requestJson(path, body?, options?)保持原有两参数兼容；无body为GET，有body为POST。body保持原有JSON.stringify语义，包含JSON字符串作为值时不将其误当JSON对象。成功响应先校验整型code、字符串msg并确认code与HTTP状态一致，再统一解包data为unknown，由功能API使用contract类型及校验器解析；基础响应无data时返回undefined。

流式 POST 通过 `requestStream` 复用同一 Axios 实例、地址校验、取消与 CSRF。响应采用换行分隔的 JSON，每帧均须完整换行，按 UTF-8 增量解码。单次上限 1 MiB，默认超时 60 秒。调用方检查终止帧，断流不得重放写请求。前端停止接收不代表已提交的操作回滚。

RequestOptions仅开放signal和timeoutMs，不允许业务覆盖地址、适配器、Cookie或CSRF策略。默认每次网络请求30秒，可覆盖为1至300000毫秒正整数；CSRF查询和业务请求分别受此限额，不是整个组合用例的总期限。signal同时传给CSRF与业务请求。没有自动重试，尤其不重放写入命令。

## 同源与安全行为

- 只允许同源/api/路径，拒绝绝对跨源地址、双斜杠及归一化后路径逃逸；非法输入不回显原文，也不发送CSRF查询。
- 使用Axios官方Fetch adapter，保留redirect:error与cache:no-store；其缺省凭据为same-origin，不启用跨域凭据。不能换成无法禁止自动跟随重定向的配置而未验证兼容性。
- 每次写入重新读取/api/session/csrf，使用服务端headerName和token；关闭Axios自动XSRF注入以避免另一套Cookie推导覆盖框架token。CSRF失败时不发送后续写入。
- 401/403由统一响应拦截器转换为HttpError(status)，每个失败请求触发一次ont-session-invalid；不自动刷新令牌、跳转或重试命令。
- 超时、取消、网络/重定向失败不发送会话失效事件；只返回安全的错误信息。AxiosError及其config、request、response不传播给页面，不泄漏秘密或服务端原文。
- 响应按文本严格JSON.parse，避免Axios静默将非法JSON作为字符串返回；JSON解析失败返回安全错误。调用方类型仍为unknown。

登录仍使用顶层导航到后端OAuth2入口，退出仍提交带当前CSRF的顶层表单；这两种浏览器跳转不改为Axios请求，也不在前端保存OAuth令牌。

## 验证与范围

pnpm --dir frontend test:web使用Node内置测试及真实本地HTTP服务验证底层行为，不新增测试框架。浏览器模拟交互与真实Keycloak+Nginx回归验证Cookie、会话和产品页面；Node测试不冒充浏览器Cookie验证。

本次不新增上传/下载产品API；未来按实际契约在platform扩展，不能让业务页面自行创建第二套客户端。生产构建已有大于500KiB分包提示，本次不宣称已完成包体优化。

当前响应包装与分页以[API统一契约](api-response.md)为准；CSRF同样从data读取，认证/准入/异常的错误基础响应只含整型code和字符串msg。
