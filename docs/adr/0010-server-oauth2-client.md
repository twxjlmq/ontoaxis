# ADR-0010：通过 Spring Security OAuth2 Client 集成 Keycloak

- 日期：2026-12-04
- 状态：按用户明确要求采纳，待工程实施及真实身份平台验证。
- 依据：用户要求将登录细化到基础模块详细设计，并指定 spring security oauth2-client 接入。
- 关联：[详细设计](../design/foundation-identity.md)、[访问需求](../requirements/access.md)、[技术选型](../OntoAxis_技术选型.md)。
- 部分取代：ADR-0004 的公共浏览器 client 和浏览器令牌处理方案；后续 ADR 的业务身份、授权、PG18 与模块边界保留。

## 决策

后端采用 OAuth2 Client 的 oauth2Login，作为 confidential OIDC client 使用授权码及显式 PKCE S256；
框架处理回调与代码换令牌，secret 和 authorized client 只在服务端，浏览器采用同源会话 Cookie + CSRF。
普通业务请求不再依赖浏览器持有 Keycloak JWT，kernel 管 CSRF、401/403 和本地 UI 状态，不负责登录令牌刷新。

platform 负责认证/会话技术接线并声明准入端口，access 管准入、身份映射、角色、当前用户和管理 API，app 装配。
system 继续拥有通用管理业务，不新增 ont-auth、网关或独立 BFF 服务；应用仍是一个进程。
对外 JWT/PAT API 与浏览器会话隔离过滤链，共用业务授权，Resource Server 不被 OAuth2 Client 替代。

## 代价与验证

增加服务端会话管理、CSRF 与 authorized-client 生命周期；首期内存会话重启需重新登录，不默认增加持久会话组件。
OIDC 退出与上游停用分别验证，不承诺本地退出立即撤销所有 JWT/PAT。
原需求中的浏览器 token 保存/刷新改为服务端方案，具体域名、时间窗口和管理范围仍需部署确认。
按详细设计验证真实登录、半成功清理、会话固定防护、CSRF、退出、认证链隔离和撤权；本文不表示功能已实现。
