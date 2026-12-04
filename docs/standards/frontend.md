# 前端命名、Element Plus 风格与实现规范

[规范索引](README.md) · [设计原则](design.md) · [安全与性能](security-performance.md)

格式和组件组织参考 [Element Plus Prettier][prettier]、[ESLint][eslint] 与[按钮组件][button]。
以下业务架构、交互和资源要求是本项目规则，不把上游私有工具与全部插件当作应用必选依赖。

Prettier 执行根目录 .prettierrc.json，提交暂存文件自动格式化；命令与排除范围见[自动格式化](formatting.md)。

## 格式与命名

- F-01：UTF-8、LF、4 个空格缩进，无尾随空格；JS/TS 单引号、无分号，尾逗号使用 es5。
- Prettier 目标行宽 80，不能自动折行的内容按语义处理；手写代码行上限 120，生成物不手改。
- SFC 默认 template → script lang="ts" setup → style scoped；模板多属性跨行，每行一个属性。
- 组件名 UpperCamelCase、多词语义，文件/目录 kebab-case；复用组件不使用 El 前缀。
- 公共自有组件使用 Ont 前缀，模板使用对应 kebab-case，如 OntObjectTable / ont-object-table。
- composable 使用 use 前缀，如 useObjectQuery，文件 use-object-query.ts；纯格式化函数不伪装成 use 函数。
- 变量/函数 lowerCamelCase，类型 UpperCamelCase，布尔状态用 is/has/can 或明确的 loading/disabled。
- 事件表达业务结果，如 selection-change、submit；事件处理用 handleSubmit；v-model 遵循 update:modelValue 协议。
- API 语义函数用 fetchObject、executeAction 等用途名；onXxx 用于事件订阅/回调约定，不混作任意函数前缀。
- Vue 模板使用明确闭合、多词组件与稳定 key，禁止索引作为会重排业务数据的身份键。

## TypeScript 与契约

- F-02：启用 strict；跨端请求、响应、枚举编码从 @ontoaxis/contract 生成，不手写同义副本。
- Props、页面状态、模块注册契约和 UI 派生类型可以本地定义；不要将全部前端类型反向塞进后端契约。
- 类型导入使用 import type，运行值与类型分组；禁止未声明依赖、深路径穿透及业务包互相 import。
- 外部未知数据使用 unknown 并在边界校验；避免 any、非空断言和连续类型强转掩盖契约错误。
- 合法 null、缺失与空集合分别处理；不能用 truthy 判断吞掉 0、false 或空字符串的业务含义。
- 金额与大整数依照生成契约处理，日期显示使用明确时区；禁止 Number 转换导致标识或金额失真。
- 条件分支覆盖状态联合的合法值，不支持字段控件/Schema 类型明确拒绝，不能偷偷降级为文本并提交。

## 组件契约与逻辑组合

- F-03：采用 Composition API 与显式 props/emits；props 不直接修改，编辑状态通过受控本地副本或 v-model 传递。
- 页面负责用例编排，业务组件负责明确交互，UI 包仅包含通用展示；renderer 负责配置到界面的渲染契约。
- 使用 slot、composable 和组件组合复用；不复制 Element Plus 源码或引入其 hooks/utils 私有入口。
- 仅使用 Element Plus 正式导出，不能依赖源仓库中的 @element-plus/components 等内部路径。
- defineExpose 仅暴露实际调用需要的能力，父组件不通过 ref 随意操纵子组件内部状态。
- Props/Emits 跨调用方复用时拆到明确的类型文件；仅本组件使用时就近维护，不为目录形式强制拆文件。
- computed 表达派生状态，watch 仅用于必要副作用，不用深度 watch 复制可以计算的数据。
- 共享状态需有拥有者和生命周期；页面临时筛选/弹窗状态不默认放全局 store。
- 文件和方法按完整职责拆分，不设机械行数门槛；状态、请求、表单与展示互相缠绕时必须重构职责边界。

## 请求、交互与表单

- F-04：模块 src/api 封装业务语义，唯一 HTTP 出口为 kernel；不能直接 fetch；浏览器由 kernel 统一处理 Cookie/CSRF 和 401/403，不持有 Keycloak 登录令牌、不自行刷新。
- 请求有加载、空、失败与重试状态；过期查询结果不能覆盖最新筛选，支持取消或请求序号判旧。
- 提交前验证表单，loading 阻止重复交互；后端仍以幂等和版本保证正确，不能只靠按钮禁用。
- 异步进度与取消显示真实状态，取消等待不代表后台或外部副作用已经停止。
- 弹窗使用组件 footer，主要按钮右侧、取消左侧；保留内容间距与错误信息空间。
- 创建/编辑保持必填标记、校验、回填与清理一致，关闭后不能泄漏上次对象或敏感字段。
- 对象引用按类型与实例选择，避免手填内部标识；所有查询选项也受后端授权限制。
- 表单控件和按钮尺寸优先服从全局配置，不逐页强制不同尺寸；图标不替代清晰文案。
- 管理资源展示修改人/修改时间，缺失时回退创建信息；运行历史按执行事实展示，不伪造修改审计。
- 前端只展示后端授权结果，不能复制对象权限/审批规则，也不能因 UI 隐藏就省略后端检查。

## 样式、可访问性与渲染

- F-05：复用 Element Plus 组件与 --el-* tokens；自有样式使用 ont- 业务命名空间与语义化 CSS 变量。
- scoped 或明确命名空间隔离，避免全局覆盖 .el-* 内部类；必要适配限定到组件与公开 class 接口。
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
