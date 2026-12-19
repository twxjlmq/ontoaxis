# 增量同步和路径分析复查

- [读取范围与游标](../requirements/data-build.md)与[图查询](../design/object-query-and-graph-projection.md)共享 PG 实例事实。对象和多对多数据集关联可使用整数游标，成功提交后更新进度。重试含上次边界。不能靠增量识别已删除记录，更换端点和迟到的低水位记录需要全量核对。没有批次中途断点。
- 测试在本机 Trino 及隔离的 PostgreSQL、Neo4j 上执行。AccessManagementTest 的 pipelineDatasetLifecycle、linkLifecycle、objectGraphLifecycle 通过。验证跨页读取、重复边界、差异预览、失败回滚、关系投影、PG 回退、路径方向和个人视图权限。未连生产数据源。
- 独立审查发现失效视图无法清理、双条件视图无法恢复、逐条授权查询。已让失效记录只保留清理入口并隐藏查询条件，保存时规范化标识和校验条件，列表在同一快照批量授权。新增权限列入菜单测试。前端 Chrome 模拟接口验证图选择、路径过滤、保存、失效及清理，相关回归共 19 项。
