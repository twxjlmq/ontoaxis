# API路由、分页与响应契约统一

用户要求：类级统一路由前缀、功能动作命名、公共分页VO及四类响应。本次同步现有全部JSON接口、错误出口、OpenAPI、前端解析与测试，登录/OIDC/退出的顶层导航不改为JSON。

约定：成功code=200、msg=成功；错误code与真实HTTP状态一致，整型状态码。内部字符串业务码仅用于异常与日志。BaseResponse仅code/msg；DataResponse和ListResponse增加data；PageResponse.data为items/total/page/pageSize。分页PageRequest统一默认1/20与上限100000/100，保留Service边界输入检查。

管理资源改为单数前缀，读取集合使用/list；角色/api/access/sysRole，关联/api/access/sysRole/{roleId}/permission或member。权限目录/permission/list、身份/identity/list、当前权限/current-permission/list。菜单/menu/list，入口/entry/list，导航/navigation/list均在/api/system。session/current与csrf路径保持，响应统一。删除只返回BaseResponse。

- [x] platform定义分页及四响应类型，替代ApiError；统一Security/准入/异常错误字段为msg。
- [x] 调整控制器类级前缀、方法命名、分页绑定、返回类型及两个独立菜单读取控制器。
- [x] 更新路径和OpenAPI响应包装，重新生成前端契约；platform请求出口统一校验和解包，四种响应不在页面重复处理。
- [x] 同步Java/浏览器/HTTP测试，验证分页默认/边界、四种JSON形状、错误HTTP状态和会话CSRF。
- [x] 后端clean verify、前端测试/构建、真实登录管理回归及规范/设计/ADR复查。开发阶段不保留旧接口别名，不操作原库，不提交代码。

验收证据见[交付复查](../reviews/2026-12-06-api-response-pagination-review.md)。
