# 助手集合、文档检索与自动化复查

## 对照与取舍

- 参考 Palantir [应用状态](https://www.palantir.com/docs/foundry/chatbot-studio/application-state/)、[引用](https://www.palantir.com/docs/foundry/chatbot-studio/citations/)、[检索上下文](https://www.palantir.com/docs/foundry/chatbot-studio/retrieval-context/)及[作为函数发布](https://www.palantir.com/docs/foundry/chatbot-studio/chatbots-as-functions/)。沿用助手配置、会话引用、Workshop 组件和 Automate 效果步骤。使用本地文件、知识版本和授权机制。未连接 Palantir 租户做像素对比。
- [集合状态](../design/chatbot-studio.md#集合更新和来源核对)只传实际获准的成员。独立审查发现空集合及重置事件未传播、函数没有识别助手输出、授权范围与表达式长度缺口。修复后验证自动选择、单击回写、清空、恢复、跨类型及重复目标拒绝。
- [全文检索](../design/wiki.md#全文分块)确认全文后才逐块请求向量，重排在服务端完成。助手按问题作本地片段选择。复核后统一移除外发正文中的原件标记，补齐未建索引时的 PDF 页码及片段末尾。采用 V121，旧知识需要主动重建索引。
- [无人值守调用](../design/automate-extensions.md#调用助手函数)采用 V122。按调用范围绑定可信后台身份，异常退出后自动释放。独立审查后补充外发前的执行人、事件及属性检查和恢复时的依赖核对。注入下游通知失败，再停用、恢复助手函数，确认拒用旧结果且恢复时没有重复执行助手。

## PDF 依赖

文件下载、权限、分页和弹窗沿用项目能力。浏览器内置查看器能打开原件，但无法稳定地提供逐页文本和可控的页码渲染。选用 Mozilla 维护的 [PDF.js](https://github.com/mozilla/pdf.js) 的 [pdfjs-dist](https://www.npmjs.com/package/pdfjs-dist) 6.5.438，Apache-2.0，锁定版本。仅在打开原件时按需加载。项目 Node 24 下构建成功。解析模块约 444 kB，gzip 后约 134 kB，独立 Worker 约 1272 kB，由同源静态服务按 JavaScript 类型返回。

文件服务只初筛头尾和摘要，浏览器解析文本层与画布。保留文件隔离和下载权限，限制页数、大小及渲染像素。复杂字体、超大页面、扫描件或加密文档可能无法读取。未验证所有浏览器及字体。升级时重新验证文本提取、分页和 Worker 加载。依赖不可用时仍可阅读已发布正文。

## 验证记录

- 后端定向回归 214 项通过，含 13 个 AccessManagementTest 场景。隔离 PostgreSQL 执行至 V122，临时卷验证原件，外部模型使用替身。通过打包、项目边界、迁移审计、部署产物及 OpenAPI 契约复现检查。
- 前端类型、生产构建、格式检查及公共测试 9 项通过。Chrome 模拟接口回归 67 项通过，后续变更单独复测。使用两页 PDF 实际解析和绘制，核对第 2 页定位、窄屏缩放布局、关闭重开和文件失效。临时 Nginx 1.31.3 加载生产构建后复测 5 个关键场景通过。未使用部署锁定的 1.30.7 镜像。
- 构建仍有 Sass 弃用和大资源提示。未进行生产环境迁移、付费模型联调、pgvector 扩展或大规模时延验收。部署时根据单次外发成本和代理超时调整全文分块预算。
