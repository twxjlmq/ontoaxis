# 响应继承结构复查

## 要求与实际实现

按用户确认，四个响应record改为只读普通类：BaseResponse → DataResponse<T> → ListResponse<T>/PageResponse<T>。BaseResponse唯一保存private final code/msg及200/成功默认值；DataResponse唯一定义private final data；列表、分页仅通过List<T>/PageData<T>泛型特化。默认构造经super继承成功状态，不在子类重复常量或字段。保留各类原显式状态构造器和成功工厂调用形状。

public final getter集中提供属性读取，不提供setter或record访问器兼容别名。列表复制为只读快照，PageData继续record；任意T的深度不可变性仍由业务对象保证。没有新增Lombok或JSON多态注解，不改变Controller、HTTP码、公开JSON、前端或OpenAPI。

## 检索与复用

核对四响应类、PageData/PageRequest、全部构造器使用与访问器引用、异常处理测试及现有HTTP响应断言。复用原Controller工厂、BaseResponse成功常量和PageData快照，不新建重复响应层。异常测试中原code()/msg()改为getCode()/getMsg()，BusinessException等领域/异常访问器不改。

## 验证

- 新ResponseHierarchyTest先确认旧record因缺少继承和getter编译失败；实施后4项通过，验证默认与显式状态、父类型赋值、严格基础/对象JSON字段、列表快照、分页泛型及元数据序列化。
- JDK25、指定本地Maven缓存、隔离PG18运行backend clean verify：86项，0失败、0错误、0跳过。原HTTP四响应、分页边界、认证CSRF、并发授权和审计回滚测试继续通过。
- 前端test:platform的7项响应校验/解包及请求测试通过，验证整数code与JSON兼容；本次未改前端，不重复生产构建和真实浏览器回归，不宣称本次重新执行它们。
- Spring Java Format、check-boundaries.py、check-deployment-artifacts.py、git diff --check通过；人工及静态核对无子类重复状态字段、默认值或data字段，无setter，新类作者乌草坡、since0.1.0、参数/返回说明、行宽与组合链接齐全。
- API统一设计、后端规范及ADR-0022同步继承细节，更新文档本地链接通过。外部契约快照保持，无生成代码手改。

此前未提交的API、前端目录、Axios及包更名工作保留；本次未操作原业务数据库、未提交代码。
