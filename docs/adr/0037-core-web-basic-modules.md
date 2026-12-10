# ADR-0037：核心框架、Web与基础业务拆分

状态：采纳。

ont-core从纯Java领域基元调整为后端基础框架，承载中立契约、基础实体、Repository接口、JPA/jOOQ实现基类和Spring事件。允许相关框架依赖，不允许依赖Servlet、Spring MVC、ont-web、app和具体业务模块。本决策替代历史文档中的纯Java core限制。

原ont-platform按职责迁入core与ont-web。ont-web负责通用Controller、统一HTTP响应、异常处理、登录协议、HTTP权限注解扫描。权限目录只接收定义来源，不引用HTTP扫描实现，防止反向依赖。

原ont-system改为ont-basic聚合工程；ont-basic-service包含Model、DTO、Repository、Service、基础业务配置和数据库脚本；ont-basic-web包含Controller、VO。两个子模块共享io.ontoaxis.basic包根，依职责包区分，不建立common堆放区。ont-basic本身不生成运行时jar，也不是业务依赖对象。

依赖：web→core；basic-service→core；basic-web→basic-service、web；app汇总。access通过core中立契约读取基础数据并执行权限控制，不与basic-service形成直接依赖。服务层不接收HTTP请求或VO，不读取登录上下文进行权限判断。

数据库表、Flyway版本、业务权限编码、HTTP路径和初始化配置前缀不随模块更名修改；本次不是数据迁移。实体扫描显式覆盖实际实体包，Hibernate仍只校验，DDL仍由Flyway负责。

复查结论：该拆分适合当前模块化单体。HTTP边界与可复用业务分离，有实际调用边界；未拆微服务，不为其他尚未实现模块预建service/web子模块。代价是core依赖增加，模块扫描、嵌套构建及格式化工具需同步维护；边界检查递归覆盖子模块并禁止core/service反向引用Web设施。
