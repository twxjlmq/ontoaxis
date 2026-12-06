# 移除免数据库登录配置复查

- 日期：2026-12-06
- 范围：删除过时 profile、删除旧白名单登录模板、统一正常启动文档，清理初始化失败提示及注释。
- 依据：用户移除要求、项目启动设计、后端配置职责及验证与交付规范；按用户要求执行交付复查循环。

| 检查项 | 结果与证据 |
|---|---|
| 删除范围 | 删除 application-login-local.yaml 与旧 application-login.properties.example；保留默认 application.yaml、初始化配置模板及被忽略的本机真实配置。没有读取、修改或输出真实凭据 |
| 启动说明 | README、登录说明、初始化说明、独立部署及管理说明均采用正常数据库模式，IDE 不再要求调试 profile；配置模板统一指向 application-initialization.properties.example |
| 代码与安全边界 | 仅清理误导性注释及初始化失败提示，不移除缺少数据源时失败关闭的防御逻辑，不改变角色、准入、事务或审计行为。相关测试预期同步修改 |
| 文档与历史 | 活跃源码及设计无旧 profile 引用，已更新文档的相对链接检查通过；历史复查保留原始事实，ADR0013 增加后续决策说明 |
| 命名、注释与格式 | 无新增 Java 类型、方法、参数、依赖或表；原作者、版本和方法契约保留，注释说明缺少上下文时的拒绝行为。Spring Java Format 及 git diff --check 通过 |
| 构建与资源删除 | Maven clean verify 成功，直接检查新 JAR：保留 application.yaml，不含已删除 profile；clean 避免旧 target 资源残留 |
| 行为回归 | 初始化配置、登录安全链和登录跳转共26项测试，失败0、错误0、跳过0；缺少数据库的初始化拒绝测试通过 |
| 模块边界 | scripts/check-boundaries.py 全部通过；没有更改前端或生成契约，无需重复前端/浏览器验证 |

本次未启动或重启用户正在使用的后端，未变更实际数据库或 Keycloak 配置。本次无持久化结构变更，不需要迁移。代码尚未提交。

本地验证证据：.local/remove-login-local-format.log、.local/remove-login-local-verify.log 及新 JAR 内容检查。实际本机配置若仍存在旧 profile 参数，启动时应清除；正常数据源与 Keycloak 配置继续必需。
