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

### 方法调用与回调示例

遵循[调用路径与可读性](design.md#调用路径与可读性)。控制器把业务结果转换为响应时，优先让业务调用独占一条语句。以字典创建为例。

```java
DictionaryDTO dictionary = this.dictionaryService.create(command.toDTO(), metadata());
DictionaryVO response = DictionaryVO.fromDTO(dictionary);
return DataResponse.success(response);
```

多步骤 lambda 中的对象创建和执行放在预算范围内，保留返回值。

```java
return executeWithBudget(budget -> {
    LogicProgram program = new LogicProgram(definition, budget);
    return program.evaluate(inputs, debug, budget, actor, this.reader, sets);
});
```

## 命名与类型

| 对象 | 规则 | 示例 |
|---|---|---|
| 模块、包 | 保留 ont-*；Java 包全小写，按业务和职责组织 | ont-pipeline、io.ontoaxis.pipeline |
| 类与接口 | UpperCamelCase，表达职责；接口不加 I 前缀 | PipelineService、ActionExecutor |
| 实现 | 用能力或技术差异命名，不机械加 Impl | DefaultPipelineService、JooqPolicyRepository |
| 服务传输对象 | 用业务用途命名，以 DTO 结尾 | MenuCommandDTO、WriteMetadataDTO |
| 接口请求/展示 | 请求及展示视图以 VO 结尾 | CreateRoleVO、RoleVO |
| 数据库映射对象 | JPA实体归entity包；基础模块采用Sys前缀，不加Model后缀 | SysRole、SysMenu |
| 方法 | 动词 + 对象，查询/命令含义清楚 | findSnapshot、executeAction、publishWikiEntry |
| 协作者 | 业务对象 + 角色，字段与构造参数同名 | wikiService、actionLogRepository |
| 布尔 | 字段表达状态，方法表达判断 | enabled、isEnabled、hasPermission |
| 常量/枚举 | 常量大写下划线，枚举类型为业务名 | MAX_BATCH_SIZE、ActionStatus |
| 异常/配置 | 职责 + Exception/Properties | ActionConflictException、ProjectionProperties |
| 表/列/索引 | 小写 snake_case，按模块归属设计 | wiki_entry、occurred_at |

- 接口按能力和 Spring 常见角色命名，如 Service、Provider、Resolver、Repository、Converter、Handler；实现对应 DefaultIdentityAdmissionService / IdentityAdmissionService 等清晰关系。
- 不默认以 Port 或 Adapter 等架构角色词替代业务职责；存在明确适配职责时 Adapter 可用，但须说明适配双方。确需 Port 风格的架构例外须说明边界和依据，不能把它当作 Spring 的强制规则。
- B-02：命名必须让读者不跳转实现也能理解用途；方法采用业务动词 + 对象/结果，例如 findUserById、publishDatasetDefinition，避免无上下文的 handle、process、doWork。
- 仓储方法按实际持久化语义命名：集合查询使用 findRoles / findRoleMembers，存在性判断使用 existsIdentity，状态判断使用 hasDataSource / isAdministrator；单对象查询须注明不存在时返回空值还是抛错，getRoleByCode 表示必须存在。
- 写入明确区分 insert、update、delete、replace；save 仅用于明确说明新增或更新语义的场景。禁止用 observe、audit、bump、known 等孤立词掩盖具体职责。审计持久化使用 insertChangeLog 等名称，注释须说明记录的是审计事件、包含哪些快照及故障隔离方式，不能只写“保存快照”或将其混同技术日志。
- 上述是本项目参考 Spring 习惯制定的语义规范，不要求 jOOQ 仓储遵循 Spring Data 方法名派生查询机制。实现框架观察回调时可沿用 observe 等既定接口名，持久层调用仍使用明确的业务命名。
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
- 普通Repository、Service优先使用@Repository、@Service及构造器注入，不为每个实现重复定义@Bean工厂。公共JPA基类可通过受保护的@Autowired方法统一注入工厂和事件发布器，避免所有子类重复传递技术依赖；这是B-03构造器规则的局部例外，不使用字段注入或静态容器查找。属性适配、条件装配及外部集成仍由config负责。
- DefaultJpaRepository 直接继承 SimpleJpaRepository。重写只补充 ID 初始化和实体写入事件，普通查询与批量保存继承父类实现。
- 显式声明 `@RestController` 或 `@Controller` 的生产控制器放在所属模块的 `controller` 包，可按能力细分子包；例如 `io.ontoaxis.access.controller.SessionController`。这是本项目包结构约定，Spring 本身不强制包名。
- Controller 由业务拥有模块维护，做绑定、边界验证和结果适配，调用公开 Service；app 汇总 OpenAPI，AIP 仅管自身产品及工具协议。
- Controller同样按资源或内聚用例拆分，不能在Service拆分后继续用ManagementController聚合角色、权限、成员与身份等独立资源。每个控制器只依赖职责所需服务，请求类型归对应资源；不通过换名、门面或公共父类掩盖聚合职责。拆分须验证路由无遗漏/重复，参数绑定、校验、缓存及安全契约保持。
  不拼 SQL、不写图、不承担业务事务编排。
- Service 保持用例边界；DAO/Repository 管本模块持久化。接口用于公开契约与实际替换边界，不建立空转分层。
- 包可按 api、application、domain、persistence、integration 等实际职责分组，不预建空目录或强制所有模块同深度。
- 同模块非扩展点使用最小可见性；不得为跨模块方便将内部类全部 public。

## 服务包与数据对象职责

- Service 包只存业务服务契约、实现和必要的业务协作者；统一由 `service` 放接口，`service.impl` 放实现及内部协作类，不按角色、菜单等功能继续细分子包。不把 DTO、VO、Model、HTTP 请求或跨模块桥接实现混放在服务包根目录。
- 所属模块的 `dto` 包存放对象/服务之间传输的数据，类型以 `DTO` 结尾。写入审计事实使用 `WriteMetadataDTO`，不能作为 HTTP 请求接收；不携带“已经鉴权”等可信状态供客户端指定。
- 所属模块的 `vo` 包存放接口请求及展示对象，类型以 `VO` 结尾。请求从 Controller 绑定，在 VO 上定义形状校验，进入服务前转换为 DTO 或明确业务参数。禁止 Service、Repository 引用 VO；请求不再作为 Controller 内嵌 record 定义。
- JPA数据库映射统一放所属模块的 `entity` 包；基础模块使用SysRole、SysMenu等Sys前缀实体，不保留model/PersistenceModel副本。不可变业务结果、聚合快照归dto包并以DTO结尾，Controller通过VO显式转换，不直接序列化实体。
- 数据对象包在所有后端模块统一采用扁平结构：`io.ontoaxis.<模块>.entity`、`io.ontoaxis.<模块>.dto`、`io.ontoaxis.<模块>.vo`，不再按角色、菜单等业务细分子包；用 `SysRole`、`SysOperationType`、`RoleDTO`、`SaveMenuVO` 等类型名区分用途。同包出现重名时完善业务前缀，不为规避重名增加分类层级。当前没有数据对象的模块无需预建空包。Service 的业务分包与此规则独立。
- DTO、VO、实体不建立相互继承关系；只在真实边界转换，不为每一步复制一个完全相同的对象。简单转换可用具名工厂或 `toDTO()`；复杂或多处复用的转换归专门 Converter。
- `integration.authorization` 放 system 对 platform 中立授权契约的事实提供实现；不借分包把授权判断重新混入业务。数据库实现统一在 `repository.impl`。
- 枚举、异常、配置、规则与框架生成类型继续按职责命名，不机械加 DTO/VO/Model；jOOQ 生成的 Record/Table 不手改后缀。数据对象包的扁平结构适用于全部后端模块；已有类型已按当前源码全量检查，不为这次包结构调整更名无关框架契约。

## 平台授权契约的分包

- `platform.security.authorization` 只放授权服务与数据读取契约；不定义角色新增、授权、撤权等业务操作枚举或附加访问策略 SPI。
- `security.context` 放授权执行上下文的初始化与可信结果访问接口。`security.policy` 当前仅保留有限的数据范围模式 DataScopeMode，不以该包枚举系统功能。
- 有效授权、可信入口结果、单条资源事实、导航及数据范围传输对象直接放在扁平的 `platform.dto` 包，使用 DTO 后缀。PermissionResourceDTO 只承载可信事实，不是客户端请求。
- PermissionResourceDataProvider 是资源拥有模块的只读数据获取接口，方法仅按 ID 返回资源事实。注解明确指定 Bean 名称，统一拦截器通过公共接口使用，兼容 JDK 与类代理；它不注册操作策略、不判定权限、不暴露仓储锁或事务控制。
- 配置事实 platform.dto.RoleDataScopeDTO 与系统管理聚合 system.dto.RoleDataScopeDetailsDTO 区分；已解析 MenuOperationBindingDTO 与系统输入 MenuOperationDTO 区分。
- InternalRoutePathUtils 归 platform.web，仅校验站内路径形状。

## Spring、事务与资源

- 生产代码中显式声明 `@Configuration` 的配置类统一放在所属模块的 `config` 包，复杂模块可按能力细分为 `config.security` 等子包；例如 `io.ontoaxis.access.config.AccessConfiguration`。
  配置仍归属原模块，不集中到 app，也不改变模块依赖方向；启动类保留在应用根包，测试内部配置可与测试放在一起。
  配置属性类型按实际配置职责归类；本条不要求仅声明 `@ConfigurationProperties` 的类型统一迁移。

- 优先使用 Spring Boot 组件扫描和构造器注入，普通 Service、Repository、数据适配器及监听器通过 stereotype 自动注册；不为每项业务单独创建配置类。配置类仅承担实体/属性扫描、条件开关、框架定制和启动生命周期等确有必要的装配。基础模块以 BasicConfiguration 统一装配，首次初始化开关仅控制对应的 Bean。
- 配置注册、扫描及装配归属模块的 `@Configuration(proxyBeanMethods = false)` 类，或装配层明确的配置扫描入口。
  `@EnableConfigurationProperties` / `@ConfigurationPropertiesScan`、`@Import`、`@ComponentScan` 和 `@Bean` 不放在业务 Service/Repository/Controller 上。
- 属性类型使用 `@ConfigurationProperties` 描述绑定，业务服务仅构造器注入属性 Bean，不负责注册自己依赖的配置；例如 IdentityPlatformConfiguration 注册 IdentityAdmissionProperties，DefaultIdentityAdmissionService 只执行准入。
- 单个模块已有配置类时优先归并相关装配，不为每一个属性类建立无必要的配置层；跨模块依赖方向仍须遵守。新增配置类前必须说明现有扫描或配置不能承担的具体装配职责；已经扫描注册的普通组件不再用 @Bean 重复注册。
- B-04：事务包围最小完整业务用例；明确回滚条件、隔离与锁策略，不以注解存在作为原子性证据。
- 代理型事务注意同类自调用、实例创建和异步线程边界；集成测试验证实际回滚，而非仅检查注解。
- PG 与 Neo4j、HTTP、Keycloak 不共享普通本地事务；先持久化事实，再投递或补偿外部效果。
- 不在长事务中等待模型、人工审批或远程调用；外部结果返回后重新检查对象版本与权限。
- 异步线程携带显式最小身份上下文，不能依赖请求 ThreadLocal 自然传播；退出时释放上下文。
- 管理连接、游标、流及执行器生命周期，使用 try-with-resources 或 Spring 管理关闭；避免手工裸线程。
- 配置优先用有类型的 ConfigurationProperties，并检查范围/单位；不把秘密和业务凭据硬编码进 Bean。
- 应用默认配置集中在 `application.yaml`。本机覆盖项统一在 `config/application.properties` 中按功能分段，新增业务配置复用该入口或环境变量，避免逐模块追加外部文件导入。
- Security 使用项目锁定版本支持的 lambda DSL，沿用原生会话 CSRF 仓库和安全上下文清理。显式配置应用准入、资源授权、可信重定向或协议扩展。
- 框架已提供的错误分发、HTTP 状态和响应头直接复用；只补充业务错误映射与公开响应体。MVC、Security、JPA 和 HTTP 客户端的自定义扩展须说明补充的业务行为或差异。

## SQL、迁移与对象变更

- B-05：固定系统管理数据采用JPA，动态查询/数据加工等SQL密集场景采用jOOQ；Flyway统一DDL，PG统一事务，SQL限仓储和受控规则编译器。详见[JPA与jOOQ协作](../design/jpa-jooq-persistence.md)。
- 业务表统一位于 ontoaxis 数据库的 public Schema，统一使用系统前缀 ont_ 加完整业务名称（如 sys_role、sys_permission、sys_menu），不将代码模块名作为表名前缀；模块归属由代码包、仓储和公开服务边界约束；不为每个模块单独创建 Schema，也不据此引入多租户设计。
- 参数值绑定，动态字段/排序/类型由元数据白名单解析；不得将字符串拼接的用户输入当作标识符执行。
- dataset 校验并原子发布输出结构和参数化 SQL，按[执行契约](../requirements/data-build.md)分批提供结果。实际数据由 object 校验并提交，禁止跨模块写表、暴露半批实例或让前序模块反向依赖 dataset。
- 动作按已批准命令侧模型提交变更、事件与成功审计；幂等键、预期版本、约束和锁配合防并发覆盖。
- 对象查询优先使用 PG。启用 Neo4j 时，图中仅由投影器维护实例标识、版本、必要属性与关联边。MERGE 不能代替事件去重、版本防回退及关系稳定身份。详见 [ADR-0042](../adr/0042-lightweight-graph-projection.md)。
- 建表脚本必须使用 PostgreSQL COMMENT ON TABLE / COMMENT ON COLUMN 为每张业务表及字段提供中文描述，说明业务含义、稳定编码及必要的空值/时间语义；行内注释不能替代数据库元数据描述。
- 从开发阶段开始，已执行的 Flyway 版本化迁移保持不变，不修改内容、改名、删除或复用版本号。新表的初始定义按表组织，已有结构、索引、约束、注释和存量数据的调整使用全局递增的新版本。详见[数据库脚本组织](../design/database-scripts.md)。
- 在隔离数据库验证空库初始化及带数据的旧库升级，核对数据保留、锁影响、失败回滚与重试。禁止自动清空使用者数据库或用 repair 掩盖结构差异。

纯静态工具采用职责名加 Utils，按 Spring 风格提供私有构造器并以 abstract 阻止实例化；
有状态或需要资源的协作者按实际角色建模，不能把依赖塞进静态工具。工具归属仍服从模块边界。

## API、异常与注释

- B-06：接口沿用项目 GET/POST 约束；GET 不产生业务变更，复杂查询/预检查可用 POST，语义体现在路径与契约中。
- URL 用业务名词与必要动作，单词用短横线；协议字段采用 lowerCamelCase，路径/字段重命名须检查生成客户端。
- 请求与响应明确必填、空值、分页、排序、枚举、错误码、幂等及版本。错误使用正确 HTTP 状态与稳定业务编码。
- Bean Validation 处理输入形状，Service 校验业务不变量；调用者访问策略由access在入口执行；业务数据的可信状态/版本与引用校验仍由Service负责。
- 对外只返回必要字段，不返回堆栈、SQL、凭据或数据库内部异常；统一异常映射，保留 traceId。
- 不吞异常、不返回假成功、不 printStackTrace；边界记录一次结构化错误，业务拒绝不当作系统崩溃。
- B-07：所有手写类、接口、枚举、record 和注解类型的类头必须有中文 Javadoc：首句概要说明职责，作者固定为 `@author 乌草坡`，引入版本使用 `@since`。
- `@since` 写新增该类型时实际引入版本的具体字面值，只保留版本号，例如 `@since 0.1.0`。版本来源为 backend/pom.xml 的 revision，但类头注释须去掉 `-SNAPSHOT` 等构建阶段后缀；例如构建版本 `0.1.0-SNAPSHOT` 对应 `@since 0.1.0`。不写 `${revision}` 占位符，不随项目升级批量刷新旧类型的引入版本。Maven 的 revision 及依赖、发布配置仍按实际构建版本管理，不因注释规则而修改。
  生成物和第三方源码不手工改作者或伪造来源；新类型必须填写，无法核实的历史版本先查记录，不编造。
- 复杂类在概要后补充分段说明：解决的问题、主要执行步骤、输入/输出、状态/事务边界、并发/幂等、失败与恢复、适用条件及关键限制；按实际复杂度说明，不堆无关模板。
- 多实现接口注明选择条件和差异，使用 `{@link 类型名}`、`@see` 关联已存在的实现；组合实现说明各协作者职责、调用顺序与扩展点，并链接关键类型。
  不使用只有文件路径或易失效行号的代码引用，不引用尚不存在的类；接口与实现的契约不能互相矛盾。
- 方法、构造器及参数提供简洁中文说明，包括非公开方法；Javadoc 用 `@param` 解释参数含义和必要约束，用 `@return` 解释非 void 结果，用 `@throws` 解释需要调用者处理的异常。
  泛型参数、record 组件和可缺失值明确语义；复杂方法另说明算法、分支依据、顺序、资源和副作用，代码中的关键判断注释解释“为什么”。
- 方法和构造器的 Javadoc 使用多行形式，说明、各个 `@param`、`@return`、`@throws` 分别独立成行；不把整段方法文档压成 `/** ... */` 单行，也不把多个标签挤在同一行。自动格式化不会补齐这些契约，编写与复查时必须核对。
- 重写/实现方法必须加 Override，已继承的契约无需仅含 inheritDoc 的占位注释；只补充必要的行为差异。
- 类型引入版本与作者按上述要求填写；行为重大变化在相关契约说明版本差异。注释随代码一起维护，不编造时间，不复述每行代码。
- 空值契约须明确；参考 Spring 的 JSpecify 方向，但增加注解/分析器依赖须审查，core 不能因此违规引依赖。
- 本项目不用 Lombok 等工具隐藏核心构造/契约作为默认写法；确有需求按依赖审查采用，不自动增加依赖。

## 日志与可排查性

**B-08** 新增或修改后端行为时，沿入口、策略判定、外部依赖、写入提交、补偿清理逐段检查成功与失败分支。对会阻断业务且需要排查的失败，维护者应能在部署默认的 INFO 级别下回答是哪次操作、停在哪一步、为什么、是否需要重试或人工处理。普通输入校验按下表控制噪声。

| 级别 | 使用场景 | 最少提供的信息 |
| --- | --- | --- |
| ERROR | 系统操作失败、关键依赖不可用、数据完整性受损、重试耗尽 | 失败阶段、影响对象、错误码、受控根因、最终处置或恢复线索 |
| WARN | 需要关注的策略拒绝、限流、降级、可恢复故障、补偿或清理未完成 | 命中的规则或具体原因、相关阈值、重试或待核对对象 |
| INFO | 关键操作受理、完成、发布、切换、状态变更 | 操作和结果、对象标识、版本或数量、耗时。只有事务提交后才能报告已提交 |
| DEBUG | 按需排查分支选择、步骤起止、参数摘要、普通输入校验 | 受控选项、计数、状态、步骤耗时，避免高频读请求逐条输出 INFO |
| TRACE | 临时定位协议交互、解析、分页或重试细节 | 有上限的序号、大小、计时等元数据，禁止输出载荷 |

- **在原因仍可区分时记录。** 多个分支映射到同一个对外提示或业务错误码时，在合并前保留稳定的内部原因分类。覆盖提前返回、抛出业务异常、异常转换、降级和清理失败。不能只依赖统一异常处理器的状态码或 DEBUG 日志。日志级别按影响选择，避免仅按 HTTP 状态定级。
- **一次故障由一个边界负责。** 在掌握原因且负责处理的边界记录一次，逐层透传时不重复打印。独立的补偿失败另记，不能遮蔽原始故障。捕获并转换异常时保留原始原因，在记录故障的边界将异常交给统一日志入口，保留阶段、受控分类、抛出位置与原因链。禁止空捕获、只记录异常类名、手工打印堆栈或直接记录外部异常消息与未经确认的远端错误码。
- **操作能串联。** 复用已有 traceId 或服务端生成的请求、任务、批次、动作、资源标识。按场景补充主体引用、操作、目标服务、阶段、版本、耗时及单位、结果、错误码和重试次数。异步提交、接管、取消、重试及最终结果要能关联。标识不能作为无限高基数指标标签。
- **所有级别遵守[敏感信息边界](security-performance.md)。** 只取必要字段，不输出完整对象、请求响应体、凭据、密钥、认证头、完整 URL、连接串、SQL 绑定值、文档正文、提示词或模型上下文。外部字符串应优先映射到已知分类，必要时校验、限制长度并消除换行和控制字符，防止伪造日志。排查日志不得扩大对外错误详情。
- **控制成本。** 使用固定模板和稳定的字段名。昂贵计算仅在相应级别开启时执行。循环、轮询和批量处理以汇总为主，限制失败样本和频率。级别与保留配置外部化。部署环境仅对必要包临时开启详细日志，排查后恢复。
- 技术日志不能替代安全审计、动作审计及不可变运行事实。日志与审计的具体数据拥有者按运行契约划分。交付时按[测试范围](verification.md#测试范围)验证诊断信息和脱敏。

[本机开发](../../README.md#开发日志)将 `io.ontoaxis` 设为 TRACE，根级别保持 INFO。部署默认使用 INFO。控制台和文件均显示完整类名，ANSI 高亮仅用于控制台。

### 统一日志入口

所有手写后端生产代码使用 [SafeLogger](../../backend/ont-core/src/main/java/io/ontoaxis/core/util/SafeLogger.java)。由它统一调用 SLF4J，保留所属类的日志类别与外部级别配置。业务代码不得直接创建底层记录器、使用日志注解、控制台输出或自行编写脱敏正则。

```java
private static final SafeLogger logger = SafeLogger.getLogger(ExampleService.class);

logger.info("处理完成 resourceId={} count={} elapsedMs={}", resourceId, count, elapsedMs);
logger.warn("操作被拒绝 stage={} code={} reason={}", stage, businessCode, reason);
logger.error("外部请求失败 stage={} cause={}", stage, exception);
logger.warn("目标校验失败 stage={} reason={}", stage, reason, exception);
```

- 模板使用固定文字，动态参数使用 `字段名={}`，字段以空格或逗号分隔。禁止把外部文本当模板、拼接变量或先格式化。模板最长 1024 字符，参数最多 32 个。模板中不使用反斜杠、英文冒号、控制字符或换行。
- 普通字段直接记录，无需登记。启用脱敏时，五个级别在创建 SLF4J 事件前统一应用敏感字段黑名单，命中的值替换成 `[REDACTED]`。固定标签和占位参数均适用。内置规则覆盖密码、令牌、认证头、会话标识、密钥及常见个人信息，也识别 `dbPassword`、`access_token` 等常见复合字段。
- 保留安全边界。未命名参数、复杂对象、容器及含连接串、认证头特征、换行或超长的文本不直接输出。异常用 `cause={}` 等命名参数传入，也可放在最后一个占位参数之后。正文显示类型，首个未隐藏的异常由 `SafeLogger` 生成独立副本交给日志后端，保留堆栈、原因链和资源关闭等附加异常，最多 16 个异常、每个 128 帧。只保留 `BusinessException` 可公开的业务提示，驱动、协议及其他异常不复制原始消息。`code` 和 `businessCode` 专用于稳定的业务错误码。协议特有的错误分类仍由所属模块负责。
- 黑名单不能识别任意业务别名下的敏感值。开发时只选择必要信息，禁止主动传入凭据或把敏感原文改名后提交。新增业务敏感字段时按下面方式追加规则，并验证同名脱敏、普通字段保留和内置规则不受影响。

#### 字段脱敏开关与自定义敏感字段

`ontoaxis.logging.masking-enabled` 默认是 `true`，可通过 `ONTOAXIS_LOGGING_MASKING_ENABLED` 配置。本机开发模板设为 `false`，关闭内置和自定义字段黑名单。日志级别与脱敏开关相互独立，切换后重启生效。开关不影响模板校验、换行防护、长度限制、复杂对象和异常链控制。无论开关状态，业务层都不得主动记录密码、令牌或完整连接串。

对多步连接操作，调试日志应能关联用户输入、实际解析或选用的目标及失败阶段。拒绝时记录导致失败的判定依据、稳定原因码和可操作的中文排查提示。地址、账号和参数等敏感上下文由统一工具处理。

在部署配置中设置 `ontoaxis.logging.sensitive-fields`，也可设置环境变量 `ONTOAXIS_LOGGING_SENSITIVE_FIELDS=customerPhone,employeeNo,合同编号`。修改后重启后端。配置在业务 Bean 初始化前加载，作用于当前应用进程中的所有 `SafeLogger`，启用脱敏时，空配置保留内置规则。

```yaml
ontoaxis:
  logging:
    sensitive-fields:
      - customerPhone
      - employeeNo
      - 合同编号
```

字段名允许 1 至 128 个字母、数字、下划线、连字符或点号，至少含一个字母或数字。自定义项忽略大小写和上述分隔符后按完整名称匹配，不支持通配符和正则。配置 `employeeNo` 会隐藏 `employee_no`、`Employee-No` 和 `employee.no`，保留 `employeeNoCount`。非法字段名会导致启动失败，避免错误规则静默失效。

- `python scripts/check-boundaries.py` 检查生产代码的日志入口和固定模板。第三方组件、驱动及容器自身输出由相应配置控制，不能依赖应用工具代为过滤。

[spring]: https://raw.githubusercontent.com/spring-projects/spring-framework/main/CONTRIBUTING.md

角色授权统一使用角色、身份角色关联、权限及角色权限关联；内置管理员使用预置角色记录，不为每种角色建立专用授权表或 Repository。功能角色不隐式绕过对象、字段、动作或数据范围校验。

## 系统资源标识与提交并发

- 角色、权限等独立管理资源使用UUID主键id，code为具有唯一约束的稳定业务编码；关联表使用外键ID及联合唯一/主键，不要求为纯关联记录额外建立无用途ID。
- 管理接口按资源ID定位，不能把用户可读业务编码混作内部关联主键。权限声明和代码鉴权继续使用稳定permission code，不将数据库UUID硬编码进注解或业务逻辑。
- 普通管理删除仅接收ID；在短事务内重新检查权限、引用、内置资源保护和必要状态，不要求客户端提交版本。修改及完整替换权限集合采用expected version，防旧页面覆盖新状态；读取页面不持有数据库锁。
- 区分整批替换与增量授权：整批保存含新增、保留和取消，需要版本冲突检查；单个成员新增/撤销以唯一约束和短事务保证幂等及并发安全，不要求角色版本，也不推进角色编辑/权限集合版本。最后管理员保护、审计及撤权锁不能省略。

## 仓储职责与ID边界

- 仓储围绕明确持久化职责设计，禁止将角色、权限、身份映射、审计和事务设施集中于万能ManagementRepository；已有角色仓储优先整理复用，避免新增第二套同职责SQL。具体拆分见[访问管理持久化](../design/access-persistence.md)。
- 手写公开接口与DTO的资源ID统一String；数据库原生UUID只在jOOQ实现边界转换和校验。String是接口约定，不代表数据库改为varchar，也不代表省略非法ID校验。
- 权限增量新增/撤销与完整替换用明确不同方法及路径。增量幂等操作不要求客户端版本；权限真实变化仍推进服务器权限集合版本，使显式replace的旧快照失效。成员变更不推进权限集合版本。

## 业务表记录字段与操作人

新建表或修改写入路径时，先在 [迁移检查](../../scripts/check-migrations.py) 声明记录类型，按下表选择字段和持久化方式。全库分类和存量处理见[业务表审计](../design/operation-audit.md#业务表审计)。

| 记录类型 | 字段与实现 | 写入要求 |
|---|---|---|
| 独立维护的资源 | `creator_id`、`creator`、`create_time`、`updater_id`、`updater`、`update_time`。普通 JPA 实体继承 `AbstractRecordEntity` | 新增记录创建事实。修改、切换版本、软删除时只更新最近修改信息，禁止重写创建字段 |
| 不可变版本、授权、运行记录 | 创建三字段。单主键 JPA 实体继承 `AbstractRecordCreatorEntity` | 版本保留发布人，运行保留实际发起人及开始、结束等业务时间。后台推进、重试不改原始发起人 |
| 复合键、子项、系统设施 | 保留实际主键，按所属资源、运行或专用时间字段追溯 | 明确父记录或原始事实的关联键，禁止为复用继承另造主键。新增例外须写明可追溯路径 |

- 操作者由业务入口从可信身份传入，使用操作当时的名称及稳定标识。负责人、被授权人和修改人各有语义。禁止从请求体读取审计字段，禁止用负责人推断操作者或用于替代认证。无可核实身份时留空，标识超过列容量不得截断冒充其他人。
- JPA 通过 `RecordAuditUtils` 填写人员，时间沿用记录基类。jOOQ 保持原持久层，在同一条写语句绑定人员及时间，使用 `AbstractJooqRepository` 的记录投影。不为同一张表另建第二套写入实体。原生 SQL、JPQL 批量更新、冲突更新与定时任务均需逐条核对。
- 操作字段和业务写入同事务。新增、更新、删除等需追踪的人工操作由仓储发布受控变更事实，提交后进入统一日志。失败、冲突、无变化不得误报成功。定时或系统操作单独保留执行事实。日志不复制业务行、SQL、连接参数、节点内容或凭据。
- 列表、详情、版本、执行记录按权限返回 `RecordAuditDTO`。数据库时间映射到带明确时区语义的接口时间。旧记录只回填可验证的事实，未知时间和人员保持空。字段变更追加 Flyway 版本，同步生成契约并验证空库与带数据升级。

## 普通管理操作审计复用

- 角色、菜单、字典、系统参数及业务资源管理操作统一使用 basic 的 sys_change_audit_log，不按业务表逐一建立审计表。专业业务执行事实保持所属模块职责。
- core 定义公共 ChangeAuditLogService 契约，业务模块显式筛选快照，basic 负责通用仓储与 SQL。业务适配服务不得跨模块直接访问审计表，也不能把审计塞回角色或菜单仓储。
- 普通管理审计为辅助能力，业务正确性与可用性优先。审计消费失败记录运行日志，不得导致业务失败或回滚。业务发布变更事实，各消费者独立决定记录到运行日志、数据库或其他位置；成功变更在业务提交成功后交付，不强制与审计强一致，不默认建设可靠消息或补偿机制。快照不含秘密，限制容量，消费失败不反向影响业务。
- 稳定操作者来自可信认证上下文或初始化流程，禁止采用HTTP请求自报身份。详细字段与未实现范围见[统一管理操作审计](../design/operation-audit.md)。

## 初始脚本和管理服务职责

- 初始建表一表一文件，采用V版本__create_完整表名.sql；字段、约束、索引及中文COMMENT归入同一文件，内置数据独立initialize脚本。模块汇总后的Flyway版本全局唯一，按外键和种子依赖安排执行顺序。首次发布后的变更脚本按完整变更组织，不强制一变更只改一表。
- 角色定义、角色权限、角色成员、身份目录、实时鉴权和启动同步按变化原因拆分；Controller直接调用对应Service，不以Facade名称容纳无关业务规则，也不为保留旧类名增加纯转发包装。服务内部复用仓储、业务规则和审计；委派范围等调用者访问策略归access，不复制SQL。
- 拆分服务必须同步核对Spring代理事务、写锁顺序、执行时鉴权、CAS、幂等、最后管理员及审计消费者故障隔离；HTTP等入口须验证授权，直接业务Service调用验证业务规则及事务，不再把它当作权限入口。
- 脚本规则与服务契约见[数据库脚本组织](../design/database-scripts.md)、[访问管理服务职责](../design/access-services.md)。

## jOOQ仓储基础能力复用

- jOOQ仓储统一复用platform的AbstractJooqRepository，使用requireDslContext、hasDslContext及适用的parseUuid；不在子类重复保存相同上下文或复制相同获取/校验逻辑。
- 父类保持单层技术职责，不持有业务表、不做通用CRUD、不创建或关闭连接、不开启事务。业务SQL、记录映射、约束与锁仍由所属模块维护；实际数据库资源由Spring管理。
- 缺少数据库的异常策略由具体模块显式声明。保留准入查询的空结果、管理操作失败关闭及各模块错误码；可用性检查只表示是否装配上下文，不能作为连接健康检查或授权通过的依据。
- 提取父类后必须复验构造注入、严格ID、无数据库分支、事务绑定及审计故障不影响业务。细节见[jOOQ仓储公共基础能力](../design/jooq-repository.md)。

## 统一资源路由、分页与响应

- Controller类使用@RequestMapping声明相同的资源前缀；接口采用资源单数及明确动作，例如/api/system/sysRole/list，方法名list或getList；子资源权限、成员仍各自成类。GET/POST语义保持，功能门禁声明在Controller入口。
- 分页接口使用公共PageRequest VO及@Valid @ModelAttribute，默认值、页码/条数边界由公共类型维护，禁止各Controller重复写page/pageSize的@RequestParam默认值。资源筛选条件独立，不将无关字段集中进公共分页VO。
- JSON业务响应显式选择BaseResponse、DataResponse、ListResponse或PageResponse；基础仅code/msg，数据包装增加data，分页data包含items/total/page/pageSize。删除等无数据操作只返回基础响应。
- code只能是整型状态码，成功通常200，错误与真实HTTP状态一致；msg为字符串。禁止code="OK"、外部字符串业务码或用HTTP200掩盖失败。内部业务错误码保留在异常和日志；正常200接口直接返回统一响应对象；仅动态HTTP状态、下载、重定向或特殊响应头场景使用ResponseEntity。
- 认证、准入、异常处理和生成契约一起遵循包装，前端platform统一校验解包。OIDC重定向、退出表单、静态资源不套JSON包装。细节及例子见[API统一契约](../design/api-response.md)。

统一响应类使用稳定继承契约：BaseResponse唯一维护code/msg及默认成功值，DataResponse<T>唯一定义data，ListResponse<T>/PageResponse<T>分别特化列表/分页；不得在各子类重定义这些字段或默认值。响应类采用private final字段和只读getter，不使用无法继承自定义父类的record；PageData等独立值对象仍可用record。继承调整须验证实际JSON没有重复字段、额外包装或类型变化。

## 接口与实现包归属

- 通用jOOQ仓储基类统一放在platform.repository.jooq，业务仓储接口及实现仍归所属模块repository/repository.impl；数据源、Flyway等配置设施不混入仓储基础包。
- 仓储契约放所属模块repository包，Jpa/Jooq等具体实现放repository.impl；服务契约放service包，Default等接口实现放service.impl，保留已有清晰类名，不统一改成含混Impl后缀。
- 只有装配层和必要的实现级测试直接使用impl类型；Controller、跨模块调用和业务协作优先依赖公开接口。包迁移不能通过旧路径转发壳保留重复定义。
- 没有接口的内部协作类放service.impl，不再创建service.support等单类子包，也不为分包添加空接口。请求/结果契约不归impl，不与具体技术实现绑定。
- ont-access当前已按以上规则整理；IdentityDirectoryService定义目录查询及身份观察契约，由service.impl.DefaultIdentityDirectoryService实现。装配仍放config，框架回调与事务注解保留在实际实现方法，需复验Bean识别和代理。
- 各模块service均遵循以上两层结构；该约定不改变模块依赖与数据拥有者。

## 应用安全装配归属

- 最终SecurityFilterChain、全局URL访问规则、链顺序与应用登录/退出策略放app.config；当前由LoginSecurityConfiguration装配。platform提供通用OIDC服务、过滤器、属性契约及认证扩展，不硬编码access/system等业务路径白名单，不引用app类型。
- access保有准入与权限业务实现，app按公开契约装配；不能把业务授权规则搬入安全配置。模块自身的数据库、仓储、服务和属性配置仍在各自config，不将全部@Configuration集中到app。
- 安全装配移动须同步Bean注册、测试包、Javadoc与文档，并复验默认拒绝、外部凭据隔离、Cookie/CSRF、OIDC和前端重定向，防止旧链残留或重复注册。

## 入口授权与业务服务边界

- HTTP Controller 公开入口声明 RequiresPermission，由 access 统一检查功能权限和可选单条数据权限；业务 Service、Repository 不声明权限注解，不读取调用者安全上下文。Controller 适配请求、可信入口结果和业务参数，不主动 check/authorize。
- 功能权限依据注解 value、当前用户的有效角色、sys_role_permission、权限启用状态及当前代码能力声明判定。实际被调用方法已由拦截器取得；权限编码不是接口路由，也不用于反查、执行任意方法。
- 不再维护 EntryPolicy、ROLE_GRANT 等全局操作枚举，也不注册逐操作解析器、执行器或分发策略。新增操作声明权限编码；需要单条数据范围时明确目标参数和只读数据来源。
- system 及其他资源拥有模块只提供数据库真实归属、关联权限和版本；access 执行检查。中立契约在 platform，access 与 system 不互相依赖。不能从权限编码猜测表名或通过任意 SQL 查询资源。
- 业务 Service 不依赖 AuthorizationService、PermissionEvaluator、CurrentIdentityProvider、AuthorizationMetadataContext 或 SecurityContext/Session 判断调用者权限。内置资源不可修改、最后管理员保护、状态/版本/引用、审计与完整业务事务继续由业务用例负责。
- 授权结果每次在 finally 清理或恢复，客户端不能提交审计身份、管理员状态或“已经授权”标志。审计 actor 由可信入口作为普通元数据传入业务，不是业务层重新鉴权的凭据。
- 受保护写入使用读取时的资源版本作为服务端业务前置条件，Controller 传给业务，业务在自身事务或原子 SQL 内比较。归属或权限关联变化须推进相应版本，陈旧写入返回409；不加全局授权锁，不将版本一致性误作业务层鉴权。
- 认证和会话复用 Spring Security。访问层在首次需要授权时读取 EffectiveAuthorizationDTO，通过 Spring MVC 请求属性在同一请求内复用，下一请求重新读取。接口不能自行指定刷新策略，已通过的在途操作按版本与业务约束执行。
- 非 HTTP 只规定职责；具体调用实现根据实际数据决定是否及如何鉴权，本项目不因此建设通用任务身份或执行策略框架。

## RequiresPermission 的目标参数与数据范围

- 注解仅保留四个参数：value（稳定操作编码）、label（目录名称）、resourceId（可选目标路径）、dataProvider（可选只读 Bean 名称）。不增加每个接口独立的刷新、写入、范围开关或管理策略参数。
- 仅声明 value、label 时只检查功能权限。声明 resourceId 后必须读取可信目标并检查适用的数据范围；单独声明 dataProvider 而不提供 resourceId 属于配置错误，明确拒绝。
- dataProvider 显式指定时优先按 Bean 名称及 PermissionResourceDataProvider 类型查找；缺失或类型错误直接失败，不退回自动匹配。未指定时按权限编码前两段匹配提供者 resourceTypes，例如 dataset:dataset:delete 匹配 dataset:dataset；必须唯一，零个或多个均拒绝，不按方法名、类名或表名猜测。
- resourceId 从 Spring MVC 已绑定的方法参数读取：path/query 的 #id、body 的 #request.id，以及明确的嵌套属性。支持具名 Java 参数和显式 Web 参数别名，不需要再配置来源枚举；禁止任意 SpEL、Bean 调用、类型访问、SQL、固定参数下标。缺失、歧义、空值、类型错误或属性读取失败均拒绝。路径长度256、深度8、集合展开500，单条目标只允许唯一非空字符串。
- 普通资源 PermissionResourceDTO 默认 dataScoped=true：按实际授予该操作的有效角色合并 SELF、DEPARTMENT、DEPARTMENT_AND_DESCENDANTS、ALL、CUSTOM，按[角色数据范围](../design/role-data-scope.md)将部门转换为 SSO 当前成员，再用可信 ownerIssuer 和数据库真实 ownerSubject 判定。ALL 仍要求身份源一致且归属有效。不能采用客户端自报归属。
- 角色、菜单等无所属人/部门的全局配置，由可信提供者显式返回 dataScoped=false，不编造归属；这是资源性质，不是接口开关。普通业务资源不得因此默认关闭行范围。返回目标必须与请求一致，不存在时明确拒绝。
- 角色委派、目标权限覆盖、管理员及可信身份源限制独立于通用注解：当前在 Controller 使用 Spring Security 原生 PreAuthorize，由 access 的 RoleManagementAuthorization 执行，不回到 Service，不建立全局操作枚举或逐操作 SPI。菜单绑定描述页面能力，不要求配置者持有被绑定的全部权限，也不会自动给配置者或角色授予权限。
- 业务版本是否必需由完整业务用例决定。需要防止检查后陈旧写入时，提供者返回版本，Controller 传入业务并在事务或原子 SQL 中比较；通用权限拦截不因写操作强制版本或事务。
- 列表/分页/统计须在数据库查询前接入可信范围，不能逐条加载或在内存分页后过滤；单条注解不自动生成业务查询。

## 业务事务与并发控制

- 授权数据提供者只返回数据；权限控制只做身份、权限及数据范围判定，不获取全局锁，不要求或检查业务事务是否存在，不给所有写操作串行化。
- 事务只在组织完整业务流程的公开 Service 实现方法上声明；需要原子性的流程使用@Transactional，默认REQUIRED，不需要事务的流程不机械添加。禁止在类、Controller、Repository、数据提供者或辅助步骤声明事务。数据提供者需要多步一致读取时调用带只读事务的 Service 查询方法，不自行持有事务。内部读取、校验、计算和持久化步骤不重复判断有没有锁或事务，也不逐步骤增加事务注解。
- 查询用例与只读数据契约一致时，Service 可直接实现契约，由调用方注入 Spring 管理的代理。需要单独适配的提供者通过构造器注入 Service 接口，不通过自行 new 服务或同类自调用绕过事务代理，不在适配器中用 TransactionTemplate 补开事务。通用仓储只参与调用方事务，简单 CRUD 的事务由 AbstractService 公开方法负责。
- 事务事件监听的 @TransactionalEventListener 仅选择消费时机，不开启事务，不属于上述 @Transactional 声明。提交后审计需要的新事务仍仅声明于审计 Service 方法。禁止为了调用仓储在适配器内引入 TransactionTemplate 或手工事务检查。
- 并发控制由拥有业务不变量的完整用例统一管理。先选原子SQL、数据库唯一/外键/检查约束及必要的乐观版本；普通按ID修改/删除不额外叠加程序锁，检查实际影响行数并返回明确冲突或不存在结果。
- 仅在先读后写、跨记录规则等确有需要时加显式锁，范围限定到目标记录或业务资源；获取锁、受保护流程及释放边界必须清晰完整，不在辅助步骤散落加锁/查锁逻辑。数据库锁随业务事务结束释放；程序锁必须覆盖其实际保护的业务提交范围。
- 禁止为全部受保护写入提供通用全局授权锁，也不把数据库锁换成全局程序锁或Redis锁继续套用。引入额外锁须说明保护的不变量、资源粒度、生命周期及并发测试。
- 不在业务/授权代码中手工检查TransactionSynchronizationManager来决定是否执行业务、加锁或补开事务；不得仅为断言调用环境而引入MANDATORY或新事务包装层。基础设施用于提交后回调的事务同步不属于业务事务存在性判断，但必须封装并有明确用途。
- HTTP入口统一进行授权判定，所有读写入口使用同一请求快照，不获取锁或强制开启事务。已完成检查的在途操作允许完成，撤权对后续请求生效，不默认承诺中断在途事务。
- 最后管理员保护、角色关联变更、菜单树无环/深度和初始化一次性等真实业务规则，分别在其完整用例中采用必要的目标行/树/状态行保护；不得因移除全局锁而移除这些约束。
- 通过真实业务并发及回滚测试验证规则，不用手工设置线程事务标志或只检查注解来代替实际验证。

## HTTP 权限目录声明

- 新增受保护 HTTP 入口时，在 Controller 映射方法的 RequiresPermission 中同时填写稳定 value 和必填 label，例如 `@RequiresPermission(value = MenuPermissions.CREATE_PERMISSION, label = "新增菜单")`。label 是规范显示名称，不能空白、超过128字符或含首尾空白；不作为授权依据。
- 同一编码用于多个端点时，名称必须完全一致。CapabilityRegistry 在所有单例装配后扫描当前应用实际注册 Controller 的映射方法，兼容组合、接口注解及代理原始类型，不提前实例化 Controller；普通辅助方法、未装配模块不进入目录。冲突或非法定义阻止启动，不发布不完整目录。
- 不再在模块 Configuration 中重复维护 permissions() 清单；权限归属元数据使用三段式编码第一段，不从 URL、方法名或前端路由生成权限。菜单路由及操作绑定仍由管理页面保存。
- 启动同步仅新增定义及刷新名称，保留 ID、停用状态、普通角色授权和历史记录。内置 system_admin 按既有规则补齐当前声明且启用的权限；禁止顺带扩权普通角色或重新启用已停用权限。移除代码声明后，运行时目录交集必须使旧授权失效。

## OpenAPI 与 Swagger 注解

- 所有实际 HTTP 请求/响应 VO 的类及字段必须有 Schema 说明；公共响应、分页及对外嵌套类型同样覆盖。内部 DTO、Model 不一律添加；Controller 不直接导出持久化 Model。
- Schema 说明含义、必填/可选、可空、枚举、读写属性和必要示例，与 Bean Validation、业务校验及真实 JSON 一致。禁止放入真实密码、token、用户隐私或仅开发者理解的章节编号。required 和 nullable 分别设置，不用可选掩盖固定输出的 null 字段。
- Controller 使用 Tag；每个映射方法使用 Operation，显式提供全局唯一且稳定的 operationId 和概要；路径/查询参数使用 Parameter。隐藏框架参数，分页按公共 PageRequest 展开，不复制默认值。文档元数据不参与实际鉴权。
- app 通过 springdoc 汇总实际接口；不手工维护 OpenAPI Schema/paths 副本。接口变更运行 generate:contract，同时审查快照和前端类型；check:contract 与普通后端 verify 校验一致性，禁止跳过失败或手改生成文件。
- 在线文档默认需要现有登录与准入；只读文档不开放业务调用权限，写入保持原 CSRF。MCP/CLI 需另行完成身份、安全边界及真实调用验收，不能直接将全部管理接口开放为 Agent 工具。见[文档与 Agent 接入](../design/openapi-agent-integration.md)。

## 枚举值与范围验证

- 固定类型使用稳定枚举定义，跨模块必要契约放platform；枚举不持久化ordinal。复用既有SupportValue/SupportLabelValue，避免再造同义接口；对外自定义值明确JsonValue及OpenAPI编码。
- String/数字请求字段需要范围验证时使用 `@EnumValue(enumClass = XxxEnum.class)`，普通枚举按name，实现SupportValue时按getValue；必填使用NotNull/NotBlank，集合值在元素类型上标注。禁止复制正则或允许值数组作为第二份枚举来源。
- 不自动修正大小写、空白或数字类型，不跨枚举类接受同名值。自定义枚举值稳定、非空、唯一；程序员配置错误不能转成合法值。
- 枚举元数据需要给前端展示时通过受保护的选项接口返回value、label、description，范围仍由生成契约定义。业务状态组合、父子关系、权限校验由各自用例负责，不混入通用字段验证器。
- 字段注释、Schema及实际校验要区分“省略、null、空字符串、清空、保留旧值”，明确条件必填和更新替换语义。参见[菜单枚举设计](../design/menu-types-and-enum-validation.md)。

管理、权限、会话API禁止缓存由app的ApiCachingConfiguration按路径注册 Spring MVC 的 WebContentInterceptor，在MVC执行前设置，覆盖正常及异常响应；Controller不重复写cacheControl。安全链提前返回保持Spring Security缓存头策略，静态资源及其他API不统一禁用缓存。拦截器不承担授权。

## 通用 CRUD、变更通知与可选审计

- 实体写入由通用Repository实现统一触发变更事件；BaseRepository 继承 JpaRepository，DefaultJpaRepository 仅为原生保存和删除扩展实体变更通知，移除AbstractJpaCrudRepository。Service不注入事件发布器、不继承通知父类、不调用通知服务或辅助审计。详见[通用仓储设计](../design/repository-crud.md)。
- 父类直接注入 Spring 的 ApplicationEventPublisher 并 publishEvent，不新增同用途发布器接口；不包含审计标识判断、权限或全局锁。通用仓储CRUD公开写/批量方法复用调用方Service事务，不声明或开启事务；基础AbstractService的公开写方法使用默认REQUIRED事务，内部子步骤不检查锁/事务状态。业务Service保留完整用例事务、校验与并发规则。
- 需要审计的 JPA 实体实现 `core.Auditable`。业务仓储按实体类型检查审计能力，生成不可变的白名单审计快照。通用事件只负责报告变更。业务快照、请求 VO 和审计日志实体不实现该标记。通用仓储方法只接收实体或 ID。操作人记录字段由调用方填写，业务操作、目标身份等审计信息通过已有审计 DTO 传递。未标记的变更仍发布并供其他消费者处理。
- SaveEntityEvent、UpdateEntityEvent、DeleteEntityEvent 分别携带实际实体，供应用内只读使用。业务仓储显式采集审计所需的前后快照，消费者不重查当前数据替代本次变更事实。
- 提交后处理使用 Spring 的 @TransactionalEventListener(phase = AFTER_COMMIT, fallbackExecution = true)，无事务在写入成功后立即处理；写入失败或事务回滚时，提交后监听器不消费成功变更。禁止在变更通知中手工使用 TransactionSynchronizationManager、注册提交回调或自行遍历监听器。
- 监听器按需注册，使用 Spring 原生 `@TransactionalEventListener` 或 `@EventListener`。按消费者的业务要求处理故障。异常日志不输出载荷或凭据。审计继续按白名单记录不可变业务快照。
- 数据库审计在提交后调用审计Service方法，使用独立 REQUIRES_NEW 事务保存，异常只回滚自身并在消费边界隔离；这是辅助消费者的持久化边界，不是业务用例的事务要求。业务不直接调用底层 ChangeAuditLogService。审计实体持久化不递归触发管理审计。
- 授权、成员等特殊操作按完整业务语义使用通用通知入口，幂等无变化不通知；不为每条关联表写入机械发布 CRUD 事件。不默认建设 outbox、可靠队列、补偿、重试或跨进程事件广播。

## Spring Security 方法授权扩展

- RequiresPermission 的实际授权由 access 的 AuthorizationManager<MethodInvocation> 判断，Spring AuthorizationManagerBeforeMethodInterceptor 执行放行或拒绝；使用框架切点匹配注解，不自建 PermissionAdvisor 重复鉴权流程。Manager 必须明确允许/拒绝，不返回null弃权，不调用目标方法。
- 当前认证主体使用Spring提供的Supplier<Authentication>，生产身份解析复用可信身份服务；Controller不为鉴权额外传用户参数，不从请求体认定操作者。认证缺失为401，权限拒绝交给原生异常适配403，配置、资源不存在及存储异常保留原有失败语义。
- 入口上下文适配仅管理已授权事实的作用域，不包含功能、角色或数据范围判断；通过Spring本次方法调用私有属性传递事实，禁止客户端覆盖或Session缓存，异常/返回/嵌套调用均恢复或清理。
- 方法安全基础设施只延迟取得 AuthorizationManager。资源检查器和 Manager 直接注入各自的固定接口依赖。保持授权100、上下文110、PreAuthorize200的顺序，真实代理与HTTP验证敏感管理保护不被绕过。业务事务、版本及并发规则不迁入授权管理器。

## JPA与jOOQ持久化分工

- 系统基础管理默认使用JPA，数据清洗、动态数据集查询、SQL密集批处理使用jOOQ；按用例和表拥有者选定默认写入方式，不在同一表保留两套可随意互换的写仓储。
- JPA通用技术能力归core.repository.jpa.DefaultJpaRepository，复用Spring Data的SimpleJpaRepository、事务感知EntityManager及参数绑定；实现仍放所属模块repository.impl。不得把业务Service改为继承JpaRepository或把权限逻辑放入持久层。
- 可变JPA实体放模块扁平entity包，基础模块以Sys前缀命名；不可变业务快照放dto包；Controller只使用VO/DTO，变更事件不能保存托管实体引用。@Entity默认不指定name，JPQL使用实体类名；只有明确的名称冲突或外部契约理由才例外。实体使用显式表/字段映射，复合关联键使用JPA主键类型，外部接口ID仍是String。
- Flyway是唯一DDL来源，Hibernate只校验；禁用Open Session in View，不依赖请求结束时才执行SQL。标量外键和批量JPQL优先，不默认建立跨聚合双向关联及CascadeType.ALL。
- 同一PG数据源统一JpaTransactionManager，jOOQ接入Spring事务感知连接；业务Service按完整用例声明事务，通用仓储公开写入口只复用调用方Service事务，不自行声明或开启事务，内部步骤不检查事务或扩大锁范围。外部数据源不宣称共同回滚。
- 新增实体版本交给JPA初始化；条件更新明确匹配并推进版本。批量JPQL和受控native写入先flush再清理缓存；混合查询明确flush时机，禁止直接SQL更新托管实体后继续信任一级缓存。不要用save覆盖客户端未提交字段或完整授权集合。
- 原子upsert仅用于已说明的并发幂等需求，参数化SQL放所属仓储，不拼接用户输入；保留数据库唯一约束，不能以先查再写替代并发保证。常规CRUD优先JPA，不以引入JPA为名把所有jOOQ语句简单改为native SQL。
- 真实PG验证实体校验、提交/回滚、业务版本、目录幂等、授权和审计故障隔离；后续新增实体模块显式声明扫描归属并复验统一事务。详见[持久化协作设计](../design/jpa-jooq-persistence.md)。

JPA仓储统一作为Spring管理的Repository注册，由配置注入同一接口实例；禁止在服务装配方法中临时new仓储绕过异常转换。已声明的业务异常契约须保留，不能把明确的状态缺失错误误判为可恢复初始化。

## 通用实体与Repository契约

- core的Entity/BaseEntity和记录信息接口保持框架中立；BaseRepository 标记 NoRepositoryBean，按需声明仓储契约，BaseService只继承实体管理契约。String是对外实体ID，JPA UUID映射归core.repository.jpa；复合关联键保持真实Key，不能为套用通用CRUD拼造字符串主键。
- 模块可变实体留在扁平entity包，继承适用的JPA主键/记录信息基类；没有创建/更新信息列的表不强制继承记录信息映射。getCreateTime/getUpdateTime采用一致JavaBean命名。
- save遵循JPA新增/合并并返回实体，update作为项目补充仅更新已存在目标；单条/批量写入后统一通知，批量失败回滚，缺失删除幂等且不通知。find直接调用findById，遵循JPA当前上下文的托管/缓存语义，finds 调用原生 findAll，分页和分批由业务用例按场景选择。
- 普通仓储通过通用CRUD实现写入和事件，特殊权限/成员/范围写入在所属仓储复用相同通知入口。禁止在Service中publishEvent/notifyChange或新增另一个通知Service绕回业务层。
- 事件使用模块显式不可变snapshot，不能直接携带托管实体；更新前从真实数据库读取旧值，不能把客户端已修改实体当旧值。批量操作统一预读/刷新，菜单等关联按聚合批量装配，避免逐对象懒加载。
- 模块审计来源由具体用例沿用可信入口信息。无审计事件的通用 CRUD 仍通知日志等消费者。创建信息在更新时从数据库旧值恢复，记录信息不作为权限凭据。


## JPA原生写入口与基础Service

- DefaultJpaRepository 只重写需要补充 ID 或发送事件的写入口。查询、saveAll 和 saveAndFlush 继承 Spring Data JPA；需要事件的批量删除复用逐实体删除。基础仓储接口声明实体及派生查询，由 Spring Data 统一生成代理。通过 repositoryBaseClass 接入通用扩展，专用操作使用仓储片段。事务由 Service 声明。
- 复合键、加锁及特殊参数化写入在具体仓储中直接使用 Spring 管理的 EntityManager。通用仓储使用 SimpleJpaRepository，补充 ID 初始化和实体变更事件。审计快照由具体仓储按业务需要采集。时间字段使用实体映射生成。
- AbstractService实现BaseService，仅委托仓储、组织适用事务；不发布事件、不读取安全上下文。有业务不变量时保留具体校验用例，不强制所有服务继承通用CRUD。
- Spring Data标准仓储没有独立update；项目update是必须已存在的约束入口。save返回值不可改为void或仅新增语义。批量保存可混合新增/更新，失败整体回滚。
- InBatch删除在事件仓储中使用逐实体删除，以便发布每条实体的删除事件，并沿用 JPA 的删除行为；大批量加工通过专用持久化用例实现。
- 不把DomainEvents或JPA回调当作自动历史审计：deleteById、无显式save的脏检查、批量JPQL/native有不同覆盖范围。需仓储事件的用例走统一入口，特殊关联完整写入后统一通知，避免双发。见[ADR-0038](../adr/0038-jpa-native-repository-service.md)。


## JPA查询复用与实体名称

- find(id) 直接调用 findById(id).orElse(null)，finds() 复用原生 findAll；计数、按 ID 批量查找、排序、分页和 Example 查询由具体仓储按需直接使用 Spring Data JPA，通用层不逐一转发。普通查询不为了事件采集重建实体、复制字段或规避一级缓存。
- 更新/删除前的历史采集独立为仓储内部专用能力；必要的数据库旧状态投影仅用于事件和版本，不改变普通find的含义。保留对已修改托管对象的旧值验证。
- ont-basic-service只保留扁平entity/dto包，不保留model包；数据库表映射为Sys*实体，不可变传输与变更快照为*DTO。不得为了去除model而将可变JPA实体直接塞入事件。
- @Entity使用默认类名，除非存在已说明的特殊要求；@Table/@Column仍显式映射Flyway已有表和字段，不能因Java类名变化隐式创建新表。重命名实体必须同步JPQL/HQL、实体扫描与测试，完整校验真实查询。


基础模块持久化规则：sys_表名前缀，默认schema（@Table不指定schema），@Table/@Column及Flyway表/列均有说明；独立实体按实际记录需求复用AbstractRecordEntity、AbstractRecordCreatorEntity或AbstractCreateTime，复合/共享主键保持真实约束。基础ID和关联字段统一String/varchar(50)，不保留UUID参数转换；身份issuer+subject唯一约束保留。普通查询继续复用JPA。不伪造无来源调用的创建人，不因辅助记录信息中断合法内部持久化。


菜单、操作类型、数据字典、系统参数按标识直接更新，接口和实体省去乐观锁版本。保留事务、唯一约束、层级及引用校验。权限与凭据变更按各自的并发约束执行。

资源并发协调使用统一sys_resource_lock表，按lock_key取得独立行锁，菜单键为menu:tree。锁仅由完整业务事务在必要时获取，不在授权层、普通CRUD或数据提供者默认加锁；其他业务优先使用业务行、版本和约束。跨模块复用core技术契约ResourceLockOperations，不直接访问基础模块仓储或锁表。详见[资源锁设计](../design/resource-lock.md)。

资源锁的lock_key是自然资源键，按varchar(128)映射，不套用普通随机业务ID的varchar(50)约定；不得建立一个所有业务共用的锁键。
