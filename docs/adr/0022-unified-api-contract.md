# ADR-0022：统一资源路由、分页VO与响应

- 日期：2026-12-06
- 状态：用户确认；用户进一步明确外部code为整型状态码，取代本次初始字符串成功码方案。

Controller按资源单数声明类级前缀，列表使用/list及list方法；公共PageRequest维护默认1/20及范围。ResponseEntity保留HTTP状态与缓存头，响应体明确选择基础、对象、集合、分页四类型；基础只含整型code和字符串msg，数据响应增加data，分页data含items/total/page/pageSize。

当前成功code=200，错误code与真实HTTP状态一致。内部字符串业务码仍服务于异常和排查，不能作为外部状态码。CSRF、当前会话、安全过滤器与异常处理共同遵循包装，OAuth2重定向和退出表单不包装。前端platform统一校验/解包，OpenAPI和测试同步。开发阶段不保留旧URL与裸响应兼容层。

代价为同时更新接口消费者及快照；通过HTTP形状、分页边界、请求客户端及真实登录回归验收。详细规则见[API统一契约](../design/api-response.md)。

用户进一步确认Java实现采用只读继承：BaseResponse → DataResponse<T> → ListResponse<T>/PageResponse<T>，集中公共字段和默认值；PageData继续record，外部JSON契约不变。
