# ADR-0021：统一前端技术基础包为platform

- 日期：2026-12-06
- 状态：用户确认。

前端kernel与后端core字面近似但职责不同，容易误认为一一对应。前端该包实际负责HTTP/会话技术接入、数据校验和模块装配契约，更接近后端ont-platform的技术设施定位。

前端packages/kernel更名为packages/platform，包名从@ontoaxis/kernel改为@ontoaxis/platform。源码引用、工作区依赖、公开调用、锁文件及边界检查同步，测试命令改为test:platform；不保留旧包或转发兼容壳。四个基础包继续contract / platform / ui / renderer平铺，不将ui/renderer嵌入platform目录。

后端ont-core仍为JDK领域基元，ont-platform仍为后端技术设施，不改其名称或依赖。前端contract承接各模块公开生成契约，并非后端core的简单镜像。前后端同名表示相近职责，不共享运行时或源码。

Axios实现、RequestOptions、会话事件及业务API保持。锁文件由pnpm生成，不手工改写；运行pnpm install更新工作区链接。历史ADR-0020及复查保留实施时名称，当前路径与约束以本决策、技术选型及前端规范为准。
