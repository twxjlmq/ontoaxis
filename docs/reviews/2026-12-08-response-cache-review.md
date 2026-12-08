# Controller返回与缓存策略复查

日期：2026-12-08。

普通系统管理、权限、导航、会话及CSRF接口直接返回BaseResponse、DataResponse、ListResponse、PageResponse；异常处理、登录重定向继续使用ResponseEntity维护真实状态。JSON结构、路由、权限、事务及状态行为不变。

platform的NoStoreInterceptor只设置响应头，app的ApiCachingConfiguration按/api/session/**、/api/access/**、/api/system/**注册。preHandle在业务及参数解析前执行，成功与MVC异常均保持no-store。安全链提前拒绝保留其已有缓存头设置。非适用业务路径和静态路径不由此拦截器覆盖。

验证：完整回归发现4项旧测试依赖Controller/异常对象直接携带缓存头；修正独立MVC测试装配，并将异常缓存断言迁入真实MVC配置测试后复验通过。测试报告合计177项、0失败、0错误、0跳过。新增配置测试覆盖三类路径、异常409和不受影响路径；相关路由、参数绑定、鉴权与登录测试通过。OpenAPI快照比较通过，无需前端契约变更。模块边界检查通过。

已同步后端规范及统一响应设计。前端未修改，未重复运行无关UI构建。未提交代码。
