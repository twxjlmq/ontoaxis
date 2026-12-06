# OIDC 登录诊断日志复查

- 日期：2026-12-06
- 范围：登录发起、授权请求消费、成功与失败日志；app 安全链接线；字段说明与安全日志要求。
- 依据：用户增加排查日志的要求、项目后端命名/注释/日志规范、安全性能规范及验证交付流程；按用户要求执行交付复查循环。

| 检查项 | 结果与证据 |
|---|---|
| 能力检索与复用 | 已检索现有安全配置、OidcUserService、准入过滤器、登录用例与日志设施；核对缓存的Spring Security标准仓库源码。新增OidcLoginDiagnostics包装既有HttpSessionOAuth2AuthorizationRequestRepository，全部实际授权判定仍由框架执行，不建立第二套认证 |
| 单一职责与归属 | platform.security.login拥有通用诊断，app.config注册唯一实例并接入登录链；不增加Servlet过滤器或独立认证存储，不在业务Service承担安全装配 |
| 命名与注释 | 新类型/内部record具备中文概要、作者乌草坡与since 0.1.0，公开日志方法logAuthenticationSuccess/Failure明确只记录结果；构造器、辅助方法、参数及record组件说明齐全，继承方法不添加inheritDoc占位 |
| 格式和导入 | Spring Java Format通过；新生产类型物理行宽不超过120，日志模板仅作编译期常量拆分，运行数据保持参数化；测试显式导入，无通配或重复框架全限定引用 |
| 正常关联 | instanceId+attemptId关联发起、回调、结果；真实日志验证3次成功均存在同编号发起和MATCHED回调，两个后端运行实例可区分 |
| 失败与边界 | 覆盖无会话、无state、摘要不匹配、无诊断快照、原标准请求丢失和未进入仓库；没有快照不创建新会话、不依据摘要重建授权请求。错误分类只作为线索，不宣称自动定位具体人为原因 |
| 仓库语义 | 标准请求保持同一对象，state/PKCE/nonce不修改；一次性消费、旧state不消费新请求、null保存及没有诊断元数据的已有标准请求均验证通过 |
| 原有安全行为 | 新安全链测试先在未接线时失败，接入后通过；真实HTTP链测试验证未知及不匹配回调继续拒绝，失败清理原会话及固定跳转保持。绝不关闭state/PKCE、CSRF、准入或会话固定攻击防护 |
| 秘密与日志注入 | 捕获日志断言不含state、授权码、Cookie、nonce、verifier、异常消息、URL查询串和秘密标记；不输出摘要、认证对象、claims或异常堆栈。Host字符/长度受限，错误码白名单，未知文本归类。不存在通过DEBUG放开秘密的分支 |
| 性能与容量 | 每会话最多一个小型快照，匹配消费后删除；摘要输入长度受限，不新增全局无界缓存；仅记录登录阶段，不为每个API增加INFO日志 |
| 后端回归 | 原全量Maven verify通过102项；补充分支/失败清理后相关安全verify通过，累计104项测试报告失败0、错误0、跳过0。测试导入整理后再跑相关日志及安全链测试 |
| 实际集成 | 独立Nginx、临时后端及隔离PG，真实Keycloak登录、管理浏览器用例、退出和重启后回归通过；未重启用户后端或修改真实Keycloak配置 |
| 文档与边界 | 登录说明记录字段、分类、耗时语义和不确定性；安全规范固化日志边界。check-boundaries及git diff --check通过；不涉及前端/公开API/表结构，无需新增契约或迁移 |

记录保留在本地忽略日志：.local/oidc-diagnostics-red.log（未接线失败证据）、oidc-diagnostics-verify.log、oidc-diagnostics-security.log、oidc-diagnostics-review-test.log、oidc-diagnostics-real.log。真实诊断关联检查使用.local/management-browser.log，仅输出汇总，不输出认证参数。

本次增加排查能力，不宣称已复现或修复用户此前那一次会话丢失事件的具体根因。重启后端后新日志生效，代码尚未提交。
