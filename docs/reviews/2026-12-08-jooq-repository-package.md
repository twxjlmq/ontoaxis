# jOOQ仓储基础包命名复查

将AbstractJooqRepository从platform.persistence.jooq迁至platform.repository.jooq，生产仓储及测试引用同步更新，删除旧源码和空目录，不保留兼容壳。基类行为未修改，业务仓储仍归各模块repository/repository.impl，数据源与迁移配置不归此基础包。

已同步后端规范、仓储基础设计及相关实现计划。边界脚本增加新路径存在、旧路径不存在检查，源码检索确认无旧包引用；文档相对链接和git diff --check通过。

JDK25执行Maven -pl app -am clean test，指定JooqRepositorySupportTest且允许无指定测试的上游模块：全部后端模块及调用方干净编译、测试编译和Spring Java Format校验通过。仓储基础6项测试，0失败、0错误、0跳过；覆盖上下文、缺省策略和规范UUID等原有行为。

本次仅包名迁移，无SQL、HTTP/OpenAPI、前端或业务行为变化，不重复真实部署及无关前端构建。未修改用户数据库或提交代码。
