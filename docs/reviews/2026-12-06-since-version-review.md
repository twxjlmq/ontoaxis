# 类头引入版本标识复查

- 范围：手写Java源码（含测试与嵌套类型）中105处@since从0.1.0-SNAPSHOT规范为0.1.0；不修改方法逻辑、生成源码或第三方源码。
- 规范：后端规范和开发SOP明确从revision提取实际引入版本号、去除-SNAPSHOT等构建阶段后缀；旧类型不随升级刷新引入版本，构建版本独立管理。
- 防回归：既有check-boundaries.py增加手写Java的@since快照后缀检查。
- 验证：源码扫描105处均为0.1.0；Maven revision仍为0.1.0-SNAPSHOT；Spring Java Format、Maven validate、check-boundaries.py和git diff --check通过。
- 本次仅注释、文档及静态门禁调整，不改变运行行为，不重复执行数据库/浏览器全量测试；未提交代码。
