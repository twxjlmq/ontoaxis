# 前端功能目录调整复查

## 范围与复用

此前只完成后端职责拆分，本次按用户建议将现有前端角色、菜单、登录功能整理为独立目录。检索access/system的SFC、API、公开index导出、应用模块注册及全部旧路径引用，复用既有页面与交互，不新建替代实现。

角色role目录为index.vue、edit.vue、authorization.vue、members.vue、api.ts；菜单menu为index.vue、edit.vue、api.ts；登录login为index.vue、api.ts。当前有效权限属于模块基础能力，保留src/api/authorization.ts。没有独立详情能力，不预建空view.vue；后续按view.vue规范落地。

## 逐项复查

| 检查项 | 结果与证据 |
|---|---|
| 职责及真实迁移 | 旧平铺SFC及management/session API文件移除，组件与专属请求同功能归档，无转发壳或空页面 |
| 引用与公开契约 | 所有迁移后相对import检查存在；模块仍导出LoginPage/RolesPage/MenusPage/fetchCapabilities/fetchNavigation，应用路由与模块注册不需修改 |
| 组件命名 | 短文件名index/edit使用defineOptions声明明确多词Ont组件名，局部导入与模板别名保持匹配 |
| 请求与类型 | HTTP路径、kernel唯一出口及contract类型保持；current capabilities请求从角色管理文件移到模块基础API，调用实现未复制 |
| 类型与产物 | pnpm --dir frontend build通过，包括应用及E2E类型检查和Vite生产构建；实际产物用于后续镜像回归 |
| 模拟浏览器 | 临时5187端口运行management.spec.ts，5项通过，覆盖窄屏角色CRUD/授权/成员、菜单恢复、撤权及增量授权；已关闭本次临时服务 |
| 真实浏览器 | 基于新dist构建测试前端镜像，真实Keycloak+独立Nginx+隔离PG验证登录、角色/权限/成员、菜单、CSRF、版本/内置保护、刷新退出和后端重启通过；已有真实服务Playwright用例通过 |
| 格式与边界 | Prettier检查、check-boundaries.py、check-deployment-artifacts.py、git diff --check通过；未耦合后端静态打包 |
| 文档 | 前端规范新增按功能目录及index/list/view/edit约定，修改API就近归属规则；新增前端功能目录设计并加入索引 |

开发服务在模拟交互期间输出过ResizeObserver通知提示，5项行为测试仍通过；本次目录移动未修改布局或观察器，未扩展范围去消除该框架提示。真实部署回归使用生产产物，不以旧镜像代替新代码验证。

本次未修改后端行为，不重复后端全量测试；此前后端控制器拆分改动完整保留。未操作原业务数据库、未提交代码。原文件无自定义源码替换，仅迁移路径、公开引用、拆出基础能力API及显式组件名。
