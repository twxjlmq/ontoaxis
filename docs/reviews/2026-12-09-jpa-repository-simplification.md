# JPA仓储简化复查

范围：CRUD实体泛型、实体类型推导、原生事件通知合并及系统组件注入。

- 移除CRUD的ID泛型；保留String公开契约与数据库UUID/字符串映射的转换边界。
- 实体类型由Spring ResolvableType解析，构造器不再接收Class。
- 移除AbstractChangeRepository；JPA基类统一注入工厂与发布器，保留原生事务监听和辅助故障隔离。
- Repository按模块扫描；普通业务服务使用@Service及构造器注入。条件初始化、可缺省数据库状态适配和跨模块事实集成配置保留。
- Maven回归测试报告：203项，失败0、错误0、跳过0；包含实际PG18的CRUD、权限、菜单、初始化和审计测试。
- 架构边界脚本通过。此次未修改接口契约和数据库DDL，未执行浏览器视觉测试。

相关设计：[通用仓储](../design/repository-crud.md)。
