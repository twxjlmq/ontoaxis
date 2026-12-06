# ADR-0023：最终安全策略由应用装配

- 日期：2026-12-06
- 状态：用户确认。

LoginSecurityConfiguration原位于platform，但定义全应用URL匹配、两条SecurityFilterChain顺序、业务API白名单、默认拒绝与登录退出接线，属于最终应用策略。将其迁至io.ontoaxis.app.config；通用OIDC用户服务、准入过滤器及扩展接口留platform，准入/角色实现留access。

LoginRedirectProperties保留platform的安全目标校验与公开配置契约，由app注册绑定。清除其对应用配置的Javadoc链接，禁止platform反向引用app。成功处理器工厂仍保持包内可见，其测试移至app.config而不为测试扩大生产可见性。

仅调整模块拥有者，匹配规则、链顺序、会话/CSRF与HTTP响应保持；模块内部配置不全部上收app。通过全量安全测试和真实登录管理回归验证装配。当前责任说明见[身份详细设计](../design/foundation-identity.md)。
