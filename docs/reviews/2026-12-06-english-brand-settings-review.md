# 英文品牌及系统设置入口复查

- 日期：2026-12-06
- 范围：产品显示品牌、固定设置入口、设置首页、管理能力过滤及本机首次管理员配置。
- 依据：用户两项调整要求、当前工作台设计、前端规范、身份/初始化设计与安全及交付规范。

| 检查项 | 结果与证据 |
|---|---|
| 原因取证 | 只读检查当前业务库：初始化未完成、身份角色关联0、已有菜单3。此前仅登录白名单不能获得配置权限，入口被隐藏；不是缺少菜单表或Keycloak账号 |
| 品牌范围 | 登录标题、登录按钮、浏览器标题、品牌aria标签和工作台默认标题改为OntoAxis；不修改业务菜单语言及真实用户昵称。活跃显示源码无“本枢”品牌残留 |
| 可发现性 | 顶部“系统设置”、左下“设置”固定显示，/settings不依赖动态菜单；设置页面提供角色/授权与菜单配置，空动态导航也可管理 |
| 权限边界 | 所有已登录用户可看只读设置壳；卡片按各自权限过滤，无权限明确提示。requiredPermissions优先，authenticatedOnly不能覆盖业务门禁，后端RequiresPermission和API规则未改 |
| 组合与路由 | apps/settings/index.vue只组合已有能力，不新增接口或跨业务包依赖；标准router配置唯一声明路径，组件按name跳转，RouterView只给设置组件传管理links，不给其他页面注入无关attrs |
| 本机初始化 | 仅在被Git忽略的配置中启用原有首次管理员流程、指定ontoaxis；不直接改库、不伪造完成标志、不使用Keycloak Admin API。本机需重启后端、从首页重新登录后才绑定；不宣称已授予当前会话管理权限 |
| 交互与视觉 | 桌面及390宽度检查固定入口、设置卡片、活动态、空权限提示及无横向溢出；无作用的应用搜索在设置页隐藏。截图在.local，仅使用模拟数据 |
| 类型与风格 | 前端应用/E2E类型、生产构建、Prettier及git diff --check通过；未新增Java/SQL/依赖/生成契约，不需数据库迁移 |
| 失败用例 | 新增测试在旧品牌/无入口实现上先失败；补全后12项管理/工作台/设置交互全部通过，最后调整后3项设置测试复验通过 |
| 初始化验证 | 既有SystemInitializationTest与ConfigurationTest共15项无失败、错误或跳过，使用隔离PG验证首次绑定、回滚、并发、重启与重复用户名保护 |
| 真实集成 | 独立Nginx+临时后端+隔离PG，真实英文登录、设置到角色/菜单路径、退出和重启再次登录通过；不重启用户现有IDE进程、不在实际业务库提前执行初始化 |
| 文档与秘密 | 工作台、前端职责、初始化说明及README同步。git check-ignore确认真实本机配置忽略，未输出或提交client secret/密码；测试凭据仅临时环境变量 |

本次没有重建或直接修改当前数据库。用户需重启后端并用ontoaxis从首页重新登录；随后顶部“系统设置”→“菜单管理”可配置应用/分组/页面。代码尚未提交。

证据：.local/settings-entry-red.log、settings-build.log、settings-browser.log、settings-entry-final.log、settings-initialization-tests.log、settings-real.log、settings-visual.log；system-settings-desktop.png、system-settings-mobile.png。现存前端大包提示与Chrome默认截图通道问题未扩展为本次框架调整；截图使用此前单独采集脚本。
