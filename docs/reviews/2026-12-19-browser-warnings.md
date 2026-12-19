# 浏览器回归警告复查

本次跟进[可读性复查](2026-12-19-readability-follow-up.md)中记录的浏览器问题。核对浏览器控制台、窗口异常、Vite 记录和交互断言，保留原生的异常处理。

| 现象 | 触发条件与处理 |
| --- | --- |
| Vue 找不到 `el-card` | Logic 评估的实验配置使用了卡片但缺少局部导入。补入 `ElCard`，并检查其他 Vue 模板中的 Element Plus 组件引用。 |
| 分页器参数校验失败 | 助手搜索和工作流血缘的四处分页器传入 3。按当前 Element Plus 的校验条件改为最小有效奇数 5，保留每页条数。 |
| 可选路由标识为空 | 新建设计器时显式传 `null` 移除可选路径参数。编辑已有资源仍传原标识。 |
| Pipeline 分隔面板出现循环通知 | 首次读取容器高度后挂载表单，避免在尺寸通知期间创建带观察器的子控件。后续按帧更新，卸载时取消待处理的任务。 |
| 公共搜索栏出现循环通知 | 在窄屏登录日志、角色成员与群组选择中复现。搜索栏调整可见条件时会改变自身高度，将同帧通知合并后重新测量。 |
| Vue Flow 提示隐藏署名 | Pipeline、对象关系图和工作流血缘使用[同一份配置](../../frontend/packages/ui/src/flow-attribution.ts)。开发环境在左下角显示署名，生产构建通过 Vue Flow 的 `proOptions.hideAttribution` 隐藏署名。右下角保留缩放操作。 |
| 暗色主题编译时提示 Sass 弃用 | 当前 Element Plus 2.14.9 使用已弃用的 `color.alpha`。通过[精确版本补丁](../../frontend/patches/element-plus@2.14.9.patch)改用 `color.channel`，不改变组件版本。升级时核对上游实现并移除补丁。Sass 1.109.0 编译前后的 CSS 摘要一致。 |

## 防止复发

[浏览器测试夹具](../../frontend/apps/ontoaxis-web/e2e/fixtures/browser.ts)在同一测试上下文中检查控制台警告及未捕获异常，覆盖新标签页。Chrome 的尺寸循环可能只派发窗口 `error` 事件，测试额外观察该事件，不取消默认行为。使用原搜索栏回调重放窄屏日志测试时，原有交互断言通过，新增检查能准确报告循环通知。生产代码不注入测试监听器。

## 验证结果

- 本地 Vite 和 Chrome 上执行 Playwright 模拟接口回归，388 项全部通过。最终运行日志中未出现 Vue 警告、路由参数警告、未处理错误、ResizeObserver 循环或 Sass 弃用提示。其中 18 个测试文件的 172 项用例直接使用上述夹具。
- 未运行依赖真实 Keycloak、管理环境或授权回调后端的 3 项用例。
- `pnpm --dir frontend typecheck`、`pnpm --dir frontend format:check`、`pnpm --dir frontend --filter @ontoaxis/app build` 和 `git diff --check` 均通过。生产构建仍有大于 500 kB 的分块提示。

## 署名分环境复验

三个画布共用[署名断言](../../frontend/apps/ontoaxis-web/e2e/fixtures/flow-attribution.ts)。在节点可见后，开发环境检查左下角链接，生产构建检查画布中不存在署名元素。使用本地 Vite 开发服务和打包后的预览服务各运行 3 个 Chrome 用例，均通过。用例同时覆盖 Pipeline 预览区拖动和视图切换、工作流窄屏定位、对象关系图拖动与缩放。

应用根据 `import.meta.env.PROD` 自动切换。对生产构建执行 Playwright 回归时，在测试进程中设置 `ONTOAXIS_TEST_PRODUCTION=1`，并通过 `ONTOAXIS_TEST_BASE_URL` 指向预览服务。前者只指定测试预期，不控制页面显示。
