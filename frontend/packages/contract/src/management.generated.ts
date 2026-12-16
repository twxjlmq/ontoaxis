/**
 * Generated from Controller OpenAPI by openapi-typescript.
 * Do not edit directly; run pnpm generate:contract.
 */

export interface paths {
    "/api/access/current-permission/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询当前会话实时有效的权限编码。 */
        get: operations["currentPermissionList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 登记机器应用。 */
        post: operations["machineApplicationCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询机器应用。 */
        get: operations["machineApplicationList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/owners": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 从身份平台查询负责人。 */
        get: operations["machineApplicationOwners"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/roles": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取机器应用可用角色和范围。 */
        get: operations["machineApplicationRoles"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/{id}/disable": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 停用机器应用。 */
        post: operations["machineApplicationDisable"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/{id}/enable": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 启用机器应用。 */
        post: operations["machineApplicationEnable"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/{id}/invalidate": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 使已签发的机器令牌失效。 */
        post: operations["machineApplicationInvalidate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/machine-application/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 编辑机器应用。 */
        post: operations["machineApplicationUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/personal-token/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建个人令牌，明文仅返回一次。 */
        post: operations["personalTokenCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/personal-token/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询个人令牌。 */
        get: operations["personalTokenList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/personal-token/scopes": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取本人可申请的访问范围。 */
        get: operations["personalTokenScopes"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/personal-token/{id}/revoke": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 撤销本人的个人令牌。 */
        post: operations["personalTokenRevoke"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/access/personal-token/{id}/rotate": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 轮换本人的个人令牌。 */
        post: operations["personalTokenRotate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/integration/dictionary/{id}/options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取当前字典的启用选项。 */
        get: operations["integrationDictionaryOptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/integration/operation-type/options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取启用的操作类型。 */
        get: operations["integrationOperationTypeOptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/audit/login/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看登录日志 */
        get: operations["loginLogList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/audit/operation/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看操作日志 */
        get: operations["operationLogList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/audit/security/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看安全审计 */
        get: operations["securityLogList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/authorization-menu/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取授权菜单。 @return 不缓存的完整目录 */
        get: operations["menuAuthorizationList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/dictionary/children": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 按根编码或上级标识分页查询可选下级 */
        get: operations["dictionaryChildren"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/dictionary/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新增字典节点 */
        post: operations["dictionaryCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/dictionary/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页查询字典 */
        get: operations["dictionaryList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/dictionary/tree": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 按根编码获取启用的字典树 */
        get: operations["dictionaryTree"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/dictionary/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除字典 */
        post: operations["dictionaryDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/dictionary/{id}/options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询当前启用的字典项 */
        get: operations["dictionaryOptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/dictionary/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 更新字典节点 */
        post: operations["dictionaryUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/department/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 加载顶级群组或父节点直接子部门。 */
        get: operations["identityPlatformDepartments"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/directory/access": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 暂停或恢复用户的本枢访问 */
        post: operations["directoryAccess"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/directory/department/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 加载用户目录部门树 */
        get: operations["directoryDepartments"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/directory/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看用户和角色来源 */
        get: operations["directoryDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/directory/user/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 搜索用户或按部门及其下级浏览 */
        get: operations["directoryUsers"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/member/department/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 加载角色成员筛选部门。 */
        get: operations["roleMemberDepartments"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/member/user/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 搜索身份平台用户或浏览部门及其全部下级成员。 */
        get: operations["roleMemberCandidates"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity-platform/user/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询用户候选。 */
        get: operations["identityPlatformUsers"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/identity/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 执行身份目录查询用例。 */
        get: operations["identityDirectoryList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/menu/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建菜单。 */
        post: operations["menuCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/menu/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询菜单列表。 */
        get: operations["menuList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/menu/permission-options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取菜单配置所需的后端权限候选。 */
        get: operations["menuPermissionOptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/menu/type-options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询菜单类型选项 */
        get: operations["menuTypeOptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/menu/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除菜单。 */
        post: operations["menuDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/menu/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改菜单。 */
        post: operations["menuUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/navigation/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取当前会话可见导航。 */
        get: operations["navigationList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/notification/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页读取本人的站内消息 */
        get: operations["listNotifications"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/notification/preferences": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取本人站内消息偏好 */
        get: operations["notificationPreferences"];
        put?: never;
        /** 更新本人站内消息偏好 */
        post: operations["saveNotificationPreferences"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/notification/read-all": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 将本人可见消息全部标为已读 */
        post: operations["readAllNotifications"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/notification/unread-count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询本人未读消息数量 */
        get: operations["countUnreadNotifications"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/notification/{id}/read": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 打开本人消息并标为已读 */
        post: operations["readNotification"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/operation-type/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新增操作类型。 */
        post: operations["operationTypeCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/operation-type/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取操作类型分页。 */
        get: operations["operationTypeList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/operation-type/options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取菜单编辑所需全部类型候选。 */
        get: operations["operationTypeOptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/operation-type/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除无引用的非内置类型。 */
        post: operations["operationTypeDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/operation-type/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改操作类型。 */
        post: operations["operationTypeUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/parameter/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看已声明的系统参数 */
        get: operations["parameterList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/parameter/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 保存系统参数 */
        post: operations["parameterUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/permission/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 执行权限目录查询用例。 */
        get: operations["permissionList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/profile": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取本人资料与偏好 */
        get: operations["currentProfile"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/profile/time-zone": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 保存本人时区 */
        post: operations["saveProfileTimeZone"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 执行角色创建用例。 */
        post: operations["roleCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 执行角色分页查询用例。 */
        get: operations["roleList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/data-scope": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询角色数据范围。 */
        get: operations["roleDataScopeGet"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/data-scope/save": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 保存角色数据范围。 */
        post: operations["roleDataScopeSave"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 执行角色删除用例。 */
        post: operations["roleDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/group/bind": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 绑定角色群组 */
        post: operations["roleGroupBind"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/group/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取角色群组 */
        get: operations["roleGroupList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/group/{id}/unbind": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 解绑角色群组 */
        post: operations["roleGroupUnbind"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/member/assign": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 核验所选用户并一次性分配角色，任一用户失败时整批不生效。 */
        post: operations["roleMemberAssign"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/member/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 执行成员清单查询用例。 */
        get: operations["roleMemberList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/member/revoke": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 撤销指定角色成员，保护最后一名管理员。 */
        post: operations["roleMemberRevoke"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/permission/change": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 原子提交授权差量。 */
        post: operations["rolePermissionChange"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/permission/grant": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 增量新增角色权限。 */
        post: operations["rolePermissionGrant"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/permission/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询目标角色已配置的权限。 */
        get: operations["rolePermissionList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/permission/replace": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 执行角色权限替换用例。 */
        post: operations["rolePermissionReplace"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/permission/revoke": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 增量撤销角色权限。 */
        post: operations["rolePermissionRevoke"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/role/{roleId}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 执行角色更新用例。 */
        post: operations["roleUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
}
export type webhooks = Record<string, never>;
export interface components {
    schemas: {
        /** @description 分配角色成员，subjects 和旧版 subject 必须且只能提供一个。 */
        AssignRoleMembersVO: {
            /** @description 所选用户的可信签发者 */
            issuer: string;
            /**
             * @deprecated
             * @description 兼容旧版单人请求
             */
            subject?: string;
            /** @description 所选用户的稳定主体标识 */
            subjects?: string[];
        };
        /** @description 审计摘要 */
        AuditEntryVO: {
            /** @description 操作者显示名称 */
            actor: string;
            /** @description 操作者身份来源 */
            actorIssuer?: string | null;
            /** @description 操作者主体 */
            actorSubject?: string | null;
            /** @description 审计记录标识 */
            id: string;
            /**
             * Format: date-time
             * @description 发生时间
             */
            occurredAt: string;
            /** @description 操作编码 */
            operation: string;
            /** @description 资源标识 */
            resourceId: string;
            /** @description 变更资源名称或群组路径 */
            resourceName?: string | null;
            /** @description 资源类型 */
            resourceType: string;
            /** @description 受影响的用户 */
            target?: string | null;
        };
        /** @description 角色授权目录中的菜单及其已注册操作权限，不表示当前用户的过滤导航。 */
        AuthorizationMenuVO: {
            /** @description 页面读取权限，目录为空 */
            accessPermissionCode: string | null;
            /** @description 已注册入口 */
            entryCode: string | null;
            /** @description 图标 */
            icon: string;
            /** @description 菜单标识 */
            id: string;
            /** @description 目录或页面 */
            menuType: components["schemas"]["MenuType"];
            /** @description 显示名称 */
            name: string;
            /** @description 当前菜单操作绑定 */
            operations: components["schemas"]["MenuOperationBindingDTO"][];
            /** @description 父节点 */
            parentId: string | null;
            /** @description 入口依赖的同一组功能权限，目录为空 */
            requiredPermissions: string[];
            /** @description 站内绝对路由，目录或待重配旧页面为空 */
            routePath: string | null;
        };
        /** @description 基础响应，统一状态码与公开提示 */
        BaseResponse: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 绑定群组 */
        BindGroupVO: {
            /** @description 群组标识 */
            groupId: string;
        };
        /** @description 创建角色请求。 */
        CreateRoleVO: {
            /**
             * @description 可选稳定编码，缺省或空白时自动生成
             * @example dataset_editor
             */
            code?: string | null;
            /** @description 初始启用状态 */
            enabled: boolean;
            /** @description 角色显示名称 */
            name: string;
        };
        /** @description 创建个人令牌 */
        CreateTokenVO: {
            /**
             * Format: int32
             * @description 有效天数，默认 7 天，最多 30 天
             */
            days?: number | null;
            /** @description 名称 */
            name: string;
            /** @description 允许访问的功能编码 */
            scopes: string[];
        };
        /** @description 外部访问范围 */
        CredentialScopeVO: {
            /** @description 权限编码 */
            code: string;
            /** @description 范围名称 */
            name: string;
        };
        /** @description 访问凭据的安全元数据 */
        CredentialVO: {
            /** @description Keycloak 机密客户端标识，个人令牌为空 */
            clientId?: string | null;
            /**
             * Format: date-time
             * @description 个人令牌到期时刻，机器 JWT 由签发者限定
             */
            expiresAt?: string | null;
            /** @description 凭据标识 */
            id: string;
            /**
             * Format: date-time
             * @description 最后一次通过身份及授权校验的时刻
             */
            lastUsedAt?: string | null;
            /** @description 凭据或应用名称 */
            name: string;
            /** @description 登记时的负责人显示名 */
            ownerName: string;
            /** @description 个人所有者或应用负责人主体 */
            ownerSubject: string;
            /** @description 应用用途，个人令牌为空 */
            purpose?: string | null;
            /**
             * Format: date-time
             * @description 个人令牌撤销或应用停用时间，生效时为空
             */
            revokedAt?: string | null;
            /** @description 普通业务角色稳定标识，个人令牌为空 */
            roleId?: string | null;
            /** @description 允许访问的功能编码集合 */
            scopes: string[];
            /**
             * Format: date-time
             * @description 生效时刻，早于此时签发的机器令牌被拒绝
             */
            validAfter: string;
            /**
             * Format: int64
             * @description 管理变更版本
             */
            version: number;
        };
        /** @description 凭据的版本前置条件 */
        CredentialVersionVO: {
            /**
             * Format: int64
             * @description 待操作的版本
             */
            version: number;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseDictionaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DictionaryVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseDirectoryDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DirectoryDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseIssuedTokenVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["IssuedTokenVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseLong: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /**
             * Format: int64
             * @description 响应数据
             */
            data: number;
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseMenuVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["MenuVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseNotificationPreferencesVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["NotificationPreferencesVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseNotificationVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["NotificationVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseOperationTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["OperationTypeVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseProfileVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ProfileVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseRoleDataScopeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["RoleDataScopeVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseRoleMemberCandidatesVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["RoleMemberCandidatesVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseRoleVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["RoleVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseSystemParameterVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SystemParameterVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 可选字典树节点 */
        DictionaryTreeVO: {
            /** @description 直接下级 */
            children: components["schemas"]["DictionaryTreeVO"][];
            /** @description 编码 */
            code: string;
            /** @description 标识 */
            id: string;
            /** @description 名称 */
            name: string;
        };
        /** @description 字典管理定义 */
        DictionaryVO: {
            /** @description 稳定字典编码 */
            code: string;
            /** @description 是否启用 */
            enabled: boolean;
            /** @description 管理列表是否有下级 */
            hasChildren?: boolean | null;
            /** @description 字典标识 */
            id: string;
            /** @description 字典名称 */
            name: string;
            /** @description 上级标识，根节点为空 */
            parentId?: string | null;
            /** @description 备注 */
            remark?: string | null;
            /**
             * Format: int32
             * @description 显示顺序
             */
            sortOrder: number;
        };
        /** @description 调整本地访问状态 */
        DirectoryAccessVO: {
            /** @description 用户标识 */
            subject: string;
            /** @description 暂停访问 */
            suspended: boolean;
            /**
             * Format: int64
             * @description 访问状态版本
             */
            version: number;
        };
        /** @description 当前身份域的部门只读快照。 */
        DirectoryDepartment: {
            /** @description 是否存在直接子部门 */
            hasChildren: boolean;
            /** @description 稳定群组ID */
            id: string;
            /** @description 部门名称 */
            name: string;
            /** @description 直接父部门，根为空 */
            parentId: string | null;
            /** @description 展示路径 */
            path: string;
        };
        /** @description 身份详情 */
        DirectoryDetailVO: {
            /** @description 直属群组 */
            departments: components["schemas"]["DirectoryDepartment"][];
            /** @description 有效授予来源 */
            grants: components["schemas"]["DirectoryGrantVO"][];
            /** @description 签发者 */
            issuer: string;
            /** @description 已暂停本地访问 */
            suspended: boolean;
            /** @description 实时身份 */
            user: components["schemas"]["DirectoryUser"];
            /**
             * Format: int64
             * @description 本地访问版本
             */
            version: number;
        };
        /** @description 角色授予来源 */
        DirectoryGrantVO: {
            /** @description 直接分配 */
            direct: boolean;
            /** @description 来源群组标识 */
            groupId?: string | null;
            /** @description 角色名称 */
            name: string;
        };
        /** @description 身份平台用户只读快照。 */
        DirectoryUser: {
            /** @description 展示名 */
            displayName: string;
            /** @description 当前启用状态 */
            enabled: boolean;
            /** @description 稳定用户ID */
            id: string;
            /** @description 登录名 */
            username: string;
        };
        /** @description 启用机器应用 */
        EnableMachineVO: {
            /** @description 客户端标识 */
            clientId: string;
            /**
             * Format: int64
             * @description 当前版本
             */
            version: number;
        };
        /** @description 提供已验证身份的最小目录投影，不保存凭据。 */
        IdentityVO: {
            /** @description 身份平台的姓名或昵称，缺失时为空字符串 */
            displayName: string;
            /** @description 可信身份签发者 */
            issuer: string;
            /** @description 签发者内稳定的主体标识 */
            subject: string;
            /** @description 身份平台的登录用户名 */
            username: string;
        };
        /** @description 外部只读选项 */
        IntegrationOptionVO: {
            /** @description 编码 */
            code: string;
            /** @description 名称 */
            name: string;
        };
        /** @description 仅创建或轮换时返回一次的令牌 */
        IssuedTokenVO: {
            /** @description 令牌原文，请立即保管 */
            token: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseAuthorizationMenuVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["AuthorizationMenuVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseCredentialScopeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["CredentialScopeVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseDictionaryTreeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DictionaryTreeVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseDictionaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DictionaryVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseDirectoryDepartment: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DirectoryDepartment"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseIdentityVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["IdentityVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseIntegrationOptionVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["IntegrationOptionVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseMachineRoleVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["MachineRoleVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseMenuVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["MenuVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseNavigationItemDTO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["NavigationItemDTO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseOperationTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["OperationTypeVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponsePermissionDefinition: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PermissionDefinition"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseRoleGroupVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["RoleGroupVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseString: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: string[];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseSystemParameterVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SystemParameterVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseValueLabelDescriptionVOString: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ValueLabelDescriptionVOString"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 机器应用配置 */
        MachineApplicationVO: {
            /** @description 独立的 Keycloak client ID */
            clientId: string;
            /** @description 应用名称 */
            name: string;
            /** @description 负责人主体标识 */
            ownerSubject: string;
            /** @description 应用用途 */
            purpose: string;
            /** @description 普通业务角色 */
            roleId: string;
            /** @description 允许访问的功能编码 */
            scopes: string[];
            /**
             * Format: int64
             * @description 编辑时必须提交原版本
             */
            version?: number | null;
        };
        /** @description 机器应用角色候选 */
        MachineRoleVO: {
            /** @description 角色标识 */
            id: string;
            /** @description 角色名称 */
            name: string;
            /** @description 允许范围 */
            scopes: components["schemas"]["CredentialScopeVO"][];
        };
        /** @description 表示菜单配置中的操作语义与实际后端能力绑定，不重写服务端授权规则。 */
        MenuOperationBindingDTO: {
            /** @description 当前菜单操作状态 */
            enabled: boolean;
            /** @description 操作展示名称 */
            name: string;
            /** @description 服务端解析的语义编码 */
            operationCode: string;
            /** @description 类型稳定标识 */
            operationTypeId: string;
            /** @description 后端实际能力 */
            permissionCode: string;
            /**
             * Format: int32
             * @description 同级排序值
             */
            sortOrder: number;
        };
        /** @description 提交菜单中的操作类型与功能权限绑定，操作语义编码由服务端解析。 */
        MenuOperationVO: {
            /** @description 菜单操作状态 */
            enabled: boolean;
            /** @description 菜单中操作名称 */
            name: string;
            /** @description 类型ID */
            operationTypeId: string;
            /** @description 已实现后端能力 */
            permissionCode: string;
            /**
             * Format: int32
             * @description 同级排序值
             */
            sortOrder: number;
        };
        /**
         * @description 导航菜单类型：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮在页面operations中配置
         * @enum {string}
         */
        MenuType: "APPLICATION" | "DIRECTORY" | "PAGE";
        /** @description 菜单展示配置。 */
        MenuVO: {
            /** @description 页面读取权限，目录为空 */
            accessPermissionCode: string | null;
            /** @description 是否显示导航，不作为授权开关 */
            enabled: boolean;
            /** @description 已废弃的保留入口编码，不作为路由或授权来源 */
            entryCode: string | null;
            /** @description 受支持的图标编码 */
            icon: string;
            /** @description 菜单稳定标识 */
            id: string;
            /** @description 菜单明确类型：应用、目录或页面 */
            menuType: components["schemas"]["MenuType"];
            /** @description 显示名称 */
            name: string;
            /** @description 当前菜单操作绑定 */
            operations: components["schemas"]["MenuOperationBindingDTO"][];
            /** @description 父目录标识，根节点为空 */
            parentId: string | null;
            /** @description 站内绝对路由，目录或待重配旧页面为空 */
            routePath: string | null;
            /**
             * Format: int32
             * @description 同级排序值
             */
            sortOrder: number;
        };
        /** @description 表示执行层所需的只读导航配置投影。 */
        NavigationItemDTO: {
            /** @description 页面读取权限，目录为空 */
            accessPermissionCode: string | null;
            /** @description 导航启用状态 */
            enabled: boolean;
            /** @description 受控入口编码，目录为空 */
            entryCode: string | null;
            /** @description 图标 */
            icon: string;
            /** @description 稳定菜单标识 */
            id: string;
            /** @description 目录或页面 */
            menuType: components["schemas"]["MenuType"];
            /** @description 展示名称 */
            name: string;
            /** @description 当前菜单操作绑定 */
            operations: components["schemas"]["MenuOperationBindingDTO"][];
            /** @description 父目录，根为空 */
            parentId: string | null;
            /** @description 站内绝对路由，目录或待重配旧页面为空 */
            routePath: string | null;
            /**
             * Format: int32
             * @description 同级排序值
             */
            sortOrder: number;
        };
        /** @description 站内消息接收偏好 */
        NotificationPreferencesVO: {
            /** @description 接收角色变动提醒 */
            roles: boolean;
            /** @description 接收个人令牌变动提醒 */
            tokens: boolean;
        };
        /** @description 本人可见的站内消息 */
        NotificationVO: {
            /** @description 消息正文，仅打开时返回 */
            content?: string | null;
            /** @description 消息标识 */
            id: string;
            /** @description 是否为本人的个人令牌消息 */
            personalToken: boolean;
            /** @description 是否已读 */
            read: boolean;
            /**
             * Format: date-time
             * @description 投递时间
             */
            sentAt: string;
            /** @description 消息标题 */
            title: string;
        };
        /** @description 提供统一操作类型目录的不可变配置快照。 */
        OperationTypeVO: {
            /** @description 内置类型不可删除 */
            builtin: boolean;
            /** @description 不可变语义编码 */
            code: string;
            /** @description 非空说明，可为空字符串 */
            description: string;
            /** @description 是否允许新增引用 */
            enabled: boolean;
            /** @description 稳定类型标识 */
            id: string;
            /** @description 展示名称 */
            name: string;
            /**
             * Format: int32
             * @description 排序值
             */
            sortOrder: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataAuditEntryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["AuditEntryVO"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataCredentialVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["CredentialVO"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataDictionaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["DictionaryVO"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataDirectoryUser: {
            /** @description 当前页数据 */
            items: components["schemas"]["DirectoryUser"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataIdentityVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["IdentityVO"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataNotificationVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["NotificationVO"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataOperationTypeVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["OperationTypeVO"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataRoleVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["RoleVO"][];
            /**
             * Format: int32
             * @description 页码，从1开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /**
             * Format: int64
             * @description 匹配总数
             */
            total: number;
        };
        /** @description 包含分页数据的响应 */
        PageResponseAuditEntryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataAuditEntryVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseCredentialVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataCredentialVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseDictionaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataDictionaryVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseDirectoryUser: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataDirectoryUser"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseIdentityVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataIdentityVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseNotificationVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataNotificationVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseOperationTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataOperationTypeVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseRoleVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataRoleVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 声明模块拥有的稳定功能权限元数据，不接受管理页面创建任意权限。 */
        PermissionDefinition: {
            /** @description 三段式功能权限编码 */
            code: string;
            /** @description 业务模块标识 */
            module: string;
            /** @description 中文显示名称 */
            name: string;
        };
        /** @description 个人资料与偏好 */
        ProfileVO: {
            /** @description 身份来源 */
            issuer: string;
            /** @description 稳定身份标识 */
            subject: string;
            /** @description 当前时区，空字符串跟随设备 */
            timeZone: string;
        };
        /** @description 角色权限修改请求。 */
        ReplaceRolePermissionsVO: {
            /** @description 完整替换的已注册权限集合 */
            permissionCodes: string[];
            /**
             * Format: int64
             * @description 客户端读取的角色版本
             */
            version: number;
        };
        /** @description 角色数据范围管理视图，展示稳定目标、名称快照及独立并发版本。 */
        RoleDataScopeVO: {
            /** @description 自定义范围内选择的部门稳定ID */
            departmentIds: string[];
            /** @description 所选部门的只读展示信息 */
            departments: components["schemas"]["DirectoryDepartment"][];
            /** @description 当前配置是否允许编辑 */
            editable: boolean;
            /**
             * @description 数据可见范围模式
             * @enum {string}
             */
            mode: "SELF" | "DEPARTMENT" | "DEPARTMENT_AND_DESCENDANTS" | "ALL" | "CUSTOM";
            /** @description 配置所属角色的稳定ID */
            roleId: string;
            /** @description 自定义范围内选择的用户稳定ID */
            userIds: string[];
            /** @description 所选用户的只读展示信息 */
            users: components["schemas"]["DirectoryUser"][];
            /**
             * Format: int64
             * @description 数据范围配置的预期版本
             */
            version: number;
        };
        /** @description 角色群组绑定 */
        RoleGroupVO: {
            /** @description 绑定标识 */
            id: string;
            /** @description 群组路径 */
            path: string;
        };
        /** @description 角色成员候选及所属身份源 */
        RoleMemberCandidatesVO: {
            /** @description 是否还有下一页 */
            hasMore: boolean;
            /** @description 可信签发者 */
            issuer: string;
            /** @description 当前页用户 */
            users: components["schemas"]["DirectoryUser"][];
        };
        /** @description 成员角色修改请求。 */
        RoleMemberVO: {
            /** @description 所选身份的可信签发者 */
            issuer: string;
            /** @description 所选身份的稳定主体标识 */
            subject: string;
        };
        /** @description 页面授权差量请求。 */
        RolePermissionChangeVO: {
            /** @description 本次新增的权限编码 */
            grantedPermissionCodes: string[];
            /** @description 本次撤销的权限编码 */
            revokedPermissionCodes: string[];
        };
        /** @description 权限增量请求。 */
        RolePermissionDeltaVO: {
            /** @description 待新增或撤销的权限编码 */
            permissionCodes: string[];
        };
        /** @description 提供角色管理展示及并发版本。 */
        RoleVO: {
            /** @description 是否为受保护的内置角色 */
            builtin: boolean;
            /** @description 创建后保持稳定的角色编码 */
            code: string;
            /** @description 角色是否启用 */
            enabled: boolean;
            /** @description UUID格式的角色独立字符串标识 */
            id: string;
            /** @description 角色显示名称 */
            name: string;
            /**
             * Format: int64
             * @description 角色及其授权聚合的并发版本
             */
            version: number;
        };
        /** @description 新增或修改字典节点 */
        SaveDictionaryVO: {
            /** @description 稳定字典编码 */
            code: string;
            /** @description 是否启用 */
            enabled: boolean;
            /** @description 字典名称 */
            name: string;
            /** @description 上级标识，根节点为空 */
            parentId?: string | null;
            /** @description 备注 */
            remark?: string | null;
            /**
             * Format: int32
             * @description 显示顺序
             */
            sortOrder: number;
        };
        /** @description 创建菜单或整体更新菜单配置；应用、目录、页面使用明确类型，按钮在页面下独立配置。 */
        SaveMenuVO: {
            /** @description 页面必填的已注册且启用的读取权限编码，例如system:role:read；应用和目录必须为空 */
            accessPermissionCode?: string | null;
            /** @description 是否启用当前节点；停用隐藏该节点及其子树，不自动撤销已授予的权限 */
            enabled: boolean;
            /**
             * @deprecated
             * @description 已废弃的保留入口编码，不参与路由或授权；新配置留空，应用和目录必须为空
             */
            entryCode?: string | null;
            /** @description 已支持图标的稳定标识，可通过图标选择器选取，最多40个字符 */
            icon: string;
            /** @description 菜单类型：APPLICATION应用、DIRECTORY目录、PAGE页面；按钮通过operations配置 */
            menuType: components["schemas"]["MenuType"];
            /** @description 菜单显示名称，显示在应用栏或导航中，最多80个字符 */
            name: string;
            /** @description 仅页面可配置的按钮操作；最多50项，同一操作类型不能重复；省略或空列表表示无操作，更新时整体替换 */
            operations?: components["schemas"]["MenuOperationVO"][] | null;
            /** @description 父菜单稳定标识；应用必须为空，目录和页面必须选择所属应用或目录 */
            parentId?: string | null;
            /** @description 页面必填的已实现前端绝对路径，例如/system/roles；应用和目录必须为空，不接受外部地址、查询参数或片段 */
            routePath?: string | null;
            /**
             * Format: int32
             * @description 同级显示顺序，范围0至100000，数值越小越靠前
             */
            sortOrder: number;
        };
        /** @description 提供操作类型新增或完整更新命令。 */
        SaveOperationTypeVO: {
            /** @description 稳定语义编码，更新不能改变 */
            code: string;
            /** @description 最多500字，可传空字符串但不能省略或传null */
            description: string;
            /** @description 是否允许新增引用 */
            enabled: boolean;
            /** @description 最多80字名称 */
            name: string;
            /**
             * Format: int32
             * @description 零至十万排序值
             */
            sortOrder: number;
        };
        /** @description 数据范围保存请求。 */
        SaveRoleDataScopeVO: {
            /** @description 自定义部门稳定标识 */
            departmentIds: string[];
            /**
             * @description 范围模式
             * @enum {string}
             */
            mode: "SELF" | "DEPARTMENT" | "DEPARTMENT_AND_DESCENDANTS" | "ALL" | "CUSTOM";
            /** @description 自定义用户稳定标识 */
            userIds: string[];
            /**
             * Format: int64
             * @description 预期独立范围版本
             */
            version: number;
        };
        /** @description 保存个人时区 */
        SaveTimeZoneVO: {
            /** @description 时区，空字符串跟随设备 */
            timeZone: string;
        };
        /** @description 系统参数的声明和生效值 */
        SystemParameterVO: {
            /** @description 预声明编码 */
            code: string;
            /**
             * Format: int32
             * @description 默认值
             */
            defaultValue: number;
            /** @description 生效条件及影响 */
            description: string;
            /** @description 参数标识 */
            id: string;
            /**
             * Format: int32
             * @description 最大值
             */
            maximum: number;
            /**
             * Format: int32
             * @description 最小值
             */
            minimum: number;
            /** @description 参数名称 */
            name: string;
            /**
             * Format: int32
             * @description 当前生效的整数
             */
            value: number;
        };
        /** @description 修改角色请求。 */
        UpdateRoleVO: {
            /** @description 目标启用状态 */
            enabled: boolean;
            /** @description 修改后的角色显示名称 */
            name: string;
            /**
             * Format: int64
             * @description 客户端读取的角色版本
             */
            version: number;
        };
        /** @description 修改整数参数 */
        UpdateSystemParameterVO: {
            /**
             * Format: int32
             * @description 新的参数值
             */
            value: number;
        };
        /** @description 通用选择组件选项及说明 */
        ValueLabelDescriptionVOString: {
            /** @description 选项说明 */
            description: string;
            /** @description 显示名称 */
            label: string;
            /** @description 选项值 */
            value: string;
        };
    };
    responses: never;
    parameters: never;
    requestBodies: never;
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    currentPermissionList: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseString"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["MachineApplicationVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationList: {
        parameters: {
            query?: {
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseCredentialVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationOwners: {
        parameters: {
            query?: {
                /** @description 搜索关键词 */
                query?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseDirectoryUser"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationRoles: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseMachineRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationDisable: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 凭据标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CredentialVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationEnable: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 凭据标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["EnableMachineVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationInvalidate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 凭据标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CredentialVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    machineApplicationUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 凭据标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["MachineApplicationVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    personalTokenCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreateTokenVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseIssuedTokenVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    personalTokenList: {
        parameters: {
            query?: {
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseCredentialVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    personalTokenScopes: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseCredentialScopeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    personalTokenRevoke: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 凭据标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CredentialVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    personalTokenRotate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 凭据标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CredentialVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseIssuedTokenVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    integrationDictionaryOptions: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 字典标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseIntegrationOptionVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    integrationOperationTypeOptions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseIntegrationOptionVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    loginLogList: {
        parameters: {
            query?: {
                /** @description 搜索词 */
                q?: string;
                /** @description 起始时间，含 */
                start?: string;
                /** @description 结束时间，不含 */
                end?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseAuditEntryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    operationLogList: {
        parameters: {
            query?: {
                /** @description 搜索词 */
                q?: string;
                /** @description 起始时间，含 */
                start?: string;
                /** @description 结束时间，不含 */
                end?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseAuditEntryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    securityLogList: {
        parameters: {
            query?: {
                /** @description 搜索词 */
                q?: string;
                /** @description 起始时间，含 */
                start?: string;
                /** @description 结束时间，不含 */
                end?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseAuditEntryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    menuAuthorizationList: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseAuthorizationMenuVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    dictionaryChildren: {
        parameters: {
            query?: {
                /** @description 根编码，与上级标识二选一 */
                code?: string;
                /** @description 上级标识 */
                parentId?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseDictionaryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    dictionaryCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveDictionaryVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDictionaryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    dictionaryList: {
        parameters: {
            query?: {
                /** @description 上级标识，留空查询根字典 */
                parentId?: string;
                /** @description 字典名称或编码 */
                query?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseDictionaryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    dictionaryTree: {
        parameters: {
            query: {
                /** @description 根编码 */
                code: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseDictionaryTreeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    dictionaryDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 字典标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    dictionaryOptions: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 字典标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseDictionaryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    dictionaryUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 字典标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveDictionaryVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDictionaryVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    identityPlatformDepartments: {
        parameters: {
            query?: {
                /** @description 父部门标识 */
                parentId?: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseDirectoryDepartment"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    directoryAccess: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DirectoryAccessVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    directoryDepartments: {
        parameters: {
            query?: {
                /** @description 父部门标识 */
                parentId?: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseDirectoryDepartment"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    directoryDetail: {
        parameters: {
            query: {
                /** @description 主体标识 */
                subject: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDirectoryDetailVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    directoryUsers: {
        parameters: {
            query?: {
                /** @description 全域搜索词 */
                q?: string;
                /** @description 部门标识 */
                departmentId?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleMemberCandidatesVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleMemberDepartments: {
        parameters: {
            query?: {
                /** @description 父部门标识 */
                parentId?: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseDirectoryDepartment"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleMemberCandidates: {
        parameters: {
            query?: {
                /** @description 全域搜索词，按部门浏览时留空 */
                q?: string;
                /** @description 部门标识，含全部下级部门 */
                departmentId?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleMemberCandidatesVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    identityPlatformUsers: {
        parameters: {
            query?: {
                /** @description 搜索关键词 */
                q?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseDirectoryUser"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    identityDirectoryList: {
        parameters: {
            query?: {
                /** @description 搜索关键词 */
                q?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseIdentityVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    menuCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveMenuVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseMenuVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    menuList: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseMenuVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    menuPermissionOptions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponsePermissionDefinition"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    menuTypeOptions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseValueLabelDescriptionVOString"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    menuDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    menuUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveMenuVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseMenuVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    navigationList: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseNavigationItemDTO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    listNotifications: {
        parameters: {
            query?: {
                /** @description 只显示未读消息 */
                unreadOnly?: boolean;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseNotificationVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    notificationPreferences: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseNotificationPreferencesVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    saveNotificationPreferences: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["NotificationPreferencesVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    readAllNotifications: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    countUnreadNotifications: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLong"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    readNotification: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 消息标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseNotificationVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    operationTypeCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveOperationTypeVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseOperationTypeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    operationTypeList: {
        parameters: {
            query?: {
                /** @description 搜索关键词 */
                query?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseOperationTypeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    operationTypeOptions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseOperationTypeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    operationTypeDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    operationTypeUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveOperationTypeVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseOperationTypeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    parameterList: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseSystemParameterVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    parameterUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 参数标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateSystemParameterVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseSystemParameterVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    permissionList: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponsePermissionDefinition"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    currentProfile: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseProfileVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    saveProfileTimeZone: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveTimeZoneVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreateRoleVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleList: {
        parameters: {
            query?: {
                /** @description 搜索关键词 */
                q?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleDataScopeGet: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleDataScopeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleDataScopeSave: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveRoleDataScopeVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleDataScopeVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleGroupBind: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 角色标识 */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["BindGroupVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleGroupList: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 角色标识 */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseRoleGroupVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleGroupUnbind: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 角色标识 */
                roleId: string;
                /** @description 绑定标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleMemberAssign: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AssignRoleMembersVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleMemberList: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseIdentityVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleMemberRevoke: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RoleMemberVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    rolePermissionChange: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RolePermissionChangeVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    rolePermissionGrant: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RolePermissionDeltaVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    rolePermissionList: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseString"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    rolePermissionReplace: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ReplaceRolePermissionsVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    rolePermissionRevoke: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RolePermissionDeltaVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    roleUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目标资源稳定ID */
                roleId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateRoleVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRoleVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
}
