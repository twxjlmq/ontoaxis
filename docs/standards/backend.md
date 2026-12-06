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
- 仓储方法按实际持久化语义命名：集合查询使用 findRoles / findRoleMembers，存在性判断使用 existsIdentity，状态判断使用 hasDataSource / isAdministrator；单对象查询须注明不存在时返回空值还是抛错，getRoleByCode 表示必须存在。
- 写入明确区分 insert、update、delete、replace；save 仅用于明确说明新增或更新语义的场景。禁止用 observe、audit、bump、known 等孤立词掩盖具体职责。审计持久化使用 insertOperation 等名称，注释须说明记录的是审计事件、包含哪些快照及同事务要求，不能只写“保存快照”或将其混同技术日志。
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
- 显式声明 `@RestController` 或 `@Controller` 的生产控制器放在所属模块的 `controller` 包，可按能力细分子包；例如 `io.ontoaxis.access.controller.SessionController`。这是本项目包结构约定，Spring 本身不强制包名。
- Controller 由业务拥有模块维护，做绑定、边界验证和结果适配，调用公开 Service；app 汇总 OpenAPI，AIP 仅管自身产品及工具协议。
- Controller同样按资源或内聚用例拆分，不能在Service拆分后继续用ManagementController聚合角色、权限、成员与身份等独立资源。每个控制器只依赖职责所需服务，请求类型归对应资源；不通过换名、门面或公共父类掩盖聚合职责。拆分须验证路由无遗漏/重复，参数绑定、校验、缓存及安全契约保持。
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
- 业务表统一位于 ontoaxis 数据库的 public Schema，统一使用系统前缀 ont_ 加完整业务名称（如 ont_role、ont_permission、ont_menu），不将代码模块名作为表名前缀；模块归属由代码包、仓储和公开服务边界约束；不为每个模块单独创建 Schema，也不据此引入多租户设计。
- 参数值绑定，动态字段/排序/类型由元数据白名单解析；不得将字符串拼接的用户输入当作标识符执行。
- dataset 协调构建和原子发布，按[数据构建契约](../requirements/data-build.md)提供受限接收端/临时产物句柄；不能暴露半批、跨模块直接写正式表或让前序模块反向引用 dataset。
- 动作按已批准命令侧模型提交变更、事件与成功审计；幂等键、预期版本、约束和锁配合防并发覆盖。
- Neo4j 业务数据仅由投影器维护；MERGE 不能代替事件去重、版本防回退及关系稳定身份。
- 建表脚本必须使用 PostgreSQL COMMENT ON TABLE / COMMENT ON COLUMN 为每张业务表及字段提供中文描述，说明业务含义、稳定编码及必要的空值/时间语义；行内注释不能替代数据库元数据描述。
- 当前项目尚处首次正式发布前的开发阶段，不承担历史数据库兼容升级：已有表的字段、约束、索引和中文描述直接维护在其原始建表脚本中，不为这些调整新增 ALTER TABLE 补丁或拆散同一张表的定义；新表可按职责另设脚本。结构变化通过重建开发/测试库验证，不自动清空使用者现有数据库。
- 首次正式发布并确定需要保留的数据库基线后，已发布迁移脚本不再改写；后续结构变更使用新增迁移，并验证索引、数据兼容、锁影响与恢复。Git 提交不等于正式数据库基线发布。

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
- `@since` 写新增该类型时实际引入版本的具体字面值，只保留版本号，例如 `@since 0.1.0`。版本来源为 backend/pom.xml 的 revision，但类头注释须去掉 `-SNAPSHOT` 等构建阶段后缀；例如构建版本 `0.1.0-SNAPSHOT` 对应 `@since 0.1.0`。不写 `${revision}` 占位符，不随项目升级批量刷新旧类型的引入版本。Maven 的 revision 及依赖、发布配置仍按实际构建版本管理，不因注释规则而修改。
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

## 系统资源标识与提交并发

- 角色、权限等独立管理资源使用UUID主键id，code为具有唯一约束的稳定业务编码；关联表使用外键ID及联合唯一/主键，不要求为纯关联记录额外建立无用途ID。
- 管理接口按资源ID定位，不能把用户可读业务编码混作内部关联主键。权限声明和代码鉴权继续使用稳定permission code，不将数据库UUID硬编码进注解或业务逻辑。
- 普通管理删除仅接收ID；在短事务内重新检查权限、引用、内置资源保护和必要状态，不要求客户端提交版本。修改及完整替换权限集合采用expected version，防旧页面覆盖新状态；读取页面不持有数据库锁。
- 区分整批替换与增量授权：整批保存含新增、保留和取消，需要版本冲突检查；单个成员新增/撤销以唯一约束和短事务保证幂等及并发安全，不要求角色版本，也不推进角色编辑/权限集合版本。最后管理员保护、审计及撤权锁不能省略。

## 仓储职责与ID边界

- 仓储围绕明确持久化职责设计，禁止将角色、权限、身份映射、审计和事务设施集中于万能ManagementRepository；已有角色仓储优先整理复用，避免新增第二套同职责SQL。具体拆分见[访问管理持久化](../design/access-persistence.md)。
- 手写公开接口与DTO的资源ID统一String；数据库原生UUID只在jOOQ实现边界转换和校验。String是接口约定，不代表数据库改为varchar，也不代表省略非法ID校验。
- 权限增量新增/撤销与完整替换用明确不同方法及路径。增量幂等操作不要求客户端版本；权限真实变化仍推进服务器权限集合版本，使显式replace的旧快照失效。成员变更不推进权限集合版本。

## 普通管理操作审计复用

- 角色、菜单、字典及系统参数等普通管理操作统一使用system的ont_operation_audit，不按业务表逐一建立审计表。专业业务执行事实保持所属模块职责。
- platform定义公共OperationAuditService契约，业务模块显式筛选快照；system负责通用Repository与SQL。业务适配服务不得跨模块直接访问审计表，也不能把审计塞回角色或菜单仓储。
- 成功审计同步参加调用方已有事务，审计失败回滚业务；禁止空实现、异步、提交后写入或独立事务伪造成功。快照不含秘密，每份UTF-8最多131072字节，超限拒绝而非截断。
- 稳定操作者来自可信认证上下文或初始化流程，禁止采用HTTP请求自报身份。详细字段与未实现范围见[统一管理操作审计](../design/operation-audit.md)。

## 初始脚本和管理服务职责

- 初始建表一表一文件，采用V版本__create_完整表名.sql；字段、约束、索引及中文COMMENT归入同一文件，内置数据独立initialize脚本。模块汇总后的Flyway版本全局唯一，按外键和种子依赖安排执行顺序。首次发布后的变更脚本按完整变更组织，不强制一变更只改一表。
- 角色定义、角色权限、角色成员、身份目录、实时鉴权和启动同步按变化原因拆分；Controller直接调用对应Service，不以Facade名称容纳无关业务规则，也不为保留旧类名增加纯转发包装。服务内部复用仓储、委派规则和审计，不复制SQL。
- 拆分服务必须同步核对Spring代理事务、写锁顺序、执行时鉴权、CAS、幂等、最后管理员及审计失败回滚；直接Service调用也须受保护。
- 脚本规则与服务契约见[数据库脚本组织](../design/database-scripts.md)、[访问管理服务职责](../design/access-services.md)。

## jOOQ仓储基础能力复用

- jOOQ仓储统一复用platform的AbstractJooqRepository，使用requireDslContext、hasDslContext及适用的parseUuid；不在子类重复保存相同上下文或复制相同获取/校验逻辑。
- 父类保持单层技术职责，不持有业务表、不做通用CRUD、不创建或关闭连接、不开启事务。业务SQL、记录映射、约束与锁仍由所属模块维护；实际数据库资源由Spring管理。
- 缺少数据库的异常策略由具体模块显式声明。保留准入查询的空结果、管理操作失败关闭及各模块错误码；可用性检查只表示是否装配上下文，不能作为连接健康检查或授权通过的依据。
- 提取父类后必须复验构造注入、严格ID、无数据库分支、事务绑定及审计回滚。细节见[jOOQ仓储公共基础能力](../design/jooq-repository.md)。

## 统一资源路由、分页与响应

- Controller类使用@RequestMapping声明相同的资源前缀；接口采用资源单数及明确动作，例如/api/access/role/list，方法名list或getList；子资源权限、成员仍各自成类。GET/POST语义和Service门禁不变。
- 分页接口使用公共PageRequest VO及@Valid @ModelAttribute，默认值、页码/条数边界由公共类型维护，禁止各Controller重复写page/pageSize的@RequestParam默认值。资源筛选条件独立，不将无关字段集中进公共分页VO。
- JSON业务响应显式选择BaseResponse、DataResponse、ListResponse或PageResponse；基础仅code/msg，数据包装增加data，分页data包含items/total/page/pageSize。删除等无数据操作只返回基础响应。
- code只能是整型状态码，成功通常200，错误与真实HTTP状态一致；msg为字符串。禁止code="OK"、外部字符串业务码或用HTTP200掩盖失败。内部业务错误码保留在异常和日志；ResponseEntity仍管理真实HTTP状态和缓存头。
- 认证、准入、异常处理和生成契约一起遵循包装，前端platform统一校验解包。OIDC重定向、退出表单、静态资源不套JSON包装。细节及例子见[API统一契约](../design/api-response.md)。

统一响应类使用稳定继承契约：BaseResponse唯一维护code/msg及默认成功值，DataResponse<T>唯一定义data，ListResponse<T>/PageResponse<T>分别特化列表/分页；不得在各子类重定义这些字段或默认值。响应类采用private final字段和只读getter，不使用无法继承自定义父类的record；PageData等独立值对象仍可用record。继承调整须验证实际JSON没有重复字段、额外包装或类型变化。

## 接口与实现包归属

- 仓储契约放所属模块repository包，Jooq等具体实现放repository.impl；服务契约放service包，Default等接口实现放service.impl，保留已有清晰类名，不统一改成含混Impl后缀。
- 只有装配层和必要的实现级测试直接使用impl类型；Controller、跨模块调用和业务协作优先依赖公开接口。包迁移不能通过旧路径转发壳保留重复定义。
- 没有接口的内部协作能力按明确职责放service.support等包，不为塞进impl而添加空接口。请求/结果契约不归impl，不与具体技术实现绑定。
- ont-access当前已按以上规则整理；IdentityDirectoryService定义目录查询及身份观察契约，由service.impl.DefaultIdentityDirectoryService实现。装配仍放config，框架回调与事务注解保留在实际实现方法，需复验Bean识别和代理。
- 现有其他模块的目录不在本次批量移动范围，后续触及同类结构时按规则整理；该约定不改变模块依赖与数据拥有者。

## 应用安全装配归属

- 最终SecurityFilterChain、全局URL访问规则、链顺序与应用登录/退出策略放app.config；当前由LoginSecurityConfiguration装配。platform提供通用OIDC服务、过滤器、属性契约及认证扩展，不硬编码access/system等业务路径白名单，不引用app类型。
- access保有准入与权限业务实现，app按公开契约装配；不能把业务授权规则搬入安全配置。模块自身的数据库、仓储、服务和属性配置仍在各自config，不将全部@Configuration集中到app。
- 安全装配移动须同步Bean注册、测试包、Javadoc与文档，并复验默认拒绝、外部凭据隔离、Cookie/CSRF、OIDC和前端重定向，防止旧链残留或重复注册。

## 声明式功能权限

- 敏感管理用例在受 Spring 代理的 Service 公共方法上标注 RequiresPermission；不在 Controller 或业务方法内主动调用 requirePermission/requirePermissionForWrite。权限编码引用模块常量，不根据 URL/方法名推导。
- 写用例必须同时使用 Transactional 与 write=true；事务 advice order=0、权限 advice order=100，权限拦截在事务内取得授权锁后重新检查。不得改成事务外的单次预检，也不得删除业务委派、最后管理员、版本、资源状态与审计约束。
- 注解只支持功能编码和 write，不支持类级声明或资源表达式。实现方法优先、接口回退；禁止同类自调用、private/final 方法或手工 new 对象作为受保护入口。可信初始化/观察/同步不能通过普通用户入口暴露。
- 新增管理公共方法须增加权限覆盖与代理回归；前端菜单可见性不构成接口授权。缺少授权实现、权限未知、写入缺少事务时失败关闭。
