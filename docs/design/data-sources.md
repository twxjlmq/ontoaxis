# 数据源管理

「数据接入 → 数据源管理」按照[连接器类型](https://www.palantir.com/docs/foundry/data-integration/source-type-overview)展示不同的接入方式。先搜索或选择来源，再填写对应表单。数据源按负责人隔离。数据库使用 Trino，文档和接口单独校验，不创建 Trino 目录，也不显示浏览库表操作。

## 文档与接口

| 来源 | 填写方式 | 保存和试连时的检查 |
|---|---|---|
| 本地文档 | 从文档下拉框选择本人文件管理中的 CSV、TXT、Markdown 或 PDF 文件，支持按文件名跨目录搜索，也可选择文件管理中的目录上传，留空时按数据源名称自动归档 | 文件查看权限、归属、状态、摘要及可读性 |
| 在线文档 | HTTPS 文档直链或飞书新版文档链接 | UTF-8 文本、Markdown、CSV、PDF 或飞书文档纯文本 |
| REST API | HTTPS 基础地址或 GET 直链，可配置授权 | 默认试连 GET，基础地址可仅校验主机与授权格式 |

新上传文档时，「上传位置」支持按完整路径搜索本人在文件管理中创建的目录。明确指定时直接写入该目录。未选择时使用根目录下与数据源名称完全相同的目录，不添加前后缀。首次上传前需要先填写合法名称，已有同名目录时复用，已归属其他来源时要求显式选择。已登记的默认目录按标识复用，移动或改名后仍有效。选择已有文件不移动原件。文档和 API 均不提供「已添加的表」或「探索来源」。

上传和登记是两个操作。取消登记仍会保留已上传的原件，可在文件管理中清理。绑定使用原件 ID，移动、重命名不改变引用。多个来源可引用同一份原件，停用仍保留绑定。换绑后，若原文件已无来源引用，允许删除。

远程访问默认关闭。通过 `ONTOAXIS_SOURCES_ALLOWED_HOSTS` 配置由部署方控制且信任的主机名，使用小写、逗号分隔，如 `api.example.org,docs.example.org`。只允许精确匹配的 HTTPS 主机和 443 端口，须在网络侧控制域名解析和出站访问。地址会显示在列表中，请勿填入任何秘密。地址不接受账号、查询串或片段。不跟随重定向，不传递浏览器凭据。资源请求上限 10 秒、4 MiB，每实例最多 4 个并发操作。只接受直接返回 200 的地址，登录页和 HTML 分享页不可作为文档直链。

文档来源可引用已上传的原件，非数据库来源无需 Trino 目录。新增时在 `resource` 中提交 `connector` 和 `target`，与数据库的 `connection` 二选一。类型为 `document` 时目标是原件 ID，`online-document` 和 `rest-api` 使用 HTTPS 地址。编辑时不改变来源类型，替换目标时默认试连，失败保留旧绑定。仅改名称或用途可省略连接。API 可在本次保存时选择仅登记基础地址（`resource.baseOnly=true`），仍检查主机、令牌端点和授权格式，不代表远程凭据已验证。

## 在线文档和 REST API 授权

两种来源共用同一套表单。测试、保存和再次访问都在后端完成授权。授权失败时保留原设置。请使用需要的最小权限，勿在来源名称、用途或地址里填写秘密。

| 授权方式 | 表单与发送方式 |
|---|---|
| 无需授权 | 默认选项。已授权来源选择此项并成功保存后移除原授权。 |
| [Basic](https://www.rfc-editor.org/rfc/rfc7617.html) | 输入用户名和密码，用户名不包含冒号。 |
| [Bearer Token](https://www.rfc-editor.org/rfc/rfc6750.html#section-2.1) | 填写令牌本身，由后端添加 Bearer 前缀。 |
| API Key | 自定义一个请求头名称和密钥，默认名称为 `X-API-Key`。密钥不拼入 URL。 |
| [OAuth 2.0 客户端凭据](https://www.rfc-editor.org/rfc/rfc6749.html#section-4.4) | 填写令牌地址、客户端 ID、客户端密钥，可选填空格分隔的 scope。客户端以 `client_secret_basic` 认证。每次访问前通过 POST 换取短期 Bearer 令牌，不保存返回的令牌。 |
| 自定义请求头 | 输入 1 到 8 组名称和完整值，例如 `Authorization` 搭配自定义前缀，或同时设置应用 ID 和应用密钥。禁止重复名称、换行、覆盖 Host、Cookie、代理和转发等受控字段。仅支持静态头值。 |

OAuth 令牌地址同样需要加入 `ONTOAXIS_SOURCES_ALLOWED_HOSTS`，使用 HTTPS 443，不接受查询参数、账号、片段或重定向。令牌请求限 6 秒、64 KiB。远端拒绝授权时会提示检查凭据和授权范围。

远程来源默认无需授权。整组授权信息使用与数据库凭据相同的部署密钥加密，密文绑定来源 ID、类型、授权方式和目标。按下文说明配置和备份 `ontoaxis.trino.credential-key`。列表和详情只返回 `authType`。同地址编辑时可沿用原授权，或点「更换凭据」填写完整的新授权。切换地址后必须重新填写或明确选择无需授权。

接口通过 `resource.auth` 提交授权。省略表示新增时无需授权或同地址编辑时沿用已有授权，显式 `{"type":"NONE"}` 表示移除。其余类型使用 `BASIC`、`BEARER`、`API_KEY`、`OAUTH2` 或 `CUSTOM`。用户名或客户端 ID 使用 `principal`，密码、令牌或客户端密钥使用 `secret`，OAuth 另填 `tokenUrl` 和可选 `scope`，API Key 和自定义头通过 `headers` 键值对象提交。

## 接口管理与文档同步

API 来源详情中的「接口管理」允许在同一基础地址下配置多个接口。配置由来源负责人维护，新增、修改和启停使用来源修改权限，删除使用「删除接口或原始表登记」权限。删除接口会清除对应快照和同步计划。来源连接检查优先请求首个已启用的 GET 接口，没有可用 GET 接口时请求来源地址。只提供 POST 的服务请在接口管理中手动预览。

- 接口路径相对于来源地址，留空表示直接请求该地址。查询参数逐项填写。POST 支持 JSON 正文，预览和同步都要确认后才发送。授权信息只填在来源的授权配置中，路径、请求参数、正文和映射均按普通配置保存。
- 记录位置和字段映射使用 JSON Pointer。例如响应为 `{"data":{"orders":[{"id":42}]}}`，记录位置填 `/data/orders`，映射「订单号」填 `/id`。不设映射则保留原记录。每页 JSON 和映射结果分别限制为 512 KiB，单页最多 1,000 条。解析失败、字段不存在或超限均不覆盖已保存结果。
- 在线文档支持「文档预览」和「同步记录」。文本、Markdown、CSV 按纯文本预览，长文本展示前 10 万字符，PDF 通过单独窗口打开。同步时比较内容摘要，记录触发方式、时间、结果和变更情况，保留最近成功的文档。换绑地址或授权后需重新同步。
- 两类来源的预览、同步、快照正文和计划管理使用「预览与同步来源数据」权限。计划默认关闭，在 GET 接口行或在线文档的「同步记录」页签中设置，间隔为 5 至 43,200 分钟。服务端任务开关为 `ONTOAXIS_TASKS_ENABLED`。到期后按当前身份重新核验权限和配置版本。来源或接口变更后需重新启用，停机期间错过的周期不会集中补跑。已开始的网络请求不会因关闭计划自动撤销。
- V029 至 V033 创建接口、在线文档快照、同步记录、同步计划和内容版本表。接口与在线文档同步只保存本地内容，不生成原始表、发布数据集定义或写入对象实例。

### GET 接口自动分页

在「接口管理」新增或编辑 GET 接口，选择分页方式。已有接口默认不分页。试连、预览只取第一页，手动同步和定时同步从配置的起点重新采集，记录位置必须指向数组。分页参数不能和普通查询参数重名。POST 仍须手动确认，只执行单次请求。

| 方式 | 配置示例 | 结束条件 |
| --- | --- | --- |
| 页码 | 位置参数 `page`，起始页 1，每页条数参数 `size` | 配置 `/hasMore` 时读取布尔值，否则读取至空页 |
| 偏移量 | 位置参数 `offset`，起点 0，条数参数 `limit` | 每页按实际记录数递增，结束规则同页码 |
| 游标 | 位置参数 `after`，条数参数 `limit`，下一游标路径 `/paging/next` | 首次不传游标，后续按原地址传递返回值。显式 null 或空串结束，缺少字段视为错误 |

例如远端返回 `{"items":[{"id":42}],"hasMore":false}`，记录路径填 `/items`，是否还有下一页填 `/hasMore`。只按当前接口地址请求，不跟随外部链接。页码或偏移量模式未配置结束标志时，末尾空页也计入最大页数。每轮最多请求 100 页、提取 10,000 条、4 MiB，整批时限为 45 秒，在每页请求前后核对。发生超时、重复页、游标循环或达到上限仍未结束时，丢弃本次结果，保留上次成功快照。失败日志按来源、接口、阶段和页序定位，不打印请求参数或游标。

### 历史版本

在接口行或在线文档的「历史版本」中查看当前绑定的历史、对比当前内容、恢复指定版本。查看和恢复要求来源负责人具有执行权限。相邻同步结果的媒体类型和内容摘要相同则不重复存储。文本对比高亮首尾相同部分之间的变化区间，PDF 可分别打开查看。恢复前核对当前内容标识及配置版本，若已发生变化，刷新后重新选择。恢复会创建新版本，只替换本地快照，不调用外部接口或修改原文。后续同步仍按线上内容更新。

每个接口或在线文档跨配置合计保留最近 20 个变更版本。改名、修改用途及停用后重新启用保留历史。来源换绑地址或授权、接口修改方法、路径、规则时，旧配置下的内容不再展示或允许恢复。飞书自动刷新令牌不改变绑定。删除接口会清理其全部历史。

### 飞书云文档登录

在飞书开放平台创建应用，按[飞书授权指南](https://open.feishu.cn/document/server-docs/api-call-guide/calling-process/get-access-token?lang=zh-CN)配置回调、文档只读权限 `docx:document:readonly` 和[离线访问权限](https://open.feishu.cn/document/uAjLw4CM/ukTMukTMukTM/authentication-management/access-token/refresh-user-access-token-v3) `offline_access`。完成应用发布和用户可用范围配置后，按下表设置后端环境并重新启动。飞书登录只用于文档读取，系统登录仍使用原身份平台。

| 环境变量 | 配置 |
| --- | --- |
| `ONTOAXIS_FEISHU_APP_ID` | 飞书应用 App ID |
| `ONTOAXIS_FEISHU_APP_SECRET` | 通过部署秘密注入 App Secret，勿写入仓库或前端 |
| `ONTOAXIS_FEISHU_REDIRECT_URI` | 浏览器访问本站的同源地址拼接 `/api/dataconnection/data-source/feishu/callback`，必须与飞书登记值一致。生产用 HTTPS，本地示例为 `http://localhost:5175/api/dataconnection/data-source/feishu/callback` |
| `ONTOAXIS_SOURCES_ALLOWED_HOSTS` | 在已有列表中增加 `open.feishu.cn`，浏览器还需能访问 `accounts.feishu.cn` |

1. 在「在线文档」粘贴 `https://团队域名.feishu.cn/docx/文档标识` 形式的新版文档地址。带跟踪参数的标准链接会在离开输入框时清理。知识库、表格和多维表格链接不在本次接入范围内。
2. 选择「飞书云文档 · 登录授权」，点击「登录飞书」，在新窗口授权。会话只保留最近一份登录草稿，有效期 10 分钟。授权完成后可先测试再保存。取消或失败时原绑定保持不变。
3. 系统通过[飞书文档纯文本接口](https://open.feishu.cn/document/server-docs/docs/docs/docx-v1/document/raw_content)读取正文，不保留排版、图片和附件。试连、预览、手动和定时同步使用同一授权。令牌加密保存，访问前按有效期自动刷新。若刷新权过期、应用变更或用户撤权，请编辑来源并重新登录。

服务端以当前会话、身份、来源和地址校验一次性状态及 PKCE，浏览器表单仅提交草稿标识。多实例需确保回调及保存使用同一服务端会话。反向代理和访问日志应排除回调查询串及授权头。

## 创建数据库连接

1. 选择「新增数据源」，搜索或选择数据库类型。
2. 填写名称、主机、端口、账号、密码及用途。使用 Trino 所在网络能访问的主机和端口。以本机开发环境为例，后端使用宿主机上的协调器端口，Trino 访问 PostgreSQL 则使用服务名 `postgresql`、端口 `5432` 和数据库名 `ontoaxis`。
3. 在「连接参数」中点击「自定义参数」，逐行填写驱动参数名和参数值。也可搜索并添加当前数据库的常用参数，允许混用。无需额外配置时可以跳过。
4. 可先点「测试连接」。系统只在本次请求内使用临时目录，返回可访问的模式数量。零也表示请求成功。修改连接字段后清除测试结果，切换类型会清除账号密码和已选参数。
5. 保存时创建独立目录并重新验证连接。成功后可搜索名称或地址、查看详情、测试连接、浏览结构、修改名称与用途、启停。停用保留目录并阻止该来源的测试和浏览。编辑动态数据库连接时回填已保存的账号，密码始终留空。

| 类型 | 默认端口 | 数据库字段 |
|---|---|---|
| PostgreSQL | 5432 | 数据库名 |
| MySQL | 3306 | 数据库名选填，填写后只浏览指定库 |
| Oracle | 1521 | 服务名 |
| SQL Server | 1433 | 数据库名 |
| ClickHouse | 8123 | 数据库名 |

[Trino 484 的 MySQL 连接器](https://github.com/trinodb/trino/blob/484/plugin/trino-mysql/src/main/java/io/trino/plugin/mysql/MySqlJdbcConfig.java#L37-L43) 要求 JDBC 地址不带库名。MySQL 表单中的库名用于过滤浏览结果。留空时列出账号可访问的库，填写后仅显示与 Trino 返回名称完全一致的库。试连统计、库列表、查表和查看字段共用此范围。指定库不存在或不可见时结果为空，可核对库名和权限，不会自动展示其他库。

在编辑页面修改或清空 MySQL 库名后保存即可更新浏览范围。保留原账号时，修改主机、端口或库名无需重新填写密码，保存时会用原凭据按新地址重新封装；变更账号时须重新填写密码。浏览范围不改变数据库账号本身的授权。

## 连接参数

常用参数按数据库类型切换，提供示例和固定选项。自定义参数可直接填写驱动支持的其他名称和值，例如 PostgreSQL 的 `preferQueryMode` 和 `simple`。两类参数都可以改名、改值和删除。驱动可能忽略未知参数，试连成功只说明元数据可访问。参数会显示在详情和编辑页面，也会写入 Trino 目录。只填写非敏感值，凭据仅通过专用输入框提交。

| 数据库 | 配置示例 | 说明 |
|---|---|---|
| MySQL | `connectionTimeZone=Asia/Shanghai`、`characterEncoding=UTF-8` | 可用 `forceConnectionTimeZoneToSession` 控制是否同步会话时区。使用区域名同步时需在 MySQL 中加载时区表。采用 [Connector/J 单主机属性](https://dev.mysql.com/doc/connector-j/en/connector-j-reference-jdbc-url-format.html)，避免被 [Trino 默认属性](https://github.com/trinodb/trino/blob/484/plugin/trino-mysql/src/main/java/io/trino/plugin/mysql/MySqlClientModule.java)覆盖。 |
| PostgreSQL | `statement_timeout=30000`、`ApplicationName=OntoAxis` | 语句超时单位为毫秒，连接和读取超时单位为秒。后端将语句超时转换为固定的启动选项。[pgJDBC](https://github.com/pgjdbc/pgjdbc/blob/REL42.7.11/pgjdbc/src/main/java/org/postgresql/core/v3/ConnectionFactoryImpl.java) 启动时使用 JVM 时区，未开放单连接时区。 |
| Oracle | `oracle.jdbc.timezoneAsRegion=true` | 控制时区的表示方式，另可配置 NCHAR 和读取超时。 |
| SQL Server | `sendStringParametersAsUnicode=true` | 可配置字符串传输、应用名称、超时和响应缓冲方式。 |
| ClickHouse | `use_time_zone=Asia/Shanghai` | 可设置时间解析时区及连接和读取超时。 |

每个连接最多 16 项。按驱动文档填写参数名并保留大小写，只差大小写的名称视为重复。常用超时参数上限为 300 秒，按字段标注填写正整数。

自定义参数名最长 64 个字符，英文字母开头，其余可用英文字母、数字、点、下划线和短横线。值最长 100 个字符，支持文字、数字、空格和 `_ . , : + / @ -`。后台会校验常用参数的格式和取值，拦截凭据、目标地址、驱动扩展和嵌套配置等保留参数。请分行输入，不要粘贴整段 JDBC 连接串。

## 编辑连接

- 编辑时显示原主机、端口和数据库名或服务名。连接类型不变。只修改名称和用途时保留已有连接和凭据，无需重载。
- 打开动态数据库连接的编辑页时，系统单独读取并回填账号。保留原账号时，密码留空即沿用原密码，也可直接填写新密码；修改主机、端口、库名或参数无需重新填写密码，保存时按新连接目标重新封装凭据。更换账号时需要填写对应的密码。MySQL 库名仅用于过滤，不影响凭据复用。已配置的存量静态来源可以用完整的新凭据转为独立的动态来源，原静态目录保持不变。
- 「测试连接」仅验证本次填写的参数。未修改连接时测试现有连接。已停用的来源仍可修改配置，保存不会自动启用。支持的连接器由类型接口提供，原类型缺失或不支持时只能编辑名称和用途。
- 保存连接变更时，后端先检查当前负责人和版本，再创建并验证候选 Catalog。事务提交时重新校验版本并切换绑定。失败时清理候选目录，保留原记录。成功后清理原动态目录。旧目录清理失败时记录告警，新的绑定保持有效。
- 数据源 ID、负责人和启停状态保持不变，动态 Catalog 名会改变。使用方应通过数据源 ID 取当前绑定。切换前发起、切换后才返回的旧目录查询结果会被丢弃。

## 运行环境

本机开发时将下列配置按需追加到 `config/application.properties`，与登录和文件存储共用[本机配置](../../README.md#本机配置)。

- 使用支持[动态 Catalog](../../docker-compose/README.md#trino-动态-catalog)的 Trino 和持久化目录存储。应用账号需要创建、删除和浏览目录的权限。限制其他账号直接使用这些目录或更改其定义。V026 保存连接器、地址、认证密文和 JSONB 连接参数。静态目录沿用原来的部署配置。
- 本机默认协调器为 `http://127.0.0.1:18081`。远程环境设置 `ontoaxis.trino.coordinator` 为固定 HTTPS 根地址，需要时注入 `ONTOAXIS_TRINO_TOKEN`。浏览器到应用也应使用 HTTPS。部署时按源数据库要求配置 TLS、证书信任和最小权限账号。
- `ontoaxis.trino.trusted-hosts` 是由 Trino 网络解析的可信主机集合，默认只有开发用的 `postgresql`。默认允许其他主机解析到内网 IPv4 地址，校验全部解析结果后将第一个地址固定到目录。设置 `ontoaxis.trino.allow-private-ipv4=false` 可限定为可信主机。仅支持对应类型的默认端口及 `ontoaxis.trino.additional-ports` 中的额外端口。生产部署还应在 Trino 网络层限制出口与 DNS。
- 使用 `ontoaxis.trino.credential-key` 注入 Base64 编码的 32 字节随机密钥。远程协调器必须配置。仅本机回环协调器允许在首次使用时自动生成工作目录下的 `.local/source-credentials.key`。限制文件权限，保持启动目录稳定。密钥应单独安全备份，与应用数据库、Trino 目录文件配套恢复。切勿直接覆盖现有密钥，否则原密文将无法解密。
- 账号与密码通过 AES-GCM 加密保存，绑定目录、类型及地址。使用 [Trino JDBC 额外凭据](https://trino.io/docs/current/connector/postgresql.html#data-source-credentials) 在查询时传入。目录文件及 [CREATE CATALOG](https://trino.io/docs/current/sql/create-catalog.html) 语句记录凭据引用名、连接目标和非敏感连接参数。代理和调试工具不得记录请求正文或凭据头。

## 数据源详情与原始表

点击名称打开全屏详情并重新加载当前配置。数据库来源按以下五个页签组织，页签内容独立滚动。

- **概述**。左侧展示原始表数量、健康状态、最近检查时间、连接摘要与最近变更。右侧显示基础信息，有修改权限时可直接修改名称和用途。点击原始表数量进入已添加的表。已停用的来源保留本地记录。
- **连接参数**。显示目录方式、Trino 目录、地址、端口、库名及自定义参数，可进入连接编辑。数据库账号仅在有权限的编辑表单回填，密码不回显。
- **已添加的表**。按最近同步时间倒序分页，支持按库名、模式名或表名搜索，查看本地结构、重新同步及删除登记。
- **探索来源**。左侧按需展开库或模式，支持搜索库及当前已展开的表。已添加的表显示标记并禁用重复添加。右侧默认预览字段，具备「预览与同步来源数据」权限（`dataconnection:data-source:execute`）的负责人可点击「数据预览」读取当前样例。样例仅读取前 50 列、最多 20 行，单元格长值截断，不写入日志或原始表。只能选取通过服务端元数据校验的库、表和字段，不接收自由 SQL。
- **日志**。变更记录包含创建、修改与启停。健康监控记录已保存连接的手动检查、结果和耗时，配置版本变化后需要重新检查。原始表变更显示成功拉取、同步及删除登记，同步记录包含新增、移除和类型变化的字段数量。预览要求执行权限，系统不会自动向角色授予该权限。

本地文档、在线文档、REST API 分别显示「文件管理」「配置参数」「接口参数」，可检查和编辑绑定信息。保留概述、变更记录和连接检查，不显示数据库专用的表管理和探索功能。

### 原始表维护

「原始表管理」位于 `/dataconnection/raw-tables`，与数据源详情的「已添加的表」共用同一份登记。更新信息列单行显示最近更新时间，点击后在弹出框查看创建人、创建时间、更新人和更新时间。跨来源列表通过 `GET /api/dataconnection/raw-table/list` 查询，支持 `sourceId`、`query`、`page` 和 `pageSize`。按负责人和数据库来源限定列表与总数，再按来源名、库或模式、表名匹配关键字。列表只读取本地摘要，返回来源和登记两个版本供后续操作校验。来源选择器通过 `GET /api/dataconnection/data-source/list?databaseOnly=true` 分页搜索，停用来源可用于筛选，不能用于拉取。

同步结构不导入业务行，也不触发对象同步。按源表顺序对每个字段名和类型分别进行 UTF-8 编码，每段后追加一个零字节，计算整个序列的 SHA-256。同步时间和登记版本变化不影响指纹。下游发布[逻辑数据集](logical-datasets-and-object-storage.md)时记录依赖的结构指纹，按需读取时复核字段兼容性。

- **拉取原始表**。在原始表管理中选择数据库，或从数据源的「探索来源」「浏览库表」进入。选择库或模式和表，预览字段后拉取。搜索字段只筛选预览，保存时服务端重新通过 Trino 读取完整的有序字段名和类型。每个数据源内同一路径只能登记一次。MySQL 的指定库限制同样适用于拉取和同步。
- **数据预览**。具备执行权限时可主动读取样例。仅统计本次样例内的真实空值。至少有两行时，对整数、字符和 UUID 列检查样例内的唯一性，排除空值、空白及截断值。提示的候选键不代表源库约束，统计结果和样例行均不写入登记。预览列头在列名前显示字段类型图标；探索来源复用已读取的字段结构，原始表数据预览按需读取元数据补齐类型。
- **查看结构**。点击表名或「查看结构」读取本地最后一次成功同步的字段。数据源停用或暂时不可达时仍可查看。原始表不保存业务行、凭据或历史版本。
- **同步结构**。确认后从当前连接重新读取相同路径，成功时保留登记标识并替换字段。连接被编辑、来源停用、表不可访问、字段为空或登记版本冲突时，本次同步不覆盖已有结构。更换来源地址后，先核对目标库表再执行同步。
- **删除**。确认后仅移除本地登记和字段，不向源库发送删除操作。重新拉取会产生新的登记标识。已被[管道发布版本](pipeline-and-datasets.md)引用的原始表禁止删除。发布时由接入模块锁定登记并复核依赖，引用和发布在同一事务提交。

接口位于 `/api/dataconnection/data-source/{sourceId}/raw-tables`。操作限数据源负责人，沿用数据源查看权限访问 `GET /list` 和 `GET /{id}/fields`。拉取与同步共用 `POST /pull`，需要数据源修改权限。删除通过 `POST /{id}/delete` 提交登记版本，需要单独授予「删除接口或原始表登记」权限（`dataconnection:data-source:delete`），迁移时不向原有角色追加授权。

远程读取在本地事务外完成。写入事务内再次检查来源版本和启用状态，持有该数据源的共享行锁直至保存完成。唯一约束防止重复登记，登记版本防止并发更新或旧页面删除已更新的结构。遇到冲突时刷新列表核对最新状态。

## 接口和故障恢复

- 在 `/api/dataconnection/data-source/{id}` 下，`GET /detail` 查询本人负责的数据源，`GET /history` 按 CHANGE、HEALTH、TABLE 分页。数据库手动检查调用 `POST /check`，文档与接口沿用 `POST /resource/check`。未保存配置的试连不改变正式连接健康状态。探索树通过 `GET /raw-tables/names` 取得指定模式的登记名称，样例通过 `GET /sample` 单独请求。
- `GET /api/dataconnection/data-source/types` 返回支持的连接器、默认端口、数据库字段和常用参数建议。测试和新增要求新增权限。测试提交连接参数，新增提交名称、用途及嵌套的 `connection`，不接受前端指定的 Catalog 名或任意 JDBC URL。动态数据库的编辑页通过 `GET /api/dataconnection/data-source/{id}/username?version=当前版本&connector=数据库类型` 读取账号。接口要求修改权限，校验归属、版本和类型，响应禁止缓存，仅返回账号。列表、详情和保存结果不携带数据库账号或密码。沿用账号时前端仍按原契约提交空账号字段。编辑试连使用修改权限，调用 `POST /api/dataconnection/data-source/{id}/test?version=当前版本`。更新请求同时提交版本，未改变连接时省略 `connection`。
- `connection.parameters` 是字符串键值对象，常用与自定义参数同时提交，例如 `{"ApplicationName":"OntoAxis","preferQueryMode":"simple"}`。编辑和编辑试连时省略该字段会沿用原参数，传入对象则整体替换，传 `{}` 清空。
- 后端分配 `oa_test_` 或 `oa_src_` 前缀的随机目录名，每实例最多同时执行两次接入。测试完成、连接验证失败或保存失败时尝试删除当次目录。Trino 与 PostgreSQL 无跨资源原子提交，进程中断或网络故障可能留下目录。清理前确认没有在途请求，核对应用记录、Trino 查询历史和清理告警。仅删除确认无引用的残留目录，保留默认目录及其他业务目录。
- 现有记录按负责人隔离，浏览在请求前后核对状态与归属。浏览结构只发出受控的 SHOW 元数据语句。单独请求样例时才会执行带行数限制的只读查询。模式与表按上一级实际结果校验，限制并发、响应大小、页数和超时，拒绝跨地址轮询。认证失败时检查账号密码和源库权限，目标受限时检查网络范围及端口。

## 试连日志排查

数据库试连返回 422 时，在后端应用日志搜索 `code=INVALID_DATABASE_TARGET`。默认级别即可看到 WARN，包含连接器、提交端口、默认端口、具体原因 `reason` 及排查提示 `hint`。此时尚未请求 Trino，`catalog` 是本次预分配的标识，无须清理。

本机开发在 `config/application.properties` 中设置 `ontoaxis.logging.masking-enabled=false` 后，可按同一 `catalog` 核对以下信息。部署环境默认隐藏地址、库名、账号和参数详情。所有环境都只记录是否提供密码。

- DEBUG 记录主机 `host`、端口 `port`、库名 `database`、账号 `username`、密码是否提供 `passwordProvided` 与参数数量。关闭字段脱敏时，MySQL 已填写则显示库名，留空时显示 `database=(实例级连接)`。
- TRACE 记录 DNS 结果总数和前五个 IP，所有解析结果都会校验。地址通过后，`selectedIp` 表示实际选定的内网地址。可信服务名交给 Trino 解析。通过驱动校验后可查看各个连接参数。
- WARN 的 `rejectedIp` 是触发拒绝的具体 IP。例如 `host=localhost port=3306 rejectedIp=127.0.0.1 reason=LOOPBACK_ADDRESS` 表示应用在试连前拦截了回环地址，尚未验证 MySQL 密码。该条 WARN 下方的 `BusinessException` 堆栈指向 `DatabaseTarget`。域名解析失败时还会显示 `UnknownHostException` 根因。
- 已发往 Trino 的请求根据 `stage` 与 `hint` 排查。协调器返回可识别的底层异常类型时，提示会区分域名解析、建立连接、认证、超时与 TLS 握手问题。

| reason | 检查项 |
| --- | --- |
| INVALID_HOST_FORMAT | 主机栏只填主机名或 IPv4，检查是否包含协议、端口、路径或连接参数 |
| PORT_NOT_ALLOWED | 对照连接器默认端口与部署批准的 `ontoaxis.trino.additional-ports` |
| PRIVATE_IPV4_DISABLED | 部署仅接受可信主机，核对 `ontoaxis.trino.trusted-hosts` 与 `ontoaxis.trino.allow-private-ipv4` |
| DNS_LOOKUP_FAILED | 从应用所在网络核对该主机名能否解析 |
| LOOPBACK_ADDRESS | 当前解析结果包含回环地址。容器中的 localhost 指向容器自身，检查数据库在 Trino 网络中的可达地址 |
| IPV6_ADDRESS、NON_PRIVATE_IPV4 | 非可信主机的全部解析结果都必须是内网 IPv4，检查是否混入 IPv6 或非内网地址 |

按 `catalog` 关联创建、模式读取、表和字段浏览及清理。若出现 `stage=DROP` 告警，按故障恢复步骤核对残留目录。远程来源按 `stage=resource` 或 `stage=token` 区分资源地址与授权服务，`httpStatus=0` 表示尚无可用响应状态。

[本机开发](../../README.md#开发日志)已开启系统包 TRACE 时，可直接按目录标识查看完整过程。使用部署默认 INFO 时，临时增加应用启动参数 `--logging.level.io.ontoaxis.dataconnection=DEBUG` 可查看策略分支、请求阶段和耗时。需要解析数量和分页大小时，单独设置 `--logging.level.io.ontoaxis.dataconnection.integration=TRACE`，复现后恢复。避免开启根日志或 HTTP 报文跟踪。

## 验证

- `DataSourceDiagnosticsTest` 验证目标拒绝分类、成功及异常级别、目录关联、远程地址限制、密钥错误和日志脱敏。

- `AccessManagementTest.resourceSources` 覆盖文件引用、改名、换绑、所有者隔离、版本、启停和未批准地址。`sources.spec.ts` 验证新增三类来源的表单、试连、保存与修改。
- `AccessManagementTest.remoteAuthorization` 验证授权加密、目标绑定、凭据轮换、失败回退和显式移除。
- `AccessManagementTest.dataSourceLifecycle` 验证入参、网络限制、既有目录、版本、启停和权限。通过测试进程环境注入 `ONTOAXIS_TEST_SOURCE_PASSWORD` 可启用 `probeBeforeRegistration`，在本机开发库验证动态创建、保存、查询、密码轮换、自定义参数与常用参数的混用、保留、修改及清空、错误目标回退、停用、重新启用和清理。
- `TrinoMetadataTest` 验证分页、各驱动的参数编码和校验、连接器地址、凭据隔离及失败清理。`ONTOAXIS_TEST_TRINO=true` 启用本机已配置目录的真实结构查询。
- `sources.spec.ts` 使用模拟接口覆盖创建向导、自定义参数、重试、切换类型、编辑、浏览、启停、只读和窄屏交互。另覆盖全屏详情、拉取、查询、同步失败后查看旧结构、重试和删除。
