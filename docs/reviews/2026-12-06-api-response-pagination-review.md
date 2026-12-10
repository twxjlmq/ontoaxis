# API路由、分页及四类响应交付复查

## 用户要求与最终契约

落实类级公共前缀、功能动作接口名（角色/api/access/sysRole/list及list方法）、统一分页VO、基础/对象/集合/分页四类响应。用户进一步要求code为整型状态码，最终成功200、错误与真实HTTP状态一致；字符串业务码只保留内部异常与排查日志，不作为公开状态码。

复用原Service、仓储、鉴权、事务和前端Axios实例；提取platform.web的PageRequest及BaseResponse/DataResponse/ListResponse/PageResponse，PageData描述分页数据。没有引入自动响应包装Advice或新业务框架，没有变更DDL或身份平台配置。

## 逐项检查

| 项目 | 结果及证据 |
|---|---|
| 路由职责 | access各资源类级RequestMapping，读取方法list及/list；菜单、入口、导航独立Controller。session/current和csrf保留地址但使用统一数据响应，安全准入覆盖新的system路径 |
| 分页统一 | PageRequest绑定默认1/20、范围1..100000/1..100；两分页Controller复用VO，Service直接调用保留检查并共享最大值常量；OpenAPI复用Page/PageSize参数 |
| 四种响应 | Controller显式声明基础、对象、列表、分页类型；删除仅code/msg；分页data含items/total/page/pageSize；其他数据在data，no-store保留 |
| 整型状态 | 成功200，认证/准入、业务异常、MVC验证、未找到/方法错误/未预期错误均返回整型code及msg，HTTP状态保持；不使用OK字符串或success字段 |
| 前端统一解析 | platform严格检查整数code、字符串msg及code与HTTP一致后解包data，基础无数据返回undefined；不支持旧裸响应分支，401/403事件和动态CSRF保持 |
| 生成契约 | management及session快照同步包装和路径，响应扫描均为integer code/msg；重新生成TypeScript，应用及E2E类型检查通过，业务实体code等字符串字段没有误改 |
| 身份安全 | 过滤器错误只输出安全提示；内部错误码写受控日志，不暴露SQL、AxiosError或令牌；OIDC导航/退出仍为顶层浏览器流程 |
| 新HTTP回归 | 新增默认分页形状、自定义分页/非法参数、四响应分类3项；既有Controller路由和请求绑定、Bean Validation、认证/CSRF及错误测试同步 |
| 源码规范 | 新类型作者乌草坡、since0.1.0，方法/参数/返回说明；常量及字段注释、导入分组、条件边界、格式和行宽检查；新类型不使用仅inheritDoc占位 |
| 公开文档 | API统一设计、ADR-0022、前后端规范、服务职责与HTTP设计同步；历史计划/复查保留旧接口记录，不把历史记录当作当前契约 |

## 验证结果

- JDK25、指定Maven缓存、隔离Testcontainers PG18执行backend clean verify：82项测试，0失败、0错误、0跳过。包含分页默认/边界、四种JSON形状与int code、原并发授权/最后管理员/审计回滚。
- pnpm test:platform：7项通过；补强字符串200和小数200.5状态码拒绝，基础无data、裸数据及HTTP200业务失败拒绝；保留CSRF/取消/重定向/错误隔离。
- 前端应用与E2E类型检查、生产构建及5项模拟页面回归通过。
- 新dist构建测试前端镜像后，真实Keycloak+独立Nginx+隔离PG验证角色CRUD/权限/成员、菜单/入口/导航、会话Cookie/CSRF、版本/内置保护、刷新退出及后端重启通过；仓库真实服务Playwright用例通过。
- Spring Java Format、Maven validate、Prettier、check-boundaries.py、check-migrations.py、check-deployment-artifacts.py、git diff --check及更新文档链接通过。
- 最后仅源码注释与导入整理、不改变已验证行为；前端后续补充的整数拒绝断言已单独重跑7项测试。本次临时开发服务已关闭。

## 范围与限制

首次发布前直接切换路由与响应，不保留旧接口兼容别名；前端页面路由/access/roles与/system/menus保持，与HTTP资源地址区分。固定分页上限用于当前首期范围，不宣称已优化大偏移性能。框架元数据、静态资源、OIDC重定向/退出表单不包装JSON；其他新业务端点须遵循规范。

生产构建原有大包提示及开发ResizeObserver提示未扩大范围处理。没有操作原业务数据库、未提交代码；此前控制器拆分、功能目录、Axios及前端platform更名等未提交工作完整保留。
