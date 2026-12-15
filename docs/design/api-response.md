# API路由、分页与统一响应

## 资源与动作

Controller按资源划分，在类上声明@RequestMapping公共前缀，方法使用相对路径及明确动作名。角色示例：类前缀/api/system/sysRole，GET /list对应list，POST /create、/{roleId}/update、/{roleId}/delete分别对应create/update/delete。只读接口使用GET；写入仍使用POST，不以方法名自动推导业务权限。

角色权限前缀/api/system/sysRole/{roleId}/permission，成员前缀/api/system/sysRole/{roleId}/member。目录读取为/api/system/permission/list、/api/system/identity/list、/api/access/current-permission/list。菜单、入口、导航分别为/api/system/menu、/api/system/entry、/api/system/navigation，集合读取为/list。各资源有自己的控制器，不将目录查询重新聚合进菜单管理。

会话/current和CSRF仍分别在/api/session/current、/api/session/csrf，类级前缀同为/api/session；OIDC登录回调、顶层重定向、退出表单及静态资源不是普通JSON业务接口，不套业务数据响应。

## JSON 请求类型

应用使用 Spring Boot 的 Jackson 配置校验 JSON 标量类型。整数参数、排序和版本字段使用 JSON 整数，开关使用 JSON 布尔值。请求中的小数不能截断为整数，带引号的数字或布尔值不能替代对应类型。类型不匹配返回 HTTP 400。路径和查询参数仍按 Spring MVC 参数绑定规则处理。

## 分页请求

platform.web.PageRequest统一分页VO，由@Valid @ModelAttribute绑定page/pageSize；默认页码1、每页20，范围page=1..100000、pageSize=1..100。Controller不再重复声明默认值。Service对直接调用仍校验边界，并复用同一最大页码/条数常量，不因控制器校验而放宽其他入口。

搜索条件如q仍由相应资源维护；不要将所有模块筛选字段塞入公共分页对象。OpenAPI通过可复用Page/PageSize查询参数声明同一默认值与边界。

## 四种响应

code必须是整型HTTP状态码，msg为公开字符串。当前成功HTTP200且code=200，失败code与真实HTTP400/401/403/404/405/409/500/503等一致；禁止用OK作为code，禁止将错误伪装成HTTP200。内部BusinessException字符串错误码仅用于服务规则、异常与排查日志，不混入外部状态码。

| Java类型 | JSON字段 | 用途 |
|---|---|---|
| BaseResponse | code、msg | 无数据命令及错误 |
| DataResponse<T> | code、msg、data | 单对象 |
| ListResponse<T> | code、msg、data（数组） | 非分页列表 |
| PageResponse<T> | code、msg、data（分页对象） | 分页结果 |

基础响应示例：{"code":200,"msg":"成功"}。删除使用此响应，不再增加success字段。

对象响应示例：{"code":200,"msg":"成功","data":{"id":"示例"}}。

列表响应示例：{"code":200,"msg":"成功","data":[]}。

分页响应示例：{"code":200,"msg":"成功","data":{"items":[],"total":0,"page":1,"pageSize":20}}。

错误示例：HTTP403，{"code":403,"msg":"当前请求未获授权或安全校验未通过。"}。错误不含data、SQL、完整异常或身份令牌。四种响应使用只读普通类继承：BaseResponse集中维护code/msg及默认值；DataResponse<T>继承BaseResponse并定义一次data；ListResponse<T>继承DataResponse<List<T>>，PageResponse<T>继承DataResponse<PageData<T>>。PageData仍为record。具体类型由Controller显式声明，不依靠全局自动包装猜测返回值。普通成功接口直接返回四种响应对象；动态状态、下载、重定向及特殊头才使用ResponseEntity，不能用自定义JSON包装替代HTTP语义。会话、访问控制和管理API的no-store由app按路径装配Spring MVC 的 WebContentInterceptor统一设置，安全过滤链提前返回仍由安全链设置；Controller不重复维护缓存头。

## 错误与前端

认证失败、CSRF拒绝、准入失效通过安全过滤器返回code/msg；业务校验、约束冲突、存储失败和MVC异常通过ApiExceptionHandler返回BaseResponse。未知异常固定500安全提示，不回显内部细节。原业务字符串码保留在DEBUG等排查日志，授权判定不依赖外部msg。

前端platform的requestJson只在统一出口校验整数code、字符串msg及code与成功HTTP状态一致，再解包data；BaseResponse解包为undefined。页面仍处理本功能数据，不重复解析包装，不接受旧裸对象响应。HTTP401/403事件及错误隔离保持，CSRF也通过相同data解包流程。

OpenAPI同步声明响应包装并重新生成contract。当前首次发布前不保留旧URL或裸响应兼容层；后续稳定发布的变更需按兼容策略管理。公开HTTP响应是平台契约，不能在每个模块随意重新定义分页与状态码。

## Java继承与默认值

```text
BaseResponse
└── DataResponse<T>
    ├── ListResponse<T> extends DataResponse<List<T>>
    └── PageResponse<T> extends DataResponse<PageData<T>>
```

BaseResponse无参构造器统一初始化200/成功；子类的成功构造器经super调用该路径，不重复设置默认状态。明确状态的构造器保留code/msg参数并交给父类初始化。公共字段private final，只提供final getCode/getMsg/getData，不提供setter，子类不覆盖公共序列化属性。

ListResponse固定输入列表快照；PageData继续固定分页列表。DataResponse仅保证数据引用只读，任意T的深度不可变性由业务数据对象自身保证。普通getter按Jackson属性名输出code/msg/data，线上的整型状态、JSON字段与分页结构保持不变；Java内部读取改用getter，不保留record访问器别名。

框架异常由 ResponseEntityExceptionHandler 处理。应用沿用框架确定的 HTTP 状态和响应头，例如 405 的 Allow，只将响应体转换成 BaseResponse 并使用安全提示。业务、权限和存储异常继续使用应用的映射。
