# 前端命名、Element Plus 风格与实现规范

[规范索引](README.md) · [设计原则](design.md) · [安全与性能](security-performance.md)

格式和组件组织参考 [Element Plus Prettier][prettier]、[ESLint][eslint] 与[按钮组件][button]。
以下业务架构、交互和资源要求是本项目规则，不把上游私有工具与全部插件当作应用必选依赖。

Prettier 执行根目录 .prettierrc.json，提交暂存文件自动格式化；命令与排除范围见[自动格式化](formatting.md)。

## 格式与命名

- F-01：UTF-8、LF、4 个空格缩进，无尾随空格；JS/TS 单引号、无分号，尾逗号使用 es5。
- Prettier 目标行宽 80，不能自动折行的内容按语义处理；手写代码行上限 120，生成物不手改。
- SFC 默认 template → script lang="ts" setup → style scoped；模板多属性跨行，每行一个属性。Vue/HTML的非自闭合开始标签以最后一个属性后的`>`结束，不另起只包含`>`的行；标签内容及完整结束标签按结构换行。自动执行采用bracketSameLine=true、htmlWhitespaceSensitivity=ignore，与4空格缩进配合；不手动拆开`</标签名>`。
- 组件名 UpperCamelCase、多词语义，文件/目录 kebab-case；复用组件不使用 El 前缀。
- 公共自有组件使用 Ont 前缀，模板使用对应 kebab-case，如 OntObjectTable / ont-object-table。
- composable 使用 use 前缀，如 useObjectQuery，文件 use-object-query.ts；纯格式化函数不伪装成 use 函数。
- 变量/函数 lowerCamelCase，类型 UpperCamelCase，布尔状态用 is/has/can 或明确的 loading/disabled。
- 事件表达业务结果，如 selection-change、submit；事件处理用 handleSubmit；v-model 遵循 update:modelValue 协议。
- API 语义函数用 fetchObject、executeAction 等用途名；onXxx 用于事件订阅/回调约定，不混作任意函数前缀。
- Vue 模板使用明确闭合、多词组件与稳定 key，禁止索引作为会重排业务数据的身份键。

### 请求与事件处理示例

遵循[调用路径与可读性](design.md#调用路径与可读性)。页面处理器表达具体操作，事件名继续遵守组件契约。请求完成后再解析和更新状态，保留取消信号和原有错误处理。

```ts
function loadRuleVersion(version: number) {
    return perform(async () => {
        const ruleId = current.value?.id ?? id
        const detail = await fetchRule(ruleId, version, controller.signal)
        return applyRuleDetail(detail, version)
    })
}
```

只有单次事件透传时，模板可直接使用 `@row-click="emit('select', $event)"`。有校验、参数转换或状态变更时，使用具名处理器。

## TypeScript 与契约

- F-02：启用 strict；跨端请求、响应、枚举编码从 @ontoaxis/contract 生成，不手写同义副本。
- Props、页面状态、模块注册契约和 UI 派生类型可以本地定义；不要将全部前端类型反向塞进后端契约。
- 类型导入使用 import type，运行值与类型分组；禁止未声明依赖、深路径穿透及业务包互相 import。
- 外部未知数据使用 unknown 并在边界校验；避免 any、非空断言和连续类型强转掩盖契约错误。HTTP 出口使用 Axios 严格解析 JSON，应用边界只校验统一响应结构及业务状态。
- 合法 null、缺失与空集合分别处理；不能用 truthy 判断吞掉 0、false 或空字符串的业务含义。
- 金额与大整数依照生成契约处理，日期显示使用明确时区；禁止 Number 转换导致标识或金额失真。
- 条件分支覆盖状态联合的合法值，不支持字段控件/Schema 类型明确拒绝，不能偷偷降级为文本并提交。

## 组件契约与逻辑组合

- F-03：采用 Composition API 与显式 props/emits；props 不直接修改，编辑状态通过受控本地副本或 v-model 传递。
- 路由页面和大型设计器按需加载。通过包公开的页面加载函数或子路径导入，避免仅使用接口时加载整组页面。排查构建体积时同时核对单个分块与页面实际请求总量。
- 页面负责用例编排，业务组件负责明确交互，UI 包仅包含通用展示；renderer 负责配置到界面的渲染契约。
- 使用 slot、composable 和组件组合复用；不复制 Element Plus 源码或引入其 hooks/utils 私有入口。
- 仅使用 Element Plus 正式导出，不能依赖源仓库中的 @element-plus/components 等内部路径。
- defineExpose 仅暴露实际调用需要的能力，父组件不通过 ref 随意操纵子组件内部状态。
- Props/Emits 跨调用方复用时拆到明确的类型文件；仅本组件使用时就近维护，不为目录形式强制拆文件。
- computed 表达派生状态，watch 仅用于必要副作用，不用深度 watch 复制可以计算的数据。
- 共享状态需有拥有者和生命周期；页面临时筛选/弹窗状态不默认放全局 store。
- 文件和方法按完整职责拆分，不设机械行数门槛；状态、请求、表单与展示互相缠绕时必须重构职责边界。

## 请求、交互与表单

- F-04：功能专属请求放 src/<功能>/api.ts，跨功能的模块基础请求放 src/api；两者均封装业务语义，唯一 HTTP 出口为platform的Axios封装；业务模块不能直接fetch、导入Axios或创建请求实例；浏览器由 platform 统一处理 Cookie/CSRF 和 401/403，不持有 Keycloak 登录令牌、不自行刷新。
- 请求有加载、空、失败与重试状态；过期查询结果不能覆盖最新筛选，支持取消或请求序号判旧。
- 提交前验证表单，loading 阻止重复交互；后端仍以幂等和版本保证正确，不能只靠按钮禁用。
- 异步进度与取消显示真实状态，取消等待不代表后台或外部副作用已经停止。
- 弹窗使用组件 footer，主要按钮右侧、取消左侧；保留内容间距与错误信息空间。
- 创建/编辑保持必填标记、校验、回填与清理一致，关闭后不能泄漏上次对象或敏感字段。
- 对象引用按类型与实例选择，避免手填内部标识；所有查询选项也受后端授权限制。
- 下拉框的候选项和已选值显示可读名称，内部 ID 只用于绑定和提交。需要区分重名时补充用户名、部门路径等业务信息，避免重复展示相同内容。
- 表单控件和按钮尺寸优先服从全局配置，不逐页强制不同尺寸；图标不替代清晰文案。
- 管理列表统一复用 `OntRecordColumns`，详情复用 `OntRecordDetails`，按响应的 `audit` 展示创建人、创建时间、修改人、修改时间。姓名为空时显示已记录的人员标识，均无则显示“—”。未发生后续修改时列表可展示创建信息，已有独立修改时间但修改人未知时不得推断为创建人。
- 历史版本按发布、部署、保存等业务语义显示当次人员和时间。运行记录显示发起人和执行时间，禁止用当前负责人、登录人或当前版本覆盖历史。审计字段只读，不随新增或编辑请求提交。
- 前端只展示后端授权结果，不能复制对象权限/审批规则，也不能因 UI 隐藏就省略后端检查。

## 样式、可访问性与渲染

- F-05：复用 Element Plus 组件与 --el-* tokens；自有样式使用 ont- 业务命名空间与语义化 CSS 变量。
- 遵守[优先复用与简洁实现](design.md#优先复用与简洁实现)。已有业务组件能满足需求时直接使用。实现面板或卡片布局时优先使用 `el-card`，通过 `header`、默认和 `footer` 插槽组织内容，使用 `shadow`、公开样式属性及主题变量调整外观，避免手写同等容器、边框、阴影和分隔线。可点击卡片保留链接或按钮的键盘操作与可访问名称。
- 同类组件的外观统一调整。按[官方主题定制](https://element-plus.org/zh-CN/guide/theming)在 [styles/element/index.scss](../../frontend/apps/ontoaxis-web/src/styles/element/index.scss) 和 [暗黑变量](../../frontend/apps/ontoaxis-web/src/styles/element/_dark.scss) 中通过 `@forward ... with` 配置需要改变的变量，再用 `@use` 加载官方样式。应用入口只引入一次编译主题，禁止重复加载预编译 CSS。响应式差异用共享 CSS 变量，组件公共默认值用 [ElConfigProvider](https://element-plus.org/zh-CN/component/config-provider.html)。
- 页面只保留业务布局和必要差异，使用 scoped 或明确命名空间隔离。相同差异通过公开的 class 属性复用。禁止在各页面重复覆盖主题、依赖组件内部 DOM 或用 `!important` 提高优先级。调整公共样式须跨页面、弹层、深浅主题和窄屏复查。
- 颜色、间距、层级和尺寸优先公共 tokens，不能靠持续提高 z-index 修补结构问题。
- v-html/Markdown 必须经过批准的净化流程；不能执行 Wiki、模型或源数据中的脚本/组件代码。
- renderer 仅使用注册的组件与规则，禁止 eval、动态执行用户模板或将配置直接转代码。
- 图表与关系图限制节点/边/深度，明确截断与继续加载，不在浏览器一次渲染全库。
- 表单有可关联标签、键盘操作、焦点回归与加载反馈；可交互图标提供可访问名称。
- 页面卸载释放事件监听、订阅、计时器、观察器和图实例；清除与当前身份绑定的敏感缓存。

[prettier]: https://raw.githubusercontent.com/element-plus/element-plus/dev/.prettierrc
[eslint]: https://raw.githubusercontent.com/element-plus/element-plus/dev/internal/eslint-config/index.js
[button]: https://raw.githubusercontent.com/element-plus/element-plus/dev/packages/components/button/src/button.vue

## 测试目录归属

- 模块自身的组件、函数和状态测试就近放在对应模块的 `test` 目录。
- 应用端到端测试放在 `frontend/apps/<应用名>/e2e`，验证跨模块、前后端及外部身份平台的完整流程；当前登录用例归属 `apps/ontoaxis-web/e2e`。
- 当前 Playwright 配置和执行入口保留在 frontend 根目录，显式指定应用测试目录；测试报告和本地截图沿用被忽略的输出位置。
- 测试源码不从产品入口导入，不进入前端生产包；目录调整同步测试发现配置、相关路径及执行说明。
- 应用与端到端测试分别配置 TypeScript 检查范围；`typecheck` 必须同时执行两者，测试使用 Node 类型，不能通过迁移目录漏掉类型检查。

## 按功能组织目录

- 模块src按功能建目录，如role、menu、login；同一功能的页面、编辑、详情、授权、成员组件与专属API就近维护，避免在src根目录平铺role-editor、sysRole-members等文件。
- 功能列表入口采用index.vue（也可在有独立页面壳时采用list.vue），详情采用view.vue，新增/编辑可共享edit.vue；授权、成员等采用authorization.vue、members.vue。仅创建已实现的能力，不为目录形式新建空页面；相关复杂子组件按职责继续拆分。
- index.vue/edit.vue等短文件名通过defineOptions声明明确的多词组件名，避免调试与缓存时都显示Index或Edit。
- 功能API放对应目录api.ts；会话、当前有效权限等模块基础能力可在自身功能目录或模块src/api维护，由模块公开入口按实际消费导出。请求仍统一经platform，契约仍来自contract。
- 模块src/index.ts保持公开入口；应用只依赖模块公开导出，禁止穿透功能私有路径或跨业务包导入。目录迁移同步所有import、注册、测试和说明，保持已有行为契约。

统一HTTP实现使用platform单例Axios，保留同源Cookie、动态CSRF、401/403及严格JSON契约；超时/取消不重试写入。具体请求边界、公开选项和验证方式见[前端统一HTTP请求](../design/frontend-http.md)。

## 平台基础包命名

前端公共Web能力统一归packages/web（@ontoaxis/web）；基础管理页面归packages/basic（@ontoaxis/basic），应用装配入口为@ontoaxis/app（apps/ontoaxis-web）。前端不复制后端JPA、jOOQ或basic-service实现，业务包互不直接依赖；HTTP路径与页面路由不随包名重命名。

业务JSON响应由platform统一校验code为整型且与成功HTTP状态一致、msg为字符串，并解包data；基础响应返回undefined，分页data含items/total/page/pageSize。业务组件不重复拆响应、不接受裸数据兼容分支；HTTP错误仍由统一客户端按状态处理。见[API统一契约](../design/api-response.md)。

## 页面路由与动态菜单

实际页面只在标准Vue Router中声明path/component；菜单管理填写routePath并保存到system，不维护后端前端页面目录，也不建立第二份page-entries。导航使用服务端过滤后的routePath，并通过Router确认页面存在；未知路由明确提示。菜单访问权限、菜单操作绑定及角色授权由服务端管理。业务按钮用统一canOperate(routePath,operationCode)匹配稳定操作标识、启停及当前有效权限；缺少配置默认不显示。菜单配置不会生成业务按钮或覆盖后端接口的固定权限语义。前端控制用于体验，后端仍以RequiresPermission拦截及数据范围执行保护。

固定系统设置入口独立于动态菜单；只有只读设置壳可声明authenticatedOnly，业务管理页仍必须声明requiredPermissions，且功能权限声明优先。设置卡片按已有能力过滤，不以管理员展示标志或Keycloak管理角色放行。产品品牌显示统一使用OntoAxis，不自动翻译用户昵称或业务配置名称。

全局账号区、首页问候和头像优先展示登录用户名username，不将Keycloak昵称displayName误当产品品牌；身份原始字段不因显示修正而重写。顶栏操作文字通过公共基准token统一字号、字体族和字重，避免原生button默认字体与链接/标签的12px、14px设置混用；组件样式优先自有类和Element Plus公开变量。


## 管理列表页统一展示

- 角色、菜单及后续管理列表使用@ontoaxis/ui导出的OntListPage、OntDataTable、OntRowActions、OntStatusTag；不复制页面标题、描述、工具栏、表格、分页和状态配色到各业务模块。
- 列表页的标题、描述和通用状态通过公共组件契约传入；列表列定义、请求、权限和业务操作仍归业务模块。树表格保留稳定rowKey和真实层级，未分页接口不伪造分页。
- 简单关键字搜索使用统一search事件，避免Enter和原生表单提交重复触发请求。复杂筛选使用filters插槽扩展；编辑/授权弹窗放overlays插槽，不能因列表加载切换被意外销毁。
- 列表布局和行为在 UI 组件内集中维护，Element Plus 通用外观遵循 F-05，业务页面只保留字段专属样式。组件契约与验收见[管理列表页公共组件](../design/list-page-components.md)。

列表复用的基础检查已接入scripts/check-boundaries.py：应用和业务包src中的Vue模板不直接创建ElTable，统一使用OntDataTable；ElTableColumn仍可按业务列组合。该文本检查不替代浏览器行为与视觉复核。


## 管理表单和图标选择

- 管理弹窗使用OntManagementDialog统一标题、说明、间距、滚动内容和footer；输入框及选择器提供清晰placeholder，仍有可关联标签。必填、只读、校验及错误重试不得仅靠提示文字替代。
- 菜单图标使用OntIconPicker弹窗选择，界面图标通过OntIcon渲染；不手写另一套图标选项，不在业务包请求外部图标API或接收任意SVG/URL。图标目录更新同时运行scripts/sync-menu-icons.py及--check，保持后端白名单一致。
- 公共弹窗布局改动须复核编辑、授权、成员及嵌套图标弹窗的桌面/窄屏行为；设计和依赖审查见[管理弹窗与图标选择](../design/management-dialogs.md)。

## 外观主题

- 默认跟随系统，允许用户切换浅色、深色或恢复系统模式；状态由应用层统一管理，不在业务组件中各自读取存储或监听系统主题。
- 按 [Element Plus 暗黑模式](https://element-plus.org/zh-CN/guide/dark-mode) 在根组件统一使用 VueUse [useDark](https://vueuse.org/core/useDark/) 管理 `html.dark`。共享偏好通过 `useStorage` 持久化和同步，避免重复监听系统与存储事件。页面背景、文字、边框及浮层使用语义变量，新增页面须验证两种外观及弹窗、禁用状态的可读性。
- 设备偏好不混入身份、权限或系统配置；实现和验收见[前端外观主题](../design/theme.md)。

## 表单说明与弹窗关闭

- 字段解释复用 `OntFormLabel`，通过 `ElFormItem` 的标签插槽显示字段名及问号提示；保留必填标记和控件可访问名称。鼠标悬停、键盘聚焦均须可读，不为每个页面重复实现说明浮层。
- 输入错误和业务状态直接展示，不能只藏在提示中；字段解释不在标签提示和输入框下重复显示。
- 管理编辑弹窗、嵌套选择弹窗及删除确认禁止点击遮罩自动关闭；使用统一管理弹窗组件，确认框显式设置 `closeOnClickModal=false`。保留明确取消/关闭操作，提交期间不允许关闭。组件契约见[管理弹窗](../design/management-dialogs.md)。

菜单配置恢复是显式且有限的管理例外：系统设置仅向持有菜单read及实际写权限的主体开放恢复模式，分别按真实菜单CRUD编码显示恢复操作，后台权限拦截不变。禁止将该例外变成全局administrator放行或所有页面的缺配置回退。
