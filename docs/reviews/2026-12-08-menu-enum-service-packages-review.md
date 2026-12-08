# 菜单枚举及服务包结构交付复查

日期：2026-12-08。

## 菜单枚举与字段复查

- kind改为menuType，统一MenuType定义APPLICATION、DIRECTORY、PAGE。按钮仍属于页面operations，不混入导航树。DTO/Model及输出使用枚举，写入字符串经EnumValue验证后转换。
- 类型选项接口返回value/label/description，前端编辑与列表消费其名称说明；不再通过parentId推断应用。
- 复用SupportValue、SupportLabelValue；通用约束支持普通枚举名称、自定义字符串/数字值及枚举对象，支持集合元素；null交给必填约束，不自动修正大小写、空白、数字类型或ordinal。
- 修正父级、路由、权限、按钮整体替换、排序范围、版本及废弃entryCode说明；操作类型description的必填/可空描述与现有NotNull对齐。
- 按开发阶段约定直接修改建表及种子，测试使用隔离PG；没有删除或重置现有用户数据库。旧开发库需要重建后使用新结构。

## Service包结构复查

- 各模块service根包仅放接口，service.impl放实现及内部协作类；移除role/menu/identity/operation/permission/audit/initialization/support等额外Service子包及空目录。
- PermissionCatalogService、NavigationService明确公开接口与Default实现；仓储继续repository/repository.impl，不改业务职责、事务或授权边界。
- 更新调用方、配置、测试及规范；边界脚本强制两层结构，禁止再次创建单类功能子包。

## 验证结果

| 检查 | 结果 |
|---|---|
| 完整后端clean verify | 175项测试通过，0失败、0错误、0跳过 |
| OpenAPI和TypeScript契约 | 重新生成与check模式均通过，服务包迁移无契约漂移 |
| 前端生产构建及应用/e2e类型 | 通过；保留既有500kB分块提示，不扩展为性能重构 |
| 模块、包边界和迁移命名 | scripts/check-boundaries.py及check-migrations.py通过 |
| 浏览器 | 首轮22项中21项通过；旧类型/旧文案断言修正后，所属workspace-layout文件及真实管理闭环复验通过 |
| 真实部署闭环 | 当前后端jar、只读挂载的最新前端、隔离PG及Keycloak登录；枚举选项、Swagger UI、角色/菜单/权限/成员、CSRF与版本保护、退出、重启后重复均通过 |

曾发现测试容器使用旧前端镜像内容；通过只读挂载本次dist修正测试环境，未为旧接口增加兼容分支。复查未发现剩余阻断问题。未提交代码。
