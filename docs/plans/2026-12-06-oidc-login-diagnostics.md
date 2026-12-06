# OIDC 登录诊断日志

用户授权增加登录排查日志。复用标准 HttpSessionOAuth2AuthorizationRequestRepository，仅包装观察，不替代认证或修改 state/PKCE 决策。

1. platform 新增 OidcLoginDiagnostics，在同一会话中保留单个有界诊断快照；记录服务器生成的 attemptId、实例编号、起始主机和时间，state 只保存摘要用于诊断，不输出原值或摘要。
2. app.config 注册并接入授权请求仓库、成功及失败处理器。失败记录安全分类、会话/请求参数存在性、匹配结果及耗时，继续原来的会话清理和固定跳转。
3. 测试标准仓库一次性消费、替换请求、无会话/无请求/state不匹配，以及日志不含授权码、Cookie、state、nonce、PKCE、令牌、异常消息或URL查询串。验证实际安全链与真实登录回归。
4. 更新日志字段说明及复查记录。无需全局DEBUG、全请求日志或新的认证机制，不修改真实身份平台配置。
