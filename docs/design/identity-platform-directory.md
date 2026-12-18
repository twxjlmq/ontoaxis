# Keycloak只读身份目录接入

Keycloak 是用户、部门和部门成员关系的权威来源。当前受信任 Realm 的所有顶级群组和下级群组都作为部门，按需实时读取。旧的 `ontoaxis.identity-directory.root-group-id` 已移除，升级时可删除该项。部署前应复核原来只覆盖部分群组的部门数据权限。

## 配置

将 backend/config/application-identity-directory.properties.example 的配置导入部署配置，使用独立机密注入目录 client-id 和 client-secret。不要复制网页登录 client 或 secret，也不要把真实 secret 写入示例或 git。

注册ID固定keycloak-directory，provider引用已有keycloak，grant为client_credentials；客户端需要启用Client authentication和Service accounts，关闭登录、直接用户密码和不使用的授权流程。issuer和token端点必须与既有可信keycloak provider一致，管理REST地址由issuer推导，不接受请求指定URL。部署网络仅允许管理员配置的Keycloak地址；允许既定内网部署，禁止HTTP重定向。生产使用HTTPS。

只读客户端使用 realm-management 的 view-users、query-users、query-groups，禁止授予 manage-users、manage-realm、realm-admin。确保该客户端可以读取整个目标 Realm 的用户和群组。未配置目录注册时应用仍可启动，实时目录接口返回 503。

## 外部接口与限制

Keycloak Admin REST 读取 GET /users、/users/count、/users/{id}、/users/{id}/groups、/groups、/groups/{id}、/groups/{id}/children 和 /groups/{id}/members。详见 [Admin REST 参考](https://www.keycloak.org/docs-api/latest/rest-api/index.html)。部门按 parentId 组织，顶层请求关闭层级填充，展开节点只取其直接子群组。优先读取 subGroupCount，未提供时探测一个子节点。

用户每页最多100，最多10000页，搜索最多128字符。部门同层最多500个节点，显式请求501用于检测溢出。用户所属群组最多20页，每页100。后代展开最多1000节点并拒绝循环。不存在的引用返回404，远端认证失败、网络或读取超时、协议不可用返回脱敏503。超限或上游失败须明确报错。

数据权限按选定部门逐个调用 `findDepartmentMemberIds`，只读该群组的直属成员，每批 100 人。单部门最多检查 1000 条原始记录，满页后继续读取以确认结束。只接受启用的普通用户，跳过停用用户和服务账号。成员状态未知、标识异常、中途失败或超限均中止，不返回部分授权。成员候选列表的下级展开不用于数据授权。

隔离 Keycloak 26.8.2 实测，群组成员摘要和详细响应都可能缺少服务账号关联字段。仅在自动展开部门授权时，排除带 serviceAccountClientId 的主体及登录名以 service-account- 开头的主体。该前缀只用于排除，授权仍使用稳定 ID。普通用户使用此前缀也会被排除在部门自动展开之外，仍可按 ID 明确指定。如果服务账号被改名且目录省略关联字段，仅靠该响应无法识别，部署时应保持默认服务账号命名或在目录侧隔离。

每个公开目录操作共享嵌套继承的10秒预算，在下一次出站调用及后代迭代前检查。单次连接3秒、读取5秒，不自动重试，最多额外等待当前有界请求完成。用户直接群组取所有直接归属，不加入祖先。后代范围仅由显式展开接口产生。

### 角色配置

- 成员管理权限保护 `/api/system/identity-platform/member/user/list` 和 `/member/department/list`。用户候选按关键词全域搜索，或按 departmentId 浏览所选部门及其全部下级部门的成员。两个条件互斥，使用 page、pageSize 翻页，返回 issuer、users 和 hasMore。选部门只筛选用户，分配对象是勾选的一名或多名用户。
- 叶子部门直接分页。选择上级部门时，按层级顺序读取各群组成员，每批 100 人，按 Keycloak 用户 ID 去重后分页，多取一人判断是否还有下一页。单次查询最多读取 10000 批，沿用部门展开上限和总时间预算。
- 原 `/api/system/identity/list` 保持分页格式，改为实时查询 Keycloak。数据范围候选继续使用 `/api/system/identity-platform/user/list` 和 `/department/list`，要求角色授权权限。所有响应禁止 HTTP 缓存。
- `/api/system/role/{roleId}/member/assign` 接收 `issuer` 和 `subjects`（1 到 100 人）。单人分配也使用数组。用户无需预先登录。搜索、浏览部门不写入本地账号。
- 分配前在事务外核对签发者，按用户 ID 去重并逐一核验启用状态，整批共用 10 秒目录核验时间预算。事务内锁定角色，复核版本和状态，仅将新增成员计入角色 1000 人上限。展示缓存和成员关联一并保存，任一用户核验或写入失败则整批不生效。
- 已有成员和指定范围回显时按稳定 ID 读取最新名称。目录暂不可用或超过请求时间预算时，使用已有展示缓存，仍允许撤销。指定范围内已失效的用户和部门保留内部标识以供清理，下拉框展示缓存的名称或部门路径并标注“已失效”。缓存不能用于新增授权或扩大数据范围。

## 验证与运维

在测试环境以专用client逐项验证用户检索、总数、停用用户、多个顶级群组、直接子部门、直接成员和后代范围。撤销读取权限应503且不泄漏Keycloak响应体。部署时日志只记录固定失败分类或HTTP状态，不记录令牌、密钥、完整URI或响应体。

自动化契约测试使用本地 HTTP 模拟服务。真实目录只读验证与隔离数据库写入测试见[角色成员与部门目录复查](../reviews/2026-12-15-role-member-directory.md)。

### 应用接入管理需要的额外权限

仅在使用应用接入管理时为独立目录客户端增加相关客户端的查看权限。可使用 `realm-management` 的 `view-clients` 或等效的细粒度授权，同时配置服务账号的角色和作用域映射。业务机器客户端无需目录管理权限。登记时按 Client ID [分页搜索客户端](https://github.com/keycloak/keycloak/blob/26.8.2/services/src/main/java/org/keycloak/services/resources/admin/ClientsResource.java#L119-L156)，只展示符合接入条件且尚未登记的客户端标识，排除登录客户端与目录客户端。过滤后当前页可能为空，可继续加载下一页。保存时目录重新读取精确匹配的 Client ID，再以返回的客户端 UUID 调用[服务账号只读接口](https://www.keycloak.org/docs-api/26.8.2/rest-api/index.html)。[Keycloak 26.8.2 的实现](https://github.com/keycloak/keycloak/blob/26.8.2/services/src/main/java/org/keycloak/services/resources/admin/ClientResource.java#L488-L499)通过客户端查找专属服务账号。核验启用状态及稳定用户 ID，响应若包含 `serviceAccountClientId` 则必须匹配。接入步骤见[外部访问凭据](foundation-identity.md#外部访问凭据)。

## Keycloak 26.8.2 部署补充

独立Admin REST客户端必须分配内置 `kc-admin-api` client scope（本地配置为默认scope），否则即使角色正确也会返回401。关闭Full scope allowed，并显式配置所需只读角色的 client scope mapping。此scope用于管理API令牌受众与用途校验，不新增用户/群组写权限。依据：[26.8.2官方升级说明](https://www.keycloak.org/docs/26.8.2/upgrading/)。

本地配置追加在自动导入的 config/application.properties 中，重启后端即可绑定 keycloak-directory 注册。此后的部门层级及人员归属变化由管理员在 Keycloak 维护，重新查询即可看到变化。
