# 通用选项 VO 与枚举转换复查

- 范围：ValueLabelVO、ValueLabelDescriptionVO、EnumUtils、菜单类型候选接口及生成契约。
- 通过：VO 不限定枚举，可承载字符串、数字等值；Schema、中文类说明、作者和版本完整。转换仅使用 core 展示契约，按声明顺序生成不可修改列表，无反射或 ordinal 映射。
- 通过：EnumUtilsTest 验证两类转换、菜单元数据、数字编码42保留、业务候选直接构造、空类型拒绝及列表不可修改。
- 通过：`mvn -f backend/pom.xml verify`，186项测试，0失败、0错误、0跳过；包含真实菜单入口和 OpenAPI 快照校验。
- 通过：`node frontend/tools/contracts.mjs --update` 从真实接口重新生成 OpenAPI 和 TypeScript；前端候选类型引用同步，`pnpm --dir frontend typecheck` 通过。
- 通过：`python scripts/check-boundaries.py`；变更 Java 文件已执行 Spring Java Format，完整 verify 包含格式校验。
- 边界：枚举需实现 SupportLabelValue 或 SupportLabelValueDescription 契约；不猜测没有展示契约的枚举名称和描述。本次不变更 UI 布局或菜单授权行为，因此未重复执行浏览器视觉测试。

后续命名复查：通用枚举工具统一命名为 EnumUtils，相关调用、测试及设计文档同步；旧名称检索无残留。执行 EnumUtilsTest、AccessManagementTest，共24项测试通过，格式及 git diff --check 通过。
