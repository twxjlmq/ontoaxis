# Vue/HTML标签格式规则复查

日期：2026-12-06

## 变更

根据用户明确要求，根Prettier配置对frontend/**/*.vue及frontend/**/*.html增加bracketSameLine=true、htmlWhitespaceSensitivity=ignore，继续使用前端4空格及singleAttributePerLine。非自闭合开始标签的>跟随最后属性，内容及完整结束标签按结构换行；自闭合标签保持格式器统一处理，不强制/>独占一行。

现有手写Vue/HTML文件已统一格式化，未格式化生成契约、依赖、构建产物、锁文件或本地秘密配置。补充前端规范和格式化专篇；命令行、lint-staged及读取项目配置的IDE保存格式化共享同一规则。

## 验证

- 使用实际account-menu.vue路径解析配置：4空格、bracketSameLine及HTML空白选项正确；用户示例输出与目标一致。
- 示例再次格式化输出完全一致；全量前端Prettier检查通过，Vue/HTML扫描无单独>行。
- 前端类型与生产构建通过，既有主包及延迟图标包体积提示保留。
- 25项浏览器回归通过，覆盖空白变化相关的文本展示、控件对齐、角色/菜单/成员/授权、图标选择及窄屏布局。
- git diff --check通过。未改业务逻辑及后端，未重复后端测试或真实数据库写入。

HTML空白敏感性ignore属于项目展示约定；有语义的行内空格应显式表达，不能依赖源码标签折行，后续仍须按实际页面验证。
