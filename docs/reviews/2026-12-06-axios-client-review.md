# 前端Axios接入复查

## 检索、选择与边界

用户确认将kernel原生Fetch封装改为统一Axios。检索kernel/http.ts、业务功能api.ts、会话事件消费者、现有浏览器用例及Axios固定版本源代码，保留requestJson公共协议及原登录/退出方式。只在kernel添加axios 1.22.0，MIT许可证，锁文件完整性锁定；不新增测试框架。

单例使用Fetch adapter以保留redirect:error与no-store，凭据使用其实际缺省same-origin。构建曾发现withCredentials类型仅支持boolean，已核对固定版本源码，移除非法字符串配置，未用类型断言绕过；真实HTTP测试逐个核对Request的credentials/redirect/cache，真实浏览器验证会话Cookie。

## 结果

- pnpm test:kernel的6项真实本地HTTP测试通过：GET/POST与每次新CSRF、对象/字符串body序列化、401/403单次事件和错误隔离、CSRF失败禁止写入、超时取消不重试、重定向拒绝、严格JSON、跨源/路径逃逸及超时上限。
- 严格JSON避免静默解析；AxiosError/config/response不传给页面，URL校验错误不回显原文。RequestOptions只开放signal/timeoutMs，不允许覆盖安全配置。未引入自动重试。
- pnpm build通过，包含应用和E2E类型检查；Prettier、check-boundaries.py、check-deployment-artifacts.py及git diff --check通过。静态门禁新增业务包禁止直接Axios/fetch，范围是显式导入/调用，非完整AST检查。
- management.spec.ts的5项模拟页面回归通过：CRUD、授权成员、菜单、401/403、并发授权与撤权；本次临时5187开发服务已关闭。
- 使用新生产dist构建测试Nginx镜像，真实Keycloak+独立Nginx+隔离PG回归通过，包括Cookie/CSRF、角色/权限/成员、菜单、刷新、退出及后端重启；仓库真实服务Playwright用例通过。
- 私有镜像审计端点不存在，未修改项目源配置，改用npm官方审计端点后生产依赖报告0项已知漏洞；没有将首次审计失败解释为安全通过。
- 维护状态与配置依据记录于详细设计的官方源链接；ADR-0020、前端规范、技术选型、SOP及设计索引同步。

## 范围及现有限制

默认30秒是每次网络请求，不是CSRF加业务的总期限；上传/下载产品API尚未实现。原生产构建仍有大于500KiB分包提示，开发交互仍有ResizeObserver通知；没有宣称本次消除这些提示。没有后端行为变更，不重复后端全量测试；前序未提交工作保留。未操作原业务数据库、未提交代码。
