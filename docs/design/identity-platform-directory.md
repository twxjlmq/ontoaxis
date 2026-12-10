# Keycloak只读身份目录接入

用户已确认部门采用Realm Groups层级群组。候选和成员事实只从Keycloak实时读取，无本地目录兜底。

## 配置

将backend/config/application-identity-directory.properties.example的配置导入部署配置，使用独立机密注入目录client-id、client-secret以及root-group-id。不要复制网页登录client或secret，也不要把真实secret写入示例或git。

注册ID固定keycloak-directory，provider引用已有keycloak，grant为client_credentials；客户端需要启用Client authentication和Service accounts，关闭登录、直接用户密码和不使用的授权流程。issuer和token端点必须与既有可信keycloak provider一致，管理REST地址由issuer推导，不接受请求指定URL。部署网络仅允许管理员配置的Keycloak地址；允许既定内网部署，禁止HTTP重定向。生产使用HTTPS。

只读权限采用realm-management的view-users、query-users、query-groups；不要授予manage-users、manage-realm、realm-admin。具体Keycloak版本可用细粒度管理员权限进一步缩小读取范围，配置后逐项验证下述GET。经用户明确授权，本地已创建独立目录客户端及Departments根群组；真实secret仅保存在被Git忽略的.local/application-login.properties。未配置目录注册时应用仍能启动，目录调用返回503；缺root时用户查询仍可用，部门相关查询503。

## 外部接口与限制

Keycloak Admin REST读取GET /users、/users/count、/users/{id}、/users/{id}/groups、/groups/{id}、/groups/{id}/children。官方依据：[Admin REST参考](https://www.keycloak.org/docs-api/latest/rest-api/index.html)。目标版本应支持GroupRepresentation.parentId及children分页，缺少该能力时不可按路径猜测部门祖先。

用户每页最多100，最多10000页，搜索最多128字符；部门懒加载一次最多500个直接子节点，显式请求501用于检测溢出。成员群组最多20页，每页100。父链最多64层；后代展开最多1000节点并拒绝循环。根外部门与不存在的引用返回404，远端认证失败、网络/读取超时、协议不可用返回脱敏503；不可用不转为空结果。

每个公开目录操作共享嵌套继承的10秒预算，在下一次出站调用及后代迭代前检查。单次连接3秒、读取5秒，不自动重试，最多额外等待当前有界请求完成。调用方跨多个独立目录操作还应设置整个业务请求的总预算。用户直接群组仅取根内成员，不加入祖先；后代范围仅由显式展开接口产生。

/api/system/identity-platform/user/list和/department/list调用管理Service，受角色管理权限保护，响应no-store。出站接口自身不附加管理权限，供普通业务范围解析使用。独立IdentityPlatformConfiguration可被测试替换目录Bean；注册和授权client service均延迟创建，不依赖网页登录的authorized-client存储。

## 验证与运维

在测试环境以专用client逐项验证用户检索、总数、停用用户、部门根、直接子部门、根外拒绝、直接成员和后代范围。撤销读取权限应503且不泄漏Keycloak响应体；无配置不影响应用启动。部署时日志只记录固定失败分类或HTTP状态，不记录令牌、密钥、完整URI或响应体。

自动化契约测试使用本地HTTP Keycloak fixture，未连接真实Keycloak，不能替代部署client权限验收。

## Keycloak 26.8.2 部署补充

独立Admin REST客户端必须分配内置 `kc-admin-api` client scope（本地配置为默认scope），否则即使角色正确也会返回401。关闭Full scope allowed，并显式配置上述三个只读角色的client sysRole scope mapping。此scope用于管理API令牌受众与用途校验，不新增用户/群组写权限。依据：[26.8.2官方升级说明](https://www.keycloak.org/docs/26.8.2/upgrading/)。

本地配置追加在现有自动导入的.local/application-login.properties中；重启后端即可绑定keycloak-directory注册和部门根。Departments初始为空，实际部门层级及用户归属由管理员在Keycloak维护，本系统不自动给测试账号分配部门。
