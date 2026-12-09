# 菜单类型与通用枚举校验

## 菜单与按钮的关系

业务管理界面包含应用、目录、页面和按钮四类内容。导航树只保存前三类，按钮仍是页面下的 operations 操作绑定，不渲染为侧栏菜单，也不绑定前端路由。

| menuType | 名称 | 父级 | 路由、页面访问权限、按钮操作 |
|---|---|---|---|
| APPLICATION | 应用 | 必须为空，作为根节点 | 不允许填写 |
| DIRECTORY | 目录 | 必须是应用或目录 | 不允许填写 |
| PAGE | 页面 | 必须是应用或目录，不能包含子菜单 | routePath、accessPermissionCode必填，operations按需配置 |

MenuType 是跨导航契约的中立枚举，放在 platform.enums，system和access都可使用，不引入直接模块依赖。它复用 core 的 SupportLabelValue，提供稳定value、中文label和配置description。输出和持久化使用稳定字符串，不保存ordinal。

DTO、Model及展示VO使用MenuType。HTTP写入VO使用字符串与 `@EnumValue(enumClass = MenuType.class)`，让无效输入形成字段级校验错误；校验通过后转换为枚举DTO。OpenAPI引用同一个MenuType枚举，前端类型从其生成，不手写另一套范围。

`/api/system/menu/type-options` 返回 ListResponse，元素为 `{value,label,description}`，要求菜单read权限；编辑下拉、列表名称和类型提示都读取这些选项。前端和access不再通过parentId猜测应用类型。改变类型不改变父级规则，完整业务用例仍校验树、循环、深度及页面路由唯一性。

## 字段语义

- parentId：应用必须为空；目录、页面必须填写所属应用或目录的稳定标识，不假设所有菜单ID都是UUID。
- name/icon：名称最多80字符；图标必须来自已支持的图标库，最多40字符。
- sortOrder：0至100000，越小越靠前，同序由稳定标识排序。
- enabled：控制导航和子树是否展示，不自动撤销角色已经获得的功能权限。
- version：更新必须提交当前版本，过期返回409；创建省略。更新为整体替换，不把null当作“保留旧值”。
- routePath：仅页面配置，必须为已实现的站内绝对路径，不接受外部地址、查询参数、片段或路径跳转；填写路径不会生成Vue页面。
- accessPermissionCode：仅页面配置，选择已声明、已启用的read授权编码；不能通过填写字符串生成后端接口。
- operations：仅页面配置，最多50项，每项选择操作类型和实际功能权限；同一类型不重复。省略或空列表表示无按钮操作，更新时整体替换。
- entryCode：废弃保留字段，不参与路由或授权；新配置留空，应用和目录必须为空。当前实际配置使用routePath与accessPermissionCode。

同时复查其它写入VO：描述必填/可空必须与Bean Validation一致。操作类型description当前@NotNull，允许空字符串，但不能省略或传null；不能把“可为空字符串”写成“可省略”。

## EnumValue的使用

```java
@EnumValue(enumClass = MenuType.class)
@NotBlank
String menuType;
```

- 普通枚举按name校验；实现SupportValue的枚举按getValue校验，不使用ordinal。
- 支持字符串、数字、枚举对象和标注到集合元素上的约束。指定枚举类后自动读取范围，不维护额外正则或允许值数组。
- 严格区分大小写和空白，不把字符串数字自动转换成数值，不把Integer与Long等类型自动等同。字段类型应与getValue返回类型保持一致。
- null交给NotNull/NotBlank决定；范围验证不替代必填、长度、菜单树和权限等业务校验。
- 枚举对象必须来自指定枚举类；不能因另一个枚举恰好有同名值而通过。
- getValue必须稳定、非空且唯一，只返回字符串或数字；重复/空值属于配置错误。校验器初始化时收集不可变集合，无全局可变缓存或任意方法反射。
- 实现SupportValue不会自动改变JSON编码。使用自定义对外枚举编码时，需同步明确JsonValue等序列化规则，并验证OpenAPI和真实JSON一致；MenuType已显式使用JsonValue。

## 开发数据库与验收

遵循当前开发阶段不保留旧模型兼容分支的要求，直接调整V007建表及相关种子：字段为menu_type，值为APPLICATION/DIRECTORY/PAGE。已执行旧SQL的开发库不能直接沿用旧Flyway校验和，需要按开发流程重建；本次没有删除或重置现有用户数据库。

验证覆盖枚举范围、普通/自定义值、null、大小写、空白、ordinal、集合和错误字段类型；HTTP非法类型400、类型候选、三个菜单类型持久化、父子组合、导航过滤与按钮权限；OpenAPI/TypeScript可复现、前端类型和真实登录管理闭环。

## 通用选择组件选项

platform.vo.ValueLabelVO<T> 提供 value、label；ValueLabelDescriptionVO<T> 增加 description。两者可直接承载字典或业务候选，不限定枚举值，value 保留 String、Integer 等实际类型。均有 Schema 字段说明。

platform.enums.EnumUtils.toValueLabelList(枚举类.class) 将实现 SupportLabelValue<T> 的枚举转换为基础选项；toValueLabelDescriptionList 将实现 SupportLabelValueDescription<T> 的枚举转换为带说明的选项。返回不可修改列表，按枚举声明顺序排列，不用 ordinal 或反射猜测元数据；null 类型明确报错，空枚举返回空列表。

菜单类型接口使用 EnumUtils.toValueLabelDescriptionList(MenuType.class)，JSON 仍为 value、label、description，value 为 getValue() 的稳定字符串。OpenAPI 和前端类型从接口重新生成，不再使用仅限枚举的 EnumOptionVO。

通用枚举操作统一归入 EnumUtils，可按实际需求扩展枚举名称、值或展示文本的查找，不按单个使用场景另建工具类；不在其中加入菜单等具体业务规则。当前已实现选项列表转换，查找方法待对应业务需要时增加。
