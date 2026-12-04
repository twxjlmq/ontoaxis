# 后端命名、Spring 源码风格与实现规范

[规范索引](README.md) · [设计原则](design.md) · [安全与性能](security-performance.md)

Java 格式参考 [Spring Framework 源码规范][spring]，用例、事务、SQL 与协议要求是本项目落地规则。

具体格式由锁定版本的 Spring Java Format 执行，命令与覆盖范围见[自动格式化](formatting.md)；导入排序和语义约束仍按本文审查。

## 文件、排版与成员顺序

- B-01：手写 Java 使用 UTF-8、LF、Tab 缩进，Tab 显示宽度为 4；无尾随空格，文件末尾一个换行。
- 代码优先在约 90 字符处按语义折行，物理行上限 120；Javadoc 尽量约 80。生成物由生成器控制，不手改。
- 非空块左花括号与声明同行；else、catch、finally 在闭括号后另起一行，沿用 Spring 风格。
- 一文件一个顶层类型。排列为版权说明、package、import、类型；第三方来源保留原始许可说明。
- 导入明确列举，禁止通配符；按 java、javax/jakarta、其他、Spring、静态导入分组并排序。
- 生产代码静态导入限于清晰的常量及 jOOQ 等 DSL 工厂，测试断言可用；禁止通配静态导入。
- 成员以静态字段、实例字段、构造器、工厂、公开能力及实现方法为基本顺序，辅助方法邻近调用方。
- 字段、构造器与主要区块留清晰空行；多行方法签名与方法体之间留空行，格式化保持一致。
- 字段引用使用 this，方法调用一般省略 this；生产局部变量使用显式类型，测试可一致使用 var。

## 命名与类型

| 对象 | 规则 | 示例 |
|---|---|---|
| 模块、包 | 保留 ont-*；Java 包全小写，按业务和职责组织 | ont-pipeline、io.ontoaxis.pipeline |
| 类与接口 | UpperCamelCase，表达职责；接口不加 I 前缀 | PipelineService、ActionExecutor |
| 实现 | 用能力或技术差异命名，不机械加 Impl | DefaultPipelineService、JooqPolicyRepository |
| 请求/结果 | 用用途命名，避免含混的万能 DTO/VO | CreateObjectTypeRequest、ActionExecutionResult |
| 方法 | 动词 + 对象，查询/命令含义清楚 | findSnapshot、executeAction、publishWikiEntry |
| 协作者 | 业务对象 + 角色，字段与构造参数同名 | wikiService、actionLogRepository |
| 布尔 | 字段表达状态，方法表达判断 | enabled、isEnabled、hasPermission |
| 常量/枚举 | 常量大写下划线，枚举类型为业务名 | MAX_BATCH_SIZE、ActionStatus |
| 异常/配置 | 职责 + Exception/Properties | ActionConflictException、ProjectionProperties |
| 表/列/索引 | 小写 snake_case，按模块归属设计 | wiki_entry、occurred_at |

- 接口按能力和 Spring 常见角色命名，如 Service、Provider、Resolver、Repository、Converter、Handler；实现对应 DefaultIdentityAdmissionService / IdentityAdmissionService 等清晰关系。
- 不默认以 Port 或 Adapter 等架构角色词替代业务职责；存在明确适配职责时 Adapter 可用，但须说明适配双方。确需 Port 风格的架构例外须说明边界和依据，不能把它当作 Spring 的强制规则。
- B-02：命名必须让读者不跳转实现也能理解用途；方法采用业务动词 + 对象/结果，例如 findUserById、publishDatasetSnapshot，避免无上下文的 handle、process、doWork。
- 自定义类型的协作者成员变量默认使用类型的完整 lowerCamelCase 职责名，构造参数与字段同名，例如 UserRepository → userRepository、IdentityAdmissionService → identityAdmissionService。
  不把 UserRepository 缩写为 store、user 或 repo；同类多个依赖增加明确限定，如 sourceUserRepository、targetUserRepository。
- 领域数据本身按语义命名，如 User user、请求中的 userId；类型职责后缀主要用于服务、仓储、客户端、转换器等协作者，不机械把所有值对象都加长。
- 不使用 data1、manager、service 等无法表达业务角色的依赖名，不用缩写掩盖含义。
- record 字段命名与生成访问器遵循 Java 契约，如 enabled()，不为套 is 前缀制造序列化歧义。
- 基本类型用于必填值；可缺失字段明确缺失与 null 语义，部分更新不能用 null 同时表示不改和清空。
- 业务枚举使用稳定对外编码，不能持久化 ordinal；编码与显示文案分离，未知值显式处理。
- 使用不可变值对象和 record 表达稳定契约；不要让 jOOQ Record、Result 或连接对象成为跨模块返回值。
- 动态本体属性可使用有明确 schema 校验的 JSON/Map；固定接口外层必须有明确契约，避免任意 Map 响应。
- 金额使用 BigDecimal 与币种；整数标识和小数精度的跨端表示在契约中明确，不依赖 JS number 无损表示。
- 时间点默认用 Instant，业务日期用 LocalDate；时区与有效期边界显式，禁止默认服务器时区决定业务含义。

## 依赖、注入与层次

- B-03：必须依赖用构造器注入并设 final；禁止字段注入、静态 ApplicationContext 查 Bean 和跨模块实现引用。
- 单一构造器无需冗余注入注解；第三方构造受限场景可适配，不按框架限制反向污染领域类型。
- 显式声明 `@RestController` 或 `@Controller` 的生产控制器放在所属模块的 `controller` 包，可按能力细分子包；例如 `io.ontoaxis.access.controller.SessionController`。这是本项目包结构约定，Spring 本身不强制包名。
- Controller 由业务拥有模块维护，做绑定、边界验证和结果适配，调用公开 Service；app 汇总 OpenAPI，AIP 仅管自身产品及工具协议。
  不拼 SQL、不写图、不承担业务事务编排。
- Service 保持用例边界；DAO/Repository 管本模块持久化。接口用于公开契约与实际替换边界，不建立空转分层。
- 包可按 api、application、domain、persistence、integration 等实际职责分组，不预建空目录或强制所有模块同深度。
- 同模块非扩展点使用最小可见性；不得为跨模块方便将内部类全部 public。

## Spring、事务与资源

- 生产代码中显式声明 `@Configuration` 的配置类统一放在所属模块的 `config` 包，复杂模块可按能力细分为 `config.security` 等子包；例如 `io.ontoaxis.access.config.AccessConfiguration`。
  配置仍归属原模块，不集中到 app，也不改变模块依赖方向；启动类保留在应用根包，测试内部配置可与测试放在一起。
  配置属性类型按实际配置职责归类；本条不要求仅声明 `@ConfigurationProperties` 的类型统一迁移。

- 配置注册、扫描及装配归属模块的 `@Configuration(proxyBeanMethods = false)` 类，或装配层明确的配置扫描入口。
  `@EnableConfigurationProperties` / `@ConfigurationPropertiesScan`、`@Import`、`@ComponentScan` 和 `@Bean` 不放在业务 Service/Repository/Controller 上。
- 属性类型使用 `@ConfigurationProperties` 描述绑定，业务服务仅构造器注入属性 Bean，不负责注册自己依赖的配置；例如 AccessConfiguration 注册 IdentityAdmissionProperties，DefaultIdentityAdmissionService 只执行准入。
- 单个模块已有配置类时优先归并相关装配，不为每一个属性类建立无必要的配置层；跨模块依赖方向仍须遵守。
- B-04：事务包围最小完整业务用例；明确回滚条件、隔离与锁策略，不以注解存在作为原子性证据。
- 代理型事务注意同类自调用、实例创建和异步线程边界；集成测试验证实际回滚，而非仅检查注解。
- PG 与 Neo4j、HTTP、Keycloak 不共享普通本地事务；先持久化事实，再投递或补偿外部效果。
- 不在长事务中等待模型、人工审批或远程调用；外部结果返回后重新检查对象版本与权限。
- 异步线程携带显式最小身份上下文，不能依赖请求 ThreadLocal 自然传播；退出时释放上下文。
- 管理连接、游标、流及执行器生命周期，使用 try-with-resources 或 Spring 管理关闭；避免手工裸线程。
- 配置优先用有类型的 ConfigurationProperties，并检查范围/单位；不把秘密和业务凭据硬编码进 Bean。
- Security 使用项目锁定版本支持的 lambda DSL，统一接入认证与 access 授权，不另造登录/权限体系。

## SQL、迁移与对象变更

- B-05：业务持久层统一 jOOQ，生成表对象按模块分包；SQL 限 DAO 和受控规则编译器。
- 业务表统一位于 ontoaxis 数据库的 public Schema，使用模块表名前缀（如 access_、system_）区分归属；不为每个模块单独创建 Schema，也不据此引入多租户设计。
- 参数值绑定，动态字段/排序/类型由元数据白名单解析；不得将字符串拼接的用户输入当作标识符执行。
- dataset 协调构建和原子发布，按[数据构建契约](../requirements/data-build.md)提供受限接收端/临时产物句柄；不能暴露半批、跨模块直接写正式表或让前序模块反向引用 dataset。
- 动作按已批准命令侧模型提交变更、事件与成功审计；幂等键、预期版本、约束和锁配合防并发覆盖。
- Neo4j 业务数据仅由投影器维护；MERGE 不能代替事件去重、版本防回退及关系稳定身份。
- 建表脚本必须使用 PostgreSQL COMMENT ON TABLE / COMMENT ON COLUMN 为每张业务表及字段提供中文描述，说明业务含义、稳定编码及必要的空值/时间语义；行内注释不能替代数据库元数据描述。
- 迁移脚本发布后不改写，修复新增迁移；升级验证索引、数据兼容、锁影响与恢复。

纯静态工具采用职责名加 Utils，按 Spring 风格提供私有构造器并以 abstract 阻止实例化；
有状态或需要资源的协作者按实际角色建模，不能把依赖塞进静态工具。工具归属仍服从模块边界。

## API、异常与注释

- B-06：接口沿用项目 GET/POST 约束；GET 不产生业务变更，复杂查询/预检查可用 POST，语义体现在路径与契约中。
- URL 用业务名词与必要动作，单词用短横线；协议字段采用 lowerCamelCase，路径/字段重命名须检查生成客户端。
- 请求与响应明确必填、空值、分页、排序、枚举、错误码、幂等及版本。错误使用正确 HTTP 状态与稳定业务编码。
- Bean Validation 处理输入形状，Service 校验业务不变量；权限与可信状态校验不能仅放 Controller。
- 对外只返回必要字段，不返回堆栈、SQL、凭据或数据库内部异常；统一异常映射，保留 traceId。
- 不吞异常、不返回假成功、不 printStackTrace；边界记录一次结构化错误，业务拒绝不当作系统崩溃。
- B-07：所有手写类、接口、枚举、record 和注解类型的类头必须有中文 Javadoc：首句概要说明职责，作者固定为 `@author 乌草坡`，引入版本使用 `@since`。
- `@since` 写新增该类型时实际开发版本的字面值，来源为 backend/pom.xml 的 revision（当前为 `0.1.0-SNAPSHOT`）；不写 `${revision}` 占位符，不随项目升级批量刷新旧类型的引入版本。
  生成物和第三方源码不手工改作者或伪造来源；新类型必须填写，无法核实的历史版本先查记录，不编造。
- 复杂类在概要后补充分段说明：解决的问题、主要执行步骤、输入/输出、状态/事务边界、并发/幂等、失败与恢复、适用条件及关键限制；按实际复杂度说明，不堆无关模板。
- 多实现接口注明选择条件和差异，使用 `{@link 类型名}`、`@see` 关联已存在的实现；组合实现说明各协作者职责、调用顺序与扩展点，并链接关键类型。
  不使用只有文件路径或易失效行号的代码引用，不引用尚不存在的类；接口与实现的契约不能互相矛盾。
- 方法、构造器及参数提供简洁中文说明，包括非公开方法；Javadoc 用 `@param` 解释参数含义和必要约束，用 `@return` 解释非 void 结果，用 `@throws` 解释需要调用者处理的异常。
  泛型参数、record 组件和可缺失值明确语义；复杂方法另说明算法、分支依据、顺序、资源和副作用，代码中的关键判断注释解释“为什么”。
- 重写/实现方法必须加 Override，已继承的契约无需仅含 inheritDoc 的占位注释；只补充必要的行为差异。
- 类型引入版本与作者按上述要求填写；行为重大变化在相关契约说明版本差异。注释随代码一起维护，不编造时间，不复述每行代码。
- 空值契约须明确；参考 Spring 的 JSpecify 方向，但增加注解/分析器依赖须审查，core 不能因此违规引依赖。
- 本项目不用 Lombok 等工具隐藏核心构造/契约作为默认写法；确有需求按依赖审查采用，不自动增加依赖。

## 日志与可排查性

- B-08：实现代码应记录足够的执行上下文，让维护者能够定位“谁在什么操作的哪个阶段失败、原因是什么、是否可重试”，同时遵守[敏感信息边界](security-performance.md)。
- 通过 SLF4J 使用参数化日志，不使用 System.out、printStackTrace 或字符串拼接；异常在负责处理的边界记录一次完整堆栈，不逐层重复打印后再抛出。
- INFO 记录关键操作受理、完成、状态迁移、发布/切换等业务结果；DEBUG 记录排查所需的步骤、受控参数摘要和分支原因；TRACE 只用于必要且可控的细粒度诊断。
- WARN 记录可恢复异常、重试、降级与需要关注的拒绝；普通业务校验失败不一律告警。ERROR 用于确实未完成的系统操作、不可恢复错误或重试耗尽，并带异常及原因。
- 日志按场景关联 traceId、请求/任务/批次/动作标识、主体引用、资源引用、执行阶段、版本、耗时、结果、错误码与重试次数；这些标识进入日志上下文，不作为无限高基数指标标签。
- 异步任务提交、阶段推进、取消、接管、重试和最终结果可关联；远程调用记录目标服务、耗时和错误分类，不记录认证头、完整 URL 查询串、密码或令牌。
- 默认不输出完整对象、请求/响应体、文件正文、SQL 绑定值、提示词和模型上下文；确需诊断时采用经过批准的脱敏、截断、访问控制与短期日志级别，不因 DEBUG 放开秘密。
- 避免逐行数据、频繁轮询和循环 IO 产生无界日志；批处理记录数量、摘要和有上限的失败样本。昂贵日志参数仅在相应级别开启时计算，日志级别与保留配置外部化。
- 技术日志不能替代安全审计、动作审计及不可变运行事实；日志与审计的具体数据拥有者按运行契约划分。

[spring]: https://raw.githubusercontent.com/spring-projects/spring-framework/main/CONTRIBUTING.md

角色授权统一使用角色、身份角色关联、权限及角色权限关联；内置管理员使用预置角色记录，不为每种角色建立专用授权表或 Repository。功能角色不隐式绕过对象、字段、动作或数据范围校验。
