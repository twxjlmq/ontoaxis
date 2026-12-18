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
    "/api/access/machine-application/clients": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 搜索可登记的 Keycloak 客户端标识。 */
        get: operations["machineApplicationClients"];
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
        /** 登记接入应用。 */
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
        /** 查询接入应用。 */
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
        /** 读取接入应用可用角色和范围。 */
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
        /** 停用接入应用。 */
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
        /** 启用接入应用。 */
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
        /** 编辑接入应用。 */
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
    "/api/automation/action-review/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询参与的动作审核 */
        get: operations["actionReviewList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/action-review/reviewers": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 搜索可用的动作审核人 */
        get: operations["actionReviewReviewers"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/action-review/{id}/decide": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 审核并恢复对应动作 */
        post: operations["actionReviewDecide"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/approval/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看自动化审批待办和历史 */
        get: operations["automationApprovalList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/approval/reviewers": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 搜索可选审批人 */
        get: operations["automationApprovalReviewers"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/approval/{id}/decide": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 处理当前一级审批 */
        post: operations["automationApprovalDecide"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建自动化草稿 */
        post: operations["automationRuleCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页搜索自动化规则 */
        get: operations["automationRuleList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除未发布的自动化草稿 */
        post: operations["automationRuleDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看自动化工作定义或发布快照 */
        get: operations["automationRuleDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/disable": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 停止接收新事件，已启动的运行继续按原版本执行 */
        post: operations["automationRuleDisable"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 测试规则条件和效果 */
        post: operations["automationRunPreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/publish": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 发布并启用自动化规则 */
        post: operations["automationRulePublish"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询自动化运行历史 */
        get: operations["automationRunList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/runs/{runId}/retry": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 复核权限并重试死信 */
        post: operations["automationRunRetry"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/automation/rule/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改自动化草稿 */
        post: operations["automationRuleUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/catalogs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看可选连接 */
        get: operations["dataSourceCatalogs"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 登记数据源 */
        post: operations["dataSourceCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/feishu/callback": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 处理飞书授权回调 */
        get: operations["finishFeishuLogin"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/feishu/result": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 显示飞书授权完成提示 */
        get: operations["feishuLoginResult"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/feishu/start": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新增前登录飞书 */
        post: operations["startFeishuLogin"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/feishu/status": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询飞书授权状态 */
        get: operations["feishuLoginStatus"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询本人负责的数据源 */
        get: operations["dataSourceList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/resource/test": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新增前测试文档或接口 */
        post: operations["testResourceConnection"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/test": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 登记前测试连接 */
        post: operations["testDataSourceConnection"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/types": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询接入类型和默认端口 */
        get: operations["dataSourceTypes"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/check": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 检查已保存数据库连接 */
        post: operations["checkSavedDatabase"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询数据源详情 */
        get: operations["sourceDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/feishu/start": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 为在线文档重新登录飞书 */
        post: operations["editFeishuLogin"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 按类别查询数据源日志 */
        get: operations["sourceHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/metadata": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取可见库、表或字段 */
        get: operations["dataSourceMetadata"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/resource/check": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 测试已保存文档或接口 */
        post: operations["checkSavedResource"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/resource/test": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 编辑时测试文档或接口 */
        post: operations["testEditedResource"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/sample": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 预览来源数据样例 */
        get: operations["sourceSample"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/switch": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 启用或停用数据源 */
        post: operations["dataSourceSwitch"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/sync-plan": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看定时同步计划 */
        get: operations["sourceSyncPlan"];
        put?: never;
        /** 保存或停用定时同步计划 */
        post: operations["saveSourceSyncPlan"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/test": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 测试编辑中的数据库连接 */
        post: operations["testEditedDataSource"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 编辑数据源 */
        post: operations["dataSourceUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{id}/username": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取编辑用数据库账号 */
        get: operations["dataSourceEditUsername"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新增接口 */
        post: operations["apiEndpointCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询来源下的接口 */
        get: operations["apiEndpointList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除接口和提取结果 */
        post: operations["apiEndpointDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/{id}/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 预览接口请求和映射结果 */
        post: operations["apiEndpointPreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/{id}/snapshot": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看最近同步结果 */
        get: operations["apiEndpointSnapshot"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/{id}/switch": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 启停接口 */
        post: operations["apiEndpointSwitch"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/{id}/sync": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 同步接口提取结果 */
        post: operations["apiEndpointSync"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/endpoints/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改接口 */
        post: operations["apiEndpointUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/online-document/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页查看在线文档同步记录 */
        get: operations["onlineDocumentHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/online-document/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 实时预览在线文档 */
        get: operations["onlineDocumentPreview"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/online-document/snapshot": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看当前配置最后成功同步的在线文档 */
        get: operations["onlineDocumentSnapshot"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/online-document/sync": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 立即同步在线文档 */
        post: operations["onlineDocumentSync"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/raw-tables/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页查询已拉取的原始表 */
        get: operations["rawTableList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/raw-tables/names": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询指定模式已登记的表名 */
        get: operations["registeredTableNames"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/raw-tables/pull": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 拉取或重新同步原始表结构 */
        post: operations["rawTablePull"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/raw-tables/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除原始表登记 */
        post: operations["rawTableDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/raw-tables/{id}/fields": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看原始表字段 */
        get: operations["rawTableFields"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/versions/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页查看历史内容版本 */
        get: operations["listSourceVersions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/versions/{versionId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取历史版本内容 */
        get: operations["readSourceVersion"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/data-source/{sourceId}/versions/{versionId}/restore": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 将历史版本恢复为当前快照 */
        post: operations["restoreSourceVersion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file-folder/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新建文件目录 */
        post: operations["sourceFolderCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file-folder/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询本人文件目录 */
        get: operations["sourceFolderList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file-folder/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除空目录 */
        post: operations["sourceFolderDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file-folder/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 重命名或移动目录 */
        post: operations["sourceFolderUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/batch-delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 批量删除未绑定文件 */
        post: operations["sourceFileBatchDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 按名称查询本人接入原件 */
        get: operations["sourceFileList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/move": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 移动文件 */
        post: operations["sourceFileMove"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/quota": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询本人文件配额 */
        get: operations["sourceFileQuota"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/upload": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 上传 UTF-8 CSV、TXT 或 Markdown 原件 */
        post: operations["sourceFileUpload"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除未绑定的接入文件 */
        post: operations["sourceFileDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/{id}/download": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 下载接入文件 */
        get: operations["sourceFileDownload"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/file/{id}/rename": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 重命名文件 */
        post: operations["sourceFileRename"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataconnection/raw-table/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 跨数据源分页查询本人已登记的原始表 */
        get: operations["rawTableManagementList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/deploy": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 部署管道并更新输出数据集 */
        post: operations["datasetDeploy"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页搜索数据集 */
        get: operations["datasetList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/outputs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看管道输出 */
        get: operations["datasetOutputs"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/cancel/{requestId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 取消本人正在进行的数据集读取 */
        post: operations["datasetCancel"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除数据集 */
        post: operations["datasetDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看当前或指定历史版本 */
        get: operations["datasetDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/export": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 受控导出指定版本的有界数据 */
        post: operations["datasetExport"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/logic": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看数据集及来源逻辑 */
        get: operations["datasetLogic"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/mappings": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看前一百个生效的对象类型映射 */
        get: operations["datasetMappings"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 实时预览指定版本并统计样例 */
        post: operations["datasetPreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询最近五十次数据集读取记录 */
        get: operations["datasetRuns"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/dataset/definition/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 编辑数据集元数据 */
        post: operations["datasetUpdate"];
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
    "/api/logic/function/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建函数 */
        post: operations["logicFunctionCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页搜索函数 */
        get: operations["logicFunctionList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除函数 */
        post: operations["logicFunctionDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看当前函数或指定发布版本 */
        get: operations["logicFunctionDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/execute": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 执行指定发布版本 */
        post: operations["logicExecutionExecute"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 试算当前定义并返回逐步结果 */
        post: operations["logicExecutionPreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/publish": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 发布函数 */
        post: operations["logicFunctionPublish"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看函数运行历史 */
        get: operations["logicExecutionRuns"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/test": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 运行当前定义的全部断言 */
        post: operations["logicExecutionTest"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/logic/function/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改函数 */
        post: operations["logicFunctionUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建动作类型 */
        post: operations["actionTypeCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页搜索动作类型 */
        get: operations["actionTypeList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页查询动作历史 */
        get: operations["actionExecutionRuns"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/runs/{requestId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 按请求标识查询动作结果 */
        get: operations["actionExecutionRun"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 移除未使用的动作类型 */
        post: operations["actionTypeDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看当前或指定版本 */
        get: operations["actionTypeDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/{id}/execute": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * 提交动作
         * @description 请求 UUID 在操作历史保留期间全局唯一。同一人重试须保持动作、版本、目标及参数不变。冲突返回 409，超时后可按请求标识查询。
         */
        post: operations["actionExecutionExecute"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/{id}/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 预检查提交条件与变更结果 */
        post: operations["actionExecutionPreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/action/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改动作类型 */
        post: operations["actionTypeUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/graph/paths": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 按指定关联执行三跳查询 */
        post: operations["objectGraphPaths"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/graph/rebuild": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 重建本人可管理的图投影 */
        post: operations["objectGraphRebuild"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/graph/status": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询图投影进度 */
        get: operations["objectGraphStatus"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/instance/types": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 搜索可浏览对象类型 */
        get: operations["objectExplorerTypes"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/instance/{typeId}/aggregate": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 按可见属性统计对象集合 */
        post: operations["objectInstanceAggregate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/instance/{typeId}/query": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 按属性筛选对象实例 */
        post: operations["objectInstanceQuery"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/instance/{typeId}/schedule": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询对象同步计划 */
        get: operations["objectScheduleGet"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/instance/{typeId}/schedule/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改对象同步计划 */
        post: operations["objectScheduleUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/instance/{typeId}/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看对象实例 */
        get: operations["objectInstanceDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建关联类型 */
        post: operations["linkTypeCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/instances": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 双向查看有效或历史关联 */
        get: operations["linkSyncInstances"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/instances/{id}/unlink": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 解除指定关联 */
        post: operations["linkSyncUnlink"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页搜索关联类型 */
        get: operations["linkTypeList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 移除未使用的关联类型 */
        post: operations["linkTypeDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看当前或指定版本 */
        get: operations["linkTypeDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/{id}/runs": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询同步历史 */
        get: operations["linkSyncRuns"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/{id}/sync": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 匹配预览或全量同步 */
        post: operations["linkSyncSync"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/link/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改关联类型 */
        post: operations["linkTypeUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/sync/{typeId}/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看对象同步记录 */
        get: operations["objectSyncList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/sync/{typeId}/run": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 执行对象同步或预览差异 */
        post: operations["objectSyncRun"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/sync/{typeId}/{runId}/cancel": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 取消对象同步 */
        post: operations["objectSyncCancel"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新建对象类型 */
        post: operations["objectTypeCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页搜索对象类型 */
        get: operations["objectTypeList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 试跑对象映射与质量检查 */
        post: operations["objectTypePreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/standalone/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建无数据来源的对象类型 */
        post: operations["standaloneTypeCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/standalone/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 预览无数据来源的对象类型 */
        post: operations["standaloneTypePreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/standalone/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改无数据来源的对象类型 */
        post: operations["standaloneTypeUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除对象类型 */
        post: operations["objectTypeDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看对象类型、映射、保存版本和引用 */
        get: operations["objectTypeDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/object/type/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 修改对象类型 */
        post: operations["objectTypeUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/compile": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 检查节点输入与输出 */
        post: operations["pipelineFlowCompile"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 创建管道 */
        post: operations["pipelineFlowCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页查询本人管道 */
        get: operations["pipelineFlowList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 预览规则图中的指定节点 */
        post: operations["pipelineFlowPreview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除管道 */
        post: operations["pipelineFlowDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 获取规则图与版本 */
        get: operations["pipelineFlowDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/{id}/issues": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查询历史质量问题 */
        get: operations["pipelineFlowIssues"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/{id}/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 预览已部署版本 */
        post: operations["pipelineFlowPreviewRelease"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 更新管道 */
        post: operations["pipelineFlowUpdate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/pipeline/flow/{id}/validate-deployment": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 校验部署并查看数据集输出结构 */
        post: operations["pipelineValidateDeployment"];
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
    "/api/system/llm-provider/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 注册模型提供商 */
        post: operations["llmProviderCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/discover": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 注册前读取模型目录 */
        post: operations["llmProviderDiscover"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 列出已注册的模型提供商 */
        get: operations["llmProviderList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/models": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 列出可供设计器选择的模型 */
        get: operations["llmProviderModels"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/presets": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 列出预设服务商 */
        get: operations["llmProviderPresets"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除停用的提供商 */
        post: operations["llmProviderDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/{id}/discover": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 编辑时读取模型目录 */
        post: operations["llmProviderDiscoverExisting"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/{id}/test": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 用固定内容测试首个登记模型 */
        post: operations["llmProviderTest"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/llm-provider/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 更新模型清单及启用状态 */
        post: operations["llmProviderUpdate"];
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
    "/api/system/task/directory-check": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 检查本人目录连接 */
        post: operations["taskDirectoryCheck"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/task/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 按状态分页查询本人任务 */
        get: operations["taskList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/task/{id}/cancel": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 申请终止本人任务 */
        post: operations["taskCancel"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/task/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看本人任务详情 */
        get: operations["taskDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/system/task/{id}/retry": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 重试本人失败任务 */
        post: operations["taskRetry"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/create": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 新建应用草稿 */
        post: operations["workshopAppCreate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 分页搜索应用 */
        get: operations["workshopAppList"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/copy": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 复制应用到独立草稿 */
        post: operations["workshopAppCopy"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/delete": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 删除应用 */
        post: operations["workshopAppDelete"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/detail": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 查看应用草稿或发布快照 */
        get: operations["workshopAppDetail"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/function": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 运行应用的函数组件 */
        post: operations["workshopFunctionExecute"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/publish": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 发布应用 */
        post: operations["workshopAppPublish"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/rollback": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 从历史版本重新发布应用 */
        post: operations["workshopAppRollback"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/run": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 读取当前已发布的应用 */
        get: operations["workshopAppRun"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/workshop/app/{id}/update": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 保存应用草稿 */
        post: operations["workshopAppUpdate"];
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
        /** @description 动作规则、参数及提交条件 */
        ActionDefinitionVO: {
            /** @description 动作 API 名称 */
            code: string;
            /** @description 条件属性，无条件时为空串 */
            conditionField: string;
            /** @description 提交时要求的属性值 */
            conditionValue: string;
            /** @description 参数默认值 */
            defaults: {
                [key: string]: string;
            };
            /** @description 说明，可为空串 */
            description: string;
            /**
             * @description 动作效果
             * @enum {string}
             */
            effect: "CREATE" | "EDIT" | "DELETE" | "LINK" | "UNLINK";
            /** @description 关联类型，非关联动作为空串 */
            linkTypeId: string;
            /** @description 动作名称 */
            name: string;
            /** @description 按表单顺序排列的属性编码 */
            parameters: string[];
            /** @description 必须填写的参数编码 */
            required: string[];
            /** @description 同一身份域内的审批人主体，空串表示直接执行 */
            reviewer: string;
            /**
             * @description 动作状态
             * @enum {string}
             */
            status: "EXPERIMENTAL" | "ACTIVE" | "DEPRECATED";
            /** @description 作用对象类型 */
            typeId: string;
        };
        /** @description 动作参数及预期版本 */
        ActionRequestVO: {
            /** @description 待解除关联标识，不适用时为空串 */
            linkId: string;
            /**
             * Format: int64
             * @description 对应预期版本，不适用时为零
             */
            linkVersion: number;
            /** @description 来源对象标识，不适用时为空串 */
            objectId: string;
            /**
             * Format: int64
             * @description 对应预期版本，不适用时为零
             */
            objectVersion: number;
            /** @description 请求 UUID，重试时保持不变 */
            requestId: string;
            /** @description 目标对象标识，不适用时为空串 */
            targetId: string;
            /**
             * Format: int64
             * @description 对应预期版本，不适用时为零
             */
            targetVersion: number;
            /** @description 调用方填写的参数值 */
            values: {
                [key: string]: string;
            };
            /**
             * Format: int64
             * @description 动作版本
             */
            version: number;
        };
        /** @description 动作变更预览或提交结果 */
        ActionResultVO: {
            /** @description 变更后属性 */
            after: {
                [key: string]: string;
            };
            /** @description 变更前属性 */
            before: {
                [key: string]: string;
            };
            /** @description 受影响关联标识 */
            linkId: string;
            /** @description 操作的对象标识 */
            objectId: string;
            /**
             * Format: int64
             * @description 对象版本
             */
            objectVersion: number;
        };
        ActionReviewVO: {
            /** @description 申请人 */
            applicant: string;
            /** @description 是否可处理或重试回调 */
            canDecide: boolean;
            /** @description 审核意见 */
            comment: string;
            /**
             * Format: date-time
             * @description 申请时间
             */
            createTime: string;
            /** @description 业务执行提示 */
            executionMessage: string;
            /** @description 业务执行状态 */
            executionStatus: string;
            /** @description 动作请求标识 */
            id: string;
            /** @description 动作名称 */
            name: string;
            /** @description 审核状态 */
            status: string;
            /** @description 变更摘要 */
            summary: string;
        };
        /** @description 动作执行记录 */
        ActionRunVO: {
            /** @description 动作类型标识 */
            actionId: string;
            /** @description 创建和更新记录 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 请求标识 */
            id: string;
            /** @description 执行结论或失败原因 */
            message: string;
            /** @description 发起时的动作名称 */
            name: string;
            /** @description 仅成功时返回变更结果 */
            result?: components["schemas"]["ActionResultVO"];
            /** @description 执行状态 */
            status: string;
            /**
             * Format: int64
             * @description 发起时的动作版本
             */
            version: number;
        };
        /** @description 动作类型版本 */
        ActionTypeVO: {
            /** @description 创建和更新记录 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 动作定义 */
            definition: components["schemas"]["ActionDefinitionVO"];
            /** @description 动作类型标识 */
            id: string;
            /** @description 适用对象类型名称 */
            typeName: string;
            /**
             * Format: int64
             * @description 版本
             */
            version: number;
        };
        /** @description 动作类型写入参数 */
        ActionTypeWriteVO: {
            /** @description 动作定义 */
            definition: components["schemas"]["ActionDefinitionVO"];
            /**
             * Format: int64
             * @description 期望版本，新建为零
             */
            version: number;
        };
        /** @description 接口操作的版本条件 */
        ApiEndpointActionVO: {
            /** @description 是否已确认 POST 请求可能改变来源数据 */
            confirmPost: boolean;
            /**
             * Format: int64
             * @description 预期数据源版本
             */
            sourceVersion: number;
            /**
             * Format: int64
             * @description 预期接口配置版本
             */
            version: number;
        };
        /** @description GET 接口的自动分页规则 */
        ApiEndpointPaginationVO: {
            /** @description 是否有下一页的布尔值 JSON Pointer，留空按空页或游标结束 */
            hasMorePath?: string | null;
            /**
             * Format: int32
             * @description 最大请求页数，范围 1 到 100，含终止空页
             */
            maxPages: number;
            /**
             * @description 分页方式
             * @enum {string}
             */
            mode: "PAGE" | "OFFSET" | "CURSOR";
            /** @description 下一游标的 JSON Pointer，仅游标模式必填，其他模式用空串 */
            nextCursorPath?: string | null;
            /**
             * Format: int32
             * @description 每页条数，范围 1 到 1000
             */
            pageSize: number;
            /** @description 页号、偏移量或游标的查询参数名 */
            positionParam: string;
            /** @description 每页条数的查询参数名 */
            sizeParam: string;
            /**
             * Format: int32
             * @description 起始页号或偏移量，游标模式为零
             */
            start: number;
        };
        /** @description 接口执行结果 */
        ApiEndpointResultVO: {
            /**
             * Format: int32
             * @description 记录数量
             */
            recordCount: number;
            /** @description 提取后的记录数组 */
            recordsJson: string;
            /** @description 实时预览响应，已保存结果为空串 */
            responseJson: string;
            /**
             * Format: date-time
             * @description 保存时间，实时预览为空
             */
            syncedAt?: string | null;
        };
        /** @description 请求和提取规则 */
        ApiEndpointRulesVO: {
            /** @description POST 请求 JSON，GET 使用空串 */
            body: string;
            /** @description 输出名称到单条记录 JSON Pointer 的映射 */
            fields: {
                [key: string]: string;
            };
            /** @description 自动分页设置，空表示单次请求 */
            pagination?: components["schemas"]["ApiEndpointPaginationVO"];
            /** @description 非敏感查询参数 */
            query: {
                [key: string]: string;
            };
            /** @description 结果集 JSON Pointer，空串表示根 */
            recordsPath: string;
        };
        /** @description 接口配置及最近同步状态 */
        ApiEndpointVO: {
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 是否启用 */
            enabled: boolean;
            /** @description 接口标识 */
            id: string;
            /** @description GET 或 POST */
            method: string;
            /** @description 接口名称 */
            name: string;
            /** @description 来源地址下的相对路径，空串表示来源本身 */
            path: string;
            /**
             * Format: int32
             * @description 最近同步记录数
             */
            recordCount: number;
            /** @description 请求参数和提取规则 */
            rules: components["schemas"]["ApiEndpointRulesVO"];
            /**
             * Format: date-time
             * @description 最近成功同步时间，未同步为空
             */
            syncedAt?: string | null;
            /**
             * Format: date-time
             * @description 最后一次配置修改时间
             */
            updatedAt: string;
            /** @description 修改人 */
            updater: string;
            /**
             * Format: int64
             * @description 接口配置版本
             */
            version: number;
        };
        /** @description 每一级已提交的审批决定 */
        ApprovalDecisionVO: {
            /** @description 是否通过 */
            approve: boolean;
            /** @description 意见 */
            comment: string;
            /**
             * Format: date-time
             * @description 决定时间
             */
            decidedAt: string;
            /** @description 审批人姓名 */
            name: string;
            /** @description 审批人主体标识 */
            subject: string;
        };
        /** @description 分配同一身份源的角色成员。 */
        AssignRoleMembersVO: {
            /** @description 所选用户的可信签发者 */
            issuer: string;
            /** @description 所选用户的稳定主体标识 */
            subjects: string[];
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
            /** @description 站内绝对路由，应用和目录为空 */
            routePath: string | null;
        };
        /** @description 参与的自动化审批及当前执行状态 */
        AutomationApprovalVO: {
            /** @description 申请人 */
            applicant: string;
            /** @description 当前用户能否处理 */
            canDecide: boolean;
            /**
             * Format: date-time
             * @description 申请时间
             */
            createTime: string;
            /** @description 按处理顺序排列的审批决定 */
            decisions: components["schemas"]["ApprovalDecisionVO"][];
            /** @description 自动化运行状态 */
            executionStatus: string;
            /** @description 当前步骤之后按配置顺序可能执行的步骤名称 */
            followingSteps: string[];
            /** @description 审批请求标识 */
            id: string;
            /**
             * Format: int32
             * @description 当前审批级别
             */
            level: number;
            /**
             * Format: int32
             * @description 总级数
             */
            levels: number;
            /**
             * Format: int64
             * @description 发布序号
             */
            release: number;
            /** @description 规则名称 */
            ruleName: string;
            /** @description 自动化运行标识 */
            runId: string;
            /** @description 审批状态 */
            status: string;
            /** @description 审批步骤名称 */
            stepName: string;
            /** @description 触发源类型 */
            triggerType: string;
        };
        /** @description 自动化规则定义 */
        AutomationDefinitionVO: {
            /** @description 动作类型标识，不提交时为空字符串 */
            actionId: string;
            /**
             * Format: int64
             * @description 动作发布版本，不提交时为零
             */
            actionVersion: number;
            /**
             * Format: int32
             * @description 冷却秒数，0 至 2592000
             */
            cooldownSeconds?: number;
            /** @description 说明 */
            description: string;
            /**
             * @description 触发事件种类
             * @enum {string}
             */
            eventKind: "ANY" | "CREATE" | "UPDATE" | "DELETE" | "MISSING" | "RESTORE" | "PUBLISH" | "TIME" | "OBJECT_SET";
            /** @description 比较值，无条件时为空字符串 */
            expected: string;
            /** @description 条件属性编码，无条件时为空字符串 */
            field: string;
            /** @description Logic 函数标识，不调用时为空字符串 */
            functionId: string;
            /**
             * Format: int64
             * @description 函数发布序号，不调用时为零
             */
            functionRelease: number;
            /** @description 函数参数绑定，不调用时为空映射 */
            inputs: {
                [key: string]: string;
            };
            /**
             * @description 条件满足时的触发方式
             * @enum {string}
             */
            matchMode: "EVERY" | "ENTER";
            /** @description 规则名称 */
            name: string;
            /** @description 发送给负责人的站内通知，不发送时为空字符串 */
            notification: string;
            /**
             * @description 条件运算符
             * @enum {string}
             */
            operator: "ALWAYS" | "EQ" | "NE" | "GT" | "GTE" | "LT" | "LTE";
            /** @description 动作参数绑定，不提交时为空映射 */
            parameters: {
                [key: string]: string;
            };
            /** @description 后续效果是否要求函数返回真 */
            requireTrue: boolean;
            /** @description 定时计划或对象集合评估频率 */
            schedule?: components["schemas"]["AutomationScheduleVO"];
            /** @description 对象类型或数据集标识，未选时为空字符串 */
            sourceId: string;
            /** @description 按顺序执行的效果 */
            steps?: components["schemas"]["AutomationStepVO"][];
            /**
             * @description 触发源类型
             * @enum {string}
             */
            triggerType: "OBJECT" | "DATASET" | "TIME" | "OBJECT_SET";
        };
        /** @description 自动化规则详情 */
        AutomationDetailVO: {
            /** @description 工作定义或指定发布快照 */
            definition: components["schemas"]["AutomationDefinitionVO"];
            /** @description 规则摘要 */
            summary: components["schemas"]["AutomationSummaryVO"];
        };
        /** @description 自动化只读测试结果 */
        AutomationPreviewVO: {
            /** @description 来源对象或数据集 */
            eventId: string;
            /**
             * Format: int64
             * @description 版本
             */
            eventVersion: number;
            /** @description 事件种类 */
            kind: string;
            /** @description 是否满足条件 */
            matched: boolean;
            /** @description 预检结论 */
            message: string;
            /** @description 函数结果 */
            result: string;
        };
        /** @description 自动化运行摘要 */
        AutomationRunVO: {
            /** @description 动作状态 */
            actionStatus: string;
            /**
             * Format: int32
             * @description 累计领取次数
             */
            attempts: number;
            /** @description 执行人和时间 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 来源对象或数据集 */
            eventId: string;
            /**
             * Format: int64
             * @description 事件版本
             */
            eventVersion: number;
            /** @description 函数状态 */
            functionStatus: string;
            /** @description 运行标识 */
            id: string;
            /** @description 触发事件 */
            kind: string;
            /** @description 执行摘要 */
            message: string;
            /** @description 通知状态 */
            notificationStatus: string;
            /**
             * Format: int64
             * @description 发布序号
             */
            release: number;
            /** @description 规则标识 */
            ruleId: string;
            /** @description 执行状态 */
            status: string;
            /** @description 步骤进度 */
            steps: components["schemas"]["AutomationStepRunVO"][];
        };
        /** @description 定时与集合阈值 */
        AutomationScheduleVO: {
            /**
             * @description 执行频率
             * @enum {string}
             */
            frequency: "INTERVAL" | "DAILY" | "WEEKLY";
            /**
             * Format: int32
             * @description 间隔分钟
             */
            minutes: number;
            /**
             * @description 错过时间点处理方式
             * @enum {string}
             */
            missed: "SKIP" | "LATEST";
            /**
             * Format: int64
             * @description 对象数阈值
             */
            threshold: number;
            /**
             * @description 计数比较符
             * @enum {string}
             */
            thresholdOperator: "EQ" | "NE" | "GT" | "GTE" | "LT" | "LTE";
            /** @description 本地时刻 */
            time: string;
            /**
             * Format: int32
             * @description 星期一至日为 1 至 7
             */
            weekday: number;
            /** @description 时区标识 */
            zone: string;
        };
        /** @description 单步执行摘要 */
        AutomationStepRunVO: {
            /** @description 步骤类型 */
            kind: string;
            /** @description 执行结论 */
            message: string;
            /** @description 名称 */
            name: string;
            /**
             * Format: int32
             * @description 步骤序号
             */
            position: number;
            /** @description 执行状态 */
            status: string;
        };
        /** @description 可编排效果 */
        AutomationStepVO: {
            /** @description 参数来源 */
            bindings: {
                [key: string]: string;
            };
            /** @description 分支引用的前序函数编码 */
            condition: string;
            /** @description 分支匹配值 */
            expected: string;
            /** @description 稳定步骤编码 */
            key: string;
            /**
             * @description 效果种类
             * @enum {string}
             */
            kind: "FUNCTION" | "ACTION" | "NOTIFY" | "APPROVAL";
            /** @description 步骤名称 */
            name: string;
            /** @description 函数或动作标识 */
            refId: string;
            /** @description 仅返回真才继续 */
            requireTrue: boolean;
            /** @description 逐级审批人 */
            reviewers: string[];
            /** @description 站内通知正文 */
            text: string;
            /**
             * Format: int64
             * @description 引用版本
             */
            version: number;
        };
        /** @description 自动化规则摘要 */
        AutomationSummaryVO: {
            /** @description 创建和最近更新记录 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 是否有未发布的变动 */
            changed: boolean;
            /** @description 说明 */
            description: string;
            /** @description 该版本是否启用 */
            enabled: boolean;
            /** @description 规则标识 */
            id: string;
            /** @description 规则名称 */
            name: string;
            /** @description 负责人和执行人 */
            owner: string;
            /**
             * Format: int64
             * @description 发布序号，未发布时为零
             */
            release: number;
            /**
             * Format: int64
             * @description 工作版本
             */
            version: number;
        };
        /** @description 指定自动化工作版本 */
        AutomationVersionVO: {
            /**
             * Format: int64
             * @description 当前工作版本
             */
            version: number;
        };
        /** @description 保存自动化工作定义 */
        AutomationWriteVO: {
            /** @description 当前工作定义 */
            definition: components["schemas"]["AutomationDefinitionVO"];
            /**
             * Format: int64
             * @description 创建时为零，修改时指定当前工作版本
             */
            version: number;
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
        /** @description 可用连接 */
        CatalogVO: {
            /** @description 源地址 */
            address: string;
            /** @description 连接目录 */
            catalog: string;
            /** @description 连接类型 */
            connector: string;
            /** @description 认证引用 */
            credentialRef: string;
        };
        /** @description 可配置的连接参数 */
        ConnectionParameterVO: {
            /** @description 可选值，空数组表示手工输入 */
            choices: string[];
            /** @description 示例值 */
            example: string;
            /** @description 参数名 */
            key: string;
            /** @description 中文说明 */
            title: string;
        };
        /** @description 登记数据源 */
        CreateDataSourceVO: {
            /** @description 数据库连接，与文档或接口二选一 */
            connection?: components["schemas"]["DatabaseConnectionVO"];
            /** @description 名称 */
            name: string;
            /** @description 用途 */
            purpose: string;
            /** @description 文档或接口连接 */
            resource?: components["schemas"]["ResourceConnectionVO"];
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
        /** @description 新建接入目录 */
        CreateSourceFolderVO: {
            /** @description 目录名 */
            name: string;
            /** @description 父级标识，根目录为空 */
            parentId?: string | null;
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
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
        DataResponseActionResultVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ActionResultVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseActionRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ActionRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseActionTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ActionTypeVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseApiEndpointResultVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ApiEndpointResultVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseApiEndpointVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ApiEndpointVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseAutomationDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["AutomationDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseAutomationPreviewVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["AutomationPreviewVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseAutomationRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["AutomationRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseBoolean: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: boolean;
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseDataSourceVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DataSourceVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseDatasetDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DatasetDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseDatasetPreviewVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DatasetPreviewVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseDatasetSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DatasetSummaryVO"];
            /** @description 可公开的响应提示 */
            msg: string;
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
        DataResponseFeishuLoginVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["FeishuLoginVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseFlowDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["FlowDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseFlowPreviewVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["FlowPreviewVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseGraphProjectionVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["GraphProjectionVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseGraphResultVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["GraphResultVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseInteger: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /**
             * Format: int32
             * @description 响应数据
             */
            data: number;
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
        DataResponseLinkSyncRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["LinkSyncRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseLinkTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["LinkTypeVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseListLlmProviderVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["LlmProviderVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseListModelChoiceVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ModelChoiceVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseListModelPresetVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ModelPresetVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseListObjectBucketVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ObjectBucketVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseListString: {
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
        /** @description 包含单个数据对象的响应 */
        DataResponseLlmProviderVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["LlmProviderVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseLogicDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["LogicDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseLogicResultVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["LogicResultVO"];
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
        DataResponseMachineClientOptionsVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["MachineClientOptionsVO"];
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
        DataResponseObjectDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ObjectDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseObjectMappingPreviewVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ObjectMappingPreviewVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseObjectScheduleVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ObjectScheduleVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseObjectSyncRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ObjectSyncRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseObjectTypeDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ObjectTypeDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseOnlineDocumentContentVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["OnlineDocumentContentVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseOnlineDocumentRecordVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["OnlineDocumentRecordVO"];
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
        DataResponseRawTableVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["RawTableVO"];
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
        DataResponseSourceFileQuotaVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceFileQuotaVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseSourceFileVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceFileVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseSourceFolderVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceFolderVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseSourceSampleVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceSampleVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseSourceSyncPlanVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceSyncPlanVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseSourceVersionVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceVersionVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseString: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: string;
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
        /** @description 包含单个数据对象的响应 */
        DataResponseTaskVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["TaskVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseWorkshopDetailVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["WorkshopDetailVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseWorkshopFunctionResultVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["WorkshopFunctionResultVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 数据源类型和连接字段 */
        DataSourceTypeVO: {
            /** @description 类型分组 */
            category: string;
            /** @description 连接器标识 */
            connector: string;
            /** @description 数据库字段标题，空字符串表示不需要 */
            databaseLabel: string;
            /**
             * Format: int32
             * @description 默认端口
             */
            defaultPort: number;
            /** @description 类型名称 */
            name: string;
            /** @description 当前数据库的常用连接参数建议，允许另填自定义参数 */
            parameters: components["schemas"]["ConnectionParameterVO"][];
        };
        /** @description 数据源摘要 */
        DataSourceVO: {
            /** @description 来源地址或文件名 */
            address: string;
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 授权方式，不包含凭据 */
            authType: components["schemas"]["RemoteAuthType"];
            /** @description 连接目录 */
            catalog: string;
            /** @description 来源类型 */
            connector: string;
            /** @description 文档原件标识，其他来源为空字符串 */
            documentId: string;
            /** @description 是否绑定应用管理的动态目录 */
            dynamic: boolean;
            /** @description 已启用 */
            enabled: boolean;
            /** @description 标识 */
            id: string;
            /** @description 名称 */
            name: string;
            /** @description 负责人 */
            owner: string;
            /** @description 连接参数 */
            parameters: {
                [key: string]: string;
            };
            /** @description 用途 */
            purpose: string;
            /**
             * Format: int64
             * @description 版本
             */
            version: number;
        };
        /** @description 数据库连接参数 */
        DatabaseConnectionVO: {
            /** @description 数据库类型 */
            connector: string;
            /** @description 数据库或服务名，MySQL 可留空，填写时仅浏览指定库 */
            database: string;
            /** @description 主机名或 IPv4 地址 */
            host: string;
            /** @description 常用或自定义的非敏感驱动参数，编辑省略时保留原参数，传空对象清除 */
            parameters?: {
                [key: string]: string;
            };
            /**
             * Format: password
             * @description 数据库密码，仅同一目标修改参数时可留空
             */
            password: string;
            /**
             * Format: int32
             * @description 数据库端口
             */
            port: number;
            /** @description 数据库账号，同一目标轮换密码或修改参数时可留空 */
            username: string;
        };
        /** @description 目录变更条件 */
        DatasetChangeVO: {
            /**
             * Format: int64
             * @description 目录并发版本
             */
            version: number;
        };
        /** @description 部署管道及其输出数据集 */
        DatasetDeployVO: {
            /** @description 管道标识 */
            flowId: string;
            /**
             * Format: int64
             * @description 管道并发版本
             */
            version: number;
        };
        /** @description 数据集定义与版本历史 */
        DatasetDetailVO: {
            /** @description 分类 */
            category: string;
            /** @description 说明 */
            description: string;
            /** @description 字段口径 */
            fields: components["schemas"]["DatasetFieldVO"][];
            /** @description 行粒度 */
            grain: string;
            /** @description 版本名称 */
            name: string;
            /** @description 查询定义 */
            plan: components["schemas"]["DatasetPlanVO"];
            /**
             * Format: int64
             * @description 所选版本
             */
            revision: number;
            /** @description 目录信息 */
            summary: components["schemas"]["DatasetSummaryVO"];
            /** @description 最近部署记录 */
            versions: components["schemas"]["DatasetVersionVO"][];
        };
        /** @description 输出字段业务口径 */
        DatasetFieldVO: {
            /** @description 业务定义 */
            meaning: string;
            /** @description 字段名 */
            name: string;
            /** @description 必填 */
            required: boolean;
            /** @description 时间口径 */
            timeBasis: string;
            /** @description 唯一 */
            unique: boolean;
            /** @description 单位 */
            unit: string;
        };
        /** @description 原始表依赖 */
        DatasetInputVO: {
            /** @description 结构指纹 */
            fingerprint: string;
            /** @description 数据源标识 */
            sourceId: string;
            /**
             * Format: int64
             * @description 数据源版本
             */
            sourceVersion: number;
            /** @description 原始表标识 */
            tableId: string;
        };
        /** @description 输出列结构 */
        DatasetOutputVO: {
            /** @description 输出列名 */
            name: string;
            /** @description 字段来源 */
            origin: string;
            /** @description 输出类型 */
            type: string;
        };
        /** @description 已部署管道的输出 */
        DatasetPlanVO: {
            /** @description 输出结构 */
            fields: components["schemas"]["DatasetOutputVO"][];
            /** @description 管道标识 */
            flowId: string;
            /** @description 依赖来源 */
            inputs: components["schemas"]["DatasetInputVO"][];
            /** @description 管道名称 */
            name: string;
            /**
             * Format: int64
             * @description 管道版本
             */
            release: number;
            /** @description 参数化只读语句 */
            sql: string;
        };
        /** @description 本次有界读取结果 */
        DatasetPreviewVO: {
            /** @description 每列非空去重计数 */
            distinctCounts: number[];
            /** @description 读取标识 */
            id: string;
            /** @description 质量报告 */
            issues: string[];
            /** @description 每列空值数 */
            nullCounts: number[];
            /** @description 本次读取的行 */
            rows: (string | null)[][];
            /**
             * Format: date-time
             * @description 读取开始时间
             */
            startedAt: string;
            /** @description 是否截断 */
            truncated: boolean;
        };
        /** @description 按指定版本读取 */
        DatasetQueryVO: {
            /** @description 排除筛选值，默认仅保留筛选值 */
            exclude?: boolean;
            /** @description 等值筛选字段 */
            field: string;
            /**
             * Format: int32
             * @description 本次行数上限
             */
            limit: number;
            /** @description 读取标识 */
            requestId: string;
            /** @description 需要重试的原运行标识 */
            retryOf: string;
            /**
             * Format: int64
             * @description 定义版本
             */
            revision: number;
            /**
             * @description 排序方向
             * @enum {string}
             */
            sortDirection?: "ASC" | "DESC";
            /** @description 排序字段 */
            sortField?: string;
            /** @description 匹配值 */
            value: string;
        };
        /** @description 编辑数据集元数据 */
        DatasetReleaseVO: {
            /** @description 分类 */
            category: string;
            /** @description 用途说明 */
            description: string;
            /** @description 字段口径 */
            fields: components["schemas"]["DatasetFieldVO"][];
            /** @description 管道标识 */
            flowId: string;
            /** @description 一行代表什么 */
            grain: string;
            /** @description 数据集名称 */
            name: string;
            /**
             * Format: int64
             * @description 管道版本
             */
            release: number;
            /**
             * Format: int64
             * @description 目录并发版本
             */
            version: number;
        };
        /** @description 读取记录 */
        DatasetRunVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 执行标识 */
            id: string;
            /** @description 读取用途 */
            purpose: string;
            /** @description 质量摘要或错误码 */
            report: string;
            /** @description 原运行标识 */
            retryOf: string;
            /**
             * Format: int64
             * @description 定义版本
             */
            revision: number;
            /**
             * Format: int32
             * @description 返回行数
             */
            rowCount: number;
            /** @description 读取范围 */
            scope: string;
            /**
             * Format: date-time
             * @description 读取时间
             */
            startedAt: string;
            /** @description 状态 */
            status: string;
            /** @description 是否截断 */
            truncated: boolean;
        };
        /** @description 数据集目录项 */
        DatasetSummaryVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 所属分类 */
            category: string;
            /**
             * Format: int64
             * @description 当前定义版本
             */
            currentVersion: number;
            /** @description 用途说明 */
            description: string;
            /** @description 一行代表的业务含义 */
            grain: string;
            /** @description 标识 */
            id: string;
            /**
             * Format: int64
             * @description 最近部署版本
             */
            latestVersion: number;
            /** @description 名称 */
            name: string;
            /** @description 数据集对应的管道输出节点 */
            outputId?: string;
            /** @description 负责人 */
            owner: string;
            /**
             * Format: int64
             * @description 并发版本
             */
            version: number;
        };
        /** @description 不可变定义版本摘要 */
        DatasetVersionVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 管道名 */
            flowName: string;
            /**
             * Format: date-time
             * @description 部署时间
             */
            publishedAt: string;
            /**
             * Format: int64
             * @description 管道版本
             */
            release: number;
            /**
             * Format: int64
             * @description 版本号
             */
            revision: number;
        };
        /** @description 删除原始表登记请求 */
        DeleteRawTableVO: {
            /**
             * Format: int64
             * @description 原始表版本
             */
            version: number;
        };
        /** @description 删除文件请求 */
        DeleteSourceFileVO: {
            /**
             * Format: int64
             * @description 原件版本
             */
            version: number;
        };
        /** @description 批量删除接入文件 */
        DeleteSourceFilesVO: {
            /** @description 选中的文件 */
            files: components["schemas"]["SourceFileVersionVO"][];
        };
        /** @description 删除空目录 */
        DeleteSourceFolderVO: {
            /**
             * Format: int64
             * @description 当前版本
             */
            version: number;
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
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
            /** @description 本地身份记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 展示名 */
            displayName: string;
            /** @description 当前启用状态 */
            enabled: boolean;
            /** @description 稳定用户ID */
            id: string;
            /** @description 登录名 */
            username: string;
        };
        /** @description 启用接入应用 */
        EnableMachineVO: {
            /** @description 客户端标识 */
            clientId: string;
            /**
             * Format: int64
             * @description 当前版本
             */
            version: number;
        };
        /** @description 飞书登录入口 */
        FeishuLoginVO: {
            /** @description 飞书授权页地址 */
            authorizationUrl: string;
            /** @description 当前登录标识 */
            loginId: string;
        };
        /** @description 管道详情 */
        FlowDetailVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 说明 */
            description: string;
            /** @description 管道标识 */
            id: string;
            /** @description 名称 */
            name: string;
            /** @description 规则节点 */
            nodes: components["schemas"]["FlowNodeVO"][];
            /**
             * Format: int64
             * @description 最新部署版本，未部署为零
             */
            publishedVersion: number;
            /**
             * Format: int64
             * @description 保存版本
             */
            version: number;
        };
        /** @description 列、常量或带有序参数的函数。 */
        FlowExpressionVO: {
            /** @description 函数参数 */
            args?: components["schemas"]["FlowExpressionVO"][];
            /** @description 运算名 */
            op: string;
            /** @description 列名、参数名、复用来源或常量 */
            value?: string;
        };
        /** @description 输出字段 */
        FlowFieldVO: {
            /** @description 字段名 */
            name: string;
            /** @description 来源 */
            origin: string;
            /** @description 字段类型 */
            type: string;
        };
        /** @description 质量问题 */
        FlowIssueVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /**
             * Format: date-time
             * @description 发现时间
             */
            createdAt: string;
            /** @description 问题标识 */
            id: string;
            /** @description 规则节点 */
            nodeId: string;
            /** @description 受控原因 */
            reason: string;
            /**
             * Format: int64
             * @description 出错版本
             */
            release: number;
            /** @description 原运行标识 */
            runId: string;
        };
        /** @description Use LLM 节点配置 */
        FlowLlmVO: {
            /** @description 模型标识 */
            model: string;
            /** @description 文本处理指令 */
            prompt: string;
            /** @description 提供商标识 */
            providerId: string;
            /**
             * Format: int64
             * @description 提供商版本
             */
            version: number;
        };
        /** @description 状态映射、关联键对或输出字段映射 */
        FlowMappingVO: {
            /** @description 原编码、左侧键或上游字段 */
            from: string;
            /** @description 目标编码、右侧键或输出字段名 */
            to: string;
        };
        /** @description 清洗图节点，输入顺序决定左右表 */
        FlowNodeVO: {
            /** @description 规则字段 */
            field?: string;
            /** @description 选择的列 */
            fields?: string[];
            /** @description 画布唯一节点标识 */
            id: string;
            /** @description 输入节点列表 */
            inputs: string[];
            /** @description 分组或去重键 */
            keys?: string[];
            /** @description 规则类型 */
            kind: string;
            /** @description 画布显示名称 */
            label?: string;
            /** @description 模型配置 */
            llm?: components["schemas"]["FlowLlmVO"];
            /** @description 状态映射、关联键对或有序输出字段，输出节点未配置时沿用上游全部字段 */
            mapping?: components["schemas"]["FlowMappingVO"][];
            /** @description 选定的操作符 */
            operator?: string;
            /** @description 关联或计算字段 */
            other?: string;
            /** @description 图内可共享的参数 */
            parameters?: components["schemas"]["FlowParameterVO"][];
            /** @description 关联保留的右表列 */
            rightFields?: string[];
            /** @description 来源标识 */
            sourceId?: string;
            /** @description 有序转换步骤或拆分条件 */
            steps?: components["schemas"]["FlowStepVO"][];
            /** @description 原始表标识 */
            tableId?: string;
            /** @description 输出名或前缀 */
            target?: string;
            /** @description 常量或处置策略 */
            value?: string;
            /**
             * Format: double
             * @description 画布横坐标
             */
            x: number;
            /**
             * Format: double
             * @description 画布纵坐标
             */
            y: number;
        };
        /** @description 按节点区分的部署输出 */
        FlowOutputVO: {
            /** @description 输出列 */
            fields: components["schemas"]["FlowFieldVO"][];
            /** @description 数据集名称 */
            name: string;
            /** @description 输出节点标识 */
            nodeId: string;
        };
        /** @description 管道内的命名参数。 */
        FlowParameterVO: {
            /** @description 参数名 */
            name: string;
            /** @description 文本、数字或布尔类型 */
            type: string;
            /** @description 参数值 */
            value: string;
        };
        /** @description 编译或试跑目标 */
        FlowPreviewRequestVO: {
            /** @description 目标节点，省略时取输出 */
            nodeId?: string;
            /** @description 规则及布局 */
            nodes: components["schemas"]["FlowNodeVO"][];
        };
        /** @description 结构分析与有界试跑结果 */
        FlowPreviewVO: {
            /** @description 可逐行对照时的输入结构 */
            beforeFields: components["schemas"]["FlowFieldVO"][];
            /** @description 同次读取的输入行 */
            beforeRows: (string | null)[][];
            /** @description 输出结构 */
            fields: components["schemas"]["FlowFieldVO"][];
            /**
             * Format: int32
             * @description 样例命中条数
             */
            hits: number;
            /** @description 质量提示 */
            issues: string[];
            /**
             * Format: date-time
             * @description 分析或读取时间
             */
            readAt: string;
            /** @description 试跑行 */
            rows: (string | null)[][];
            /** @description 参数化查询 */
            sql: string;
            /** @description 样例是否截断 */
            truncated: boolean;
        };
        /** @description 转换路径中的单个操作。 */
        FlowStepVO: {
            /** @description 列计算或条件 */
            expression?: components["schemas"]["FlowExpressionVO"];
            /** @description 输入列或复用路径的节点标识 */
            field?: string;
            /** @description 列选择或分区键 */
            fields?: string[];
            /** @description 变换种类 */
            kind: string;
            /** @description 聚合或窗口函数 */
            operator?: string;
            /** @description 输出列或固定透视值 */
            target?: string;
        };
        /** @description 管道摘要 */
        FlowSummaryVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 说明 */
            description: string;
            /** @description 管道标识 */
            id: string;
            /** @description 名称 */
            name: string;
            /**
             * Format: int64
             * @description 最新部署版本，未部署为零
             */
            publishedVersion: number;
            /**
             * Format: int64
             * @description 保存版本
             */
            version: number;
        };
        /** @description 管道版本校验 */
        FlowVersionVO: {
            /**
             * Format: int64
             * @description 预期保存版本
             */
            version: number;
        };
        /** @description 经 PG 核验的路径节点 */
        GraphNodeVO: {
            /** @description 对象标识 */
            id: string;
            /** @description 当前可见标题 */
            title: string;
            /** @description 对象类型标识 */
            typeId: string;
        };
        /** @description 按行走顺序返回的三个关联及四个对象 */
        GraphPathVO: {
            /** @description 关联实例标识 */
            edgeIds: string[];
            /** @description 授权对象 */
            nodes: components["schemas"]["GraphNodeVO"][];
        };
        /** @description 当前负责人范围内的图库状态 */
        GraphProjectionVO: {
            /** @description 是否已启用 */
            enabled: boolean;
            /**
             * Format: int64
             * @description 待确认事件数
             */
            pending: number;
            /** @description 投影状态 DISABLED、BUILDING、READY、LAGGING、FAILED 或 UNAVAILABLE */
            status: string;
            /**
             * Format: date-time
             * @description 最近确认时间，可空
             */
            updatedAt?: string | null;
        };
        /** @description 限定三跳关联类型与方向的查询 */
        GraphQueryVO: {
            /** @description 按行走顺序指定的三个关联类型 */
            linkTypeIds: string[];
            /**
             * Format: int32
             * @description 页码，从一开始
             */
            page: number;
            /**
             * Format: int32
             * @description 每页数量
             */
            pageSize: number;
            /** @description 每一跳是否反向 */
            reverse: boolean[];
            /** @description 起点对象标识 */
            startId: string;
        };
        /** @description 终点去重后的三跳查询页 */
        GraphResultVO: {
            /** @description 当前页每个终点的一条代表路径 */
            paths: components["schemas"]["GraphPathVO"][];
            /** @description 实际查询计划 POSTGRESQL 或 NEO4J */
            plan: string;
            /**
             * Format: int64
             * @description 不同终点数量
             */
            total: number;
        };
        /** @description 提供已验证身份的最小目录投影，不保存凭据。 */
        IdentityVO: {
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
        /** @description 双向关联及端点映射 */
        LinkDefinitionVO: {
            /** @description 关联属性编码到外键端属性或数据集列的映射 */
            attributes: {
                [key: string]: string;
            };
            /** @description 端点基数 */
            cardinality: string;
            /** @description 关联 API 名称 */
            code: string;
            /** @description 关联数据集标识，外键模式为空串 */
            datasetId: string;
            /** @description 关联说明 */
            description: string;
            /** @description 从来源到目标的名称 */
            forwardName: string;
            /** @description FOREIGN_KEY 或 DATASET */
            mode: string;
            /** @description 从目标到来源的名称 */
            reverseName: string;
            /**
             * Format: int64
             * @description 数据集定义版本，外键模式为零
             */
            revision: number;
            /** @description 来源属性或关联数据集列 */
            sourceField: string;
            /** @description 来源对象类型 */
            sourceTypeId: string;
            /** @description 目标属性或关联数据集列 */
            targetField: string;
            /** @description 目标对象类型 */
            targetTypeId: string;
        };
        /** @description 双向关联实例与业务有效区间 */
        LinkInstanceVO: {
            /** @description 记录审计信息 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 正向名称 */
            forwardName: string;
            /** @description 关联实例标识 */
            id: string;
            /** @description 关联属性 */
            properties: {
                [key: string]: string;
            };
            /**
             * Format: int64
             * @description 写入时的关联类型版本
             */
            release: number;
            /** @description 反向名称 */
            reverseName: string;
            /** @description 建立此关系的运行 */
            runId: string;
            /** @description 来源对象标识 */
            sourceId: string;
            /** @description 来源对象标题 */
            sourceTitle: string;
            /** @description 来源类型标识 */
            sourceTypeId: string;
            /** @description 目标对象标识 */
            targetId: string;
            /** @description 目标对象标题 */
            targetTitle: string;
            /** @description 目标类型标识 */
            targetTypeId: string;
            /** @description 关联类型标识 */
            typeId: string;
            /**
             * Format: date-time
             * @description 生效时间
             */
            validFrom: string;
            /**
             * Format: date-time
             * @description 失效时间，可空
             */
            validTo?: string | null;
            /**
             * Format: int64
             * @description 实例并发版本
             */
            version: number;
        };
        /** @description 关联实例同步参数 */
        LinkSyncRequestVO: {
            /** @description 仅比较差异 */
            preview: boolean;
            /** @description 本次幂等请求号 */
            runId: string;
            /**
             * Format: int64
             * @description 固定的关联类型版本
             */
            version: number;
        };
        /** @description 关联同步与匹配报告 */
        LinkSyncRunVO: {
            /** @description 记录审计信息 */
            audit: components["schemas"]["RecordAuditDTO"];
            /**
             * Format: int32
             * @description 新建数量
             */
            created: number;
            /**
             * Format: int32
             * @description 终止数量
             */
            ended: number;
            /**
             * Format: date-time
             * @description 结束时间，可空
             */
            finishedAt?: string | null;
            /** @description 运行标识 */
            id: string;
            /** @description 断链及质量诊断 */
            issues: string[];
            /**
             * Format: int32
             * @description 有效匹配数
             */
            matched: number;
            /** @description 仅比较差异 */
            preview: boolean;
            /**
             * Format: int64
             * @description 关联版本
             */
            release: number;
            /**
             * Format: date-time
             * @description 启动时间
             */
            startedAt: string;
            /** @description 运行状态 */
            status: string;
            /** @description 关联类型标识 */
            typeId: string;
        };
        /** @description 关联类型版本 */
        LinkTypeVO: {
            /** @description 记录审计信息 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 映射与基数 */
            definition: components["schemas"]["LinkDefinitionVO"];
            /** @description 关联类型标识 */
            id: string;
            /** @description 来源类型名称 */
            sourceTypeName: string;
            /** @description 目标类型名称 */
            targetTypeName: string;
            /**
             * Format: int64
             * @description 定义版本
             */
            version: number;
        };
        /** @description 关联类型写入参数 */
        LinkTypeWriteVO: {
            /** @description 关联定义 */
            definition: components["schemas"]["LinkDefinitionVO"];
            /**
             * Format: int64
             * @description 期望版本，新建为零
             */
            version: number;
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
        ListResponseCatalogVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["CatalogVO"][];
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
        ListResponseDataSourceTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DataSourceTypeVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseDatasetRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DatasetRunVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseDatasetSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["DatasetSummaryVO"][];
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
        ListResponseFlowOutputVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["FlowOutputVO"][];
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
        ListResponseReviewerVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["ReviewerVO"][];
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
        ListResponseSourceFolderVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceFolderVO"][];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含列表数据的响应 */
        ListResponseSourceMetadataVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SourceMetadataVO"][];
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
        /** @description LLM 提供商 */
        LlmProviderVO: {
            /** @description 操作记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 是否启用 */
            enabled?: boolean;
            /** @description 完整模型接口地址 */
            endpoint?: string;
            /** @description 提供商标识 */
            id?: string;
            /** @description 是否已设置密钥 */
            keyConfigured?: boolean;
            /** @description 可用模型 */
            models?: string[];
            /** @description 显示名称 */
            name?: string;
            /** @description 模板标识，空值为自定义 */
            preset?: string | null;
            /**
             * Format: int64
             * @description 配置版本
             */
            version?: number;
        };
        /** @description 块参数 */
        LogicArgumentVO: {
            /**
             * @description 引用或常量类型
             * @enum {string}
             */
            kind: "REF" | "STRING" | "NUMBER" | "BOOLEAN" | "DATE" | "NUMBER_LIST" | "STRING_LIST";
            /** @description 引用名称或常量文本 */
            value: string;
        };
        /** @description 函数测试结论 */
        LogicAssertionVO: {
            /** @description 实际值 */
            actual: string;
            /** @description 校验结论 */
            message: string;
            /** @description 用例名 */
            name: string;
            /** @description 是否通过 */
            passed: boolean;
        };
        /** @description 计算块 */
        LogicBlockVO: {
            /** @description 有序参数 */
            arguments: components["schemas"]["LogicArgumentVO"][];
            /** @description 计算结果名称 */
            name: string;
            /**
             * @description 运算类型
             * @enum {string}
             */
            operator: "VALUE" | "ADD" | "SUBTRACT" | "MULTIPLY" | "DIVIDE" | "MIN" | "MAX" | "ROUND" | "DAYS_BETWEEN" | "ADD_DAYS" | "EQ" | "GT" | "GTE" | "LT" | "LTE" | "AND" | "OR" | "NOT" | "IF" | "CONCAT" | "UPPER" | "LOWER" | "TRIM" | "FILTER_GT" | "FILTER_GTE" | "FILTER_LT" | "FILTER_LTE" | "FILTER_EQ" | "COUNT" | "SUM" | "AVERAGE";
        };
        /** @description 函数定义 */
        LogicDefinitionVO: {
            /** @description 有序计算块 */
            blocks: components["schemas"]["LogicBlockVO"][];
            /** @description 函数 API 名称 */
            code: string;
            /** @description 函数说明 */
            description: string;
            /** @description 输入参数 */
            inputs: components["schemas"]["LogicInputVO"][];
            /** @description 显示名称 */
            name: string;
            /**
             * @description 返回类型
             * @enum {string}
             */
            outputType: "STRING" | "NUMBER" | "BOOLEAN" | "DATE" | "NUMBER_LIST" | "STRING_LIST";
            /** @description 测试用例 */
            tests: components["schemas"]["LogicTestVO"][];
        };
        /** @description 函数详情 */
        LogicDetailVO: {
            /** @description 函数定义 */
            definition: components["schemas"]["LogicDefinitionVO"];
            /** @description 函数摘要 */
            summary: components["schemas"]["LogicSummaryVO"];
        };
        /** @description 调用已发布的函数 */
        LogicExecuteVO: {
            /** @description 输入名称与类型化文本值 */
            inputs: {
                [key: string]: string;
            };
            /**
             * Format: int64
             * @description 不可变发布版本
             */
            release: number;
        };
        /** @description 函数输入 */
        LogicInputVO: {
            /** @description 输入说明 */
            description: string;
            /** @description 输入名称 */
            name: string;
            /**
             * @description 输入类型
             * @enum {string}
             */
            type: "STRING" | "NUMBER" | "BOOLEAN" | "DATE" | "NUMBER_LIST" | "STRING_LIST";
        };
        /** @description 草稿试算请求 */
        LogicPreviewVO: {
            /** @description 编辑器中待验证的草稿 */
            definition: components["schemas"]["LogicDefinitionVO"];
            /** @description 输入名称与类型化文本值 */
            inputs: {
                [key: string]: string;
            };
            /**
             * Format: int64
             * @description 当前草稿版本
             */
            version: number;
        };
        /** @description 函数执行结果 */
        LogicResultVO: {
            /** @description 测试断言 */
            assertions: components["schemas"]["LogicAssertionVO"][];
            /** @description 运行摘要 */
            run: components["schemas"]["LogicRunVO"];
            /** @description 试算步骤 */
            steps: components["schemas"]["LogicStepVO"][];
            /** @description 输出值或空串 */
            value: string;
        };
        /** @description 函数运行摘要 */
        LogicRunVO: {
            /** @description 执行人和时间 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 可信调用入口 */
            caller: string;
            /**
             * Format: int64
             * @description 执行耗时（微秒）
             */
            elapsedUs: number;
            /** @description 函数标识 */
            functionId: string;
            /** @description 运行标识 */
            id: string;
            /** @description 结果摘要 */
            message: string;
            /** @description 执行方式 */
            mode: string;
            /**
             * Format: int64
             * @description 发布版本，试算和测试为零
             */
            release: number;
            /** @description 执行状态 */
            status: string;
            /**
             * Format: int64
             * @description 草稿基线版本
             */
            version: number;
        };
        /** @description 计算步骤结果 */
        LogicStepVO: {
            /**
             * Format: int64
             * @description 计算耗时（微秒）
             */
            elapsedUs: number;
            /** @description 步骤名称 */
            name: string;
            /** @description 结果类型 */
            type: string;
            /** @description 结果文本 */
            value: string;
        };
        /** @description 函数摘要 */
        LogicSummaryVO: {
            /** @description 记录审计信息 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 存在未发布变动 */
            changed: boolean;
            /** @description 函数 API 名称 */
            code: string;
            /** @description 函数说明 */
            description: string;
            /** @description 函数标识 */
            id: string;
            /** @description 显示名称 */
            name: string;
            /** @description 负责人 */
            owner: string;
            /**
             * Format: int64
             * @description 发布序号，零表示未发布
             */
            release: number;
            /**
             * Format: int64
             * @description 工作定义版本
             */
            version: number;
        };
        /** @description 运行草稿测试 */
        LogicTestRequestVO: {
            /** @description 编辑器中待验证的草稿 */
            definition: components["schemas"]["LogicDefinitionVO"];
            /**
             * Format: int64
             * @description 当前草稿版本
             */
            version: number;
        };
        /** @description 函数测试用例 */
        LogicTestVO: {
            /** @description 期望结果 */
            expected: string;
            /** @description 输入名称和测试值 */
            inputs: {
                [key: string]: string;
            };
            /** @description 用例名称 */
            name: string;
        };
        /** @description 指定操作版本 */
        LogicVersionVO: {
            /**
             * Format: int64
             * @description 当前工作定义版本
             */
            version: number;
        };
        /** @description 保存函数工作定义 */
        LogicWriteVO: {
            /** @description 函数工作定义 */
            definition: components["schemas"]["LogicDefinitionVO"];
            /**
             * Format: int64
             * @description 工作定义版本，创建时为零
             */
            version: number;
        };
        /** @description 应用接入配置 */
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
        /** @description 接入应用客户端候选 */
        MachineClientOptionsVO: {
            /** @description 可选客户端标识 */
            clientIds: string[];
            /** @description 是否还有下一页目录 */
            hasMore: boolean;
        };
        /** @description 接入应用角色候选 */
        MachineRoleVO: {
            /** @description 不可选择的原因 */
            disabledReason?: string | null;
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
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 是否显示导航，不作为授权开关 */
            enabled: boolean;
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
            /** @description 站内绝对路由，应用和目录为空 */
            routePath: string | null;
            /**
             * Format: int32
             * @description 同级排序值
             */
            sortOrder: number;
        };
        /** @description 模型选项 */
        ModelChoiceVO: {
            /** @description 提供商标识 */
            id?: string;
            /** @description 模型标识列表 */
            models?: string[];
            /** @description 提供商名称 */
            name?: string;
            /**
             * Format: int64
             * @description 配置版本
             */
            version?: number;
        };
        /** @description 查询兼容接口的模型目录 */
        ModelLookupVO: {
            /** @description 本次查询的密钥 */
            apiKey?: string;
            /** @description 不使用已保存密钥 */
            clearApiKey?: boolean;
            /** @description 服务地址 */
            endpoint: string;
            /**
             * Format: int64
             * @description 编辑前的版本，新建时为零
             */
            version: number;
        };
        /** @description 服务商模板 */
        ModelPresetVO: {
            /** @description 模型接口地址 */
            endpoint?: string;
            /** @description 模板标识 */
            id?: string;
            /** @description 候选模型 */
            models?: string[];
            /** @description 名称 */
            name?: string;
        };
        /** @description 已读配置版本 */
        ModelVersionVO: {
            /**
             * Format: int64
             * @description 预期配置版本
             */
            version: number;
        };
        /** @description 移动接入文件 */
        MoveSourceFilesVO: {
            /** @description 选中的文件 */
            files: components["schemas"]["SourceFileVersionVO"][];
            /** @description 目标目录，根目录为空 */
            folderId?: string | null;
        };
        /** @description 表示执行层所需的只读导航配置投影。 */
        NavigationItemDTO: {
            /** @description 页面读取权限，目录为空 */
            accessPermissionCode: string | null;
            /** @description 导航启用状态 */
            enabled: boolean;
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
            /** @description 站内绝对路由，应用和目录为空 */
            routePath: string | null;
            /**
             * Format: int32
             * @description 同级排序值
             */
            sortOrder: number;
        };
        /** @description 站内消息接收偏好 */
        NotificationPreferencesVO: {
            /** @description 接收自动化通知，未传时保留原值 */
            automation?: boolean;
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
        /** @description 对象集合分组统计条件 */
        ObjectAggregateVO: {
            /** @description 行和可选列的属性编码 */
            dimensions: string[];
            /** @description 聚合数值属性，计数时留空 */
            measure: string;
            /**
             * @description 聚合方法
             * @enum {string}
             */
            operator: "COUNT" | "SUM" | "AVG" | "MIN" | "MAX";
            /** @description 集合范围，统计不受分页限制 */
            query: components["schemas"]["ObjectQueryVO"];
        };
        /** @description 分组统计结果 */
        ObjectBucketVO: {
            /**
             * Format: int64
             * @description 分组对象总数
             */
            count: number;
            /** @description 行和可选列标签 */
            keys: string[];
            /** @description 精确数值文本，无数据时为空串 */
            value: string;
        };
        /** @description 对象属性、映射来源和最近一百次变更 */
        ObjectDetailVO: {
            /** @description 数据集标识 */
            datasetId: string;
            /** @description 实例写入时的映射 */
            definition: components["schemas"]["ObjectTypeDefinitionVO"];
            /** @description 变更记录 */
            events: components["schemas"]["ObjectEventVO"][];
            /** @description 对象实例 */
            instance: components["schemas"]["ObjectInstanceVO"];
            /** @description 数据集读取运行 */
            readId: string;
            /**
             * Format: int64
             * @description 数据集版本
             */
            revision: number;
        };
        /** @description 实例变更历史 */
        ObjectEventVO: {
            /**
             * Format: date-time
             * @description 发生时间
             */
            createdAt: string;
            /** @description 执行人 */
            creator: string;
            /** @description 变更类型 */
            kind: string;
            /** @description 同步运行 */
            runId: string;
            /**
             * Format: int64
             * @description 实例版本
             */
            version: number;
        };
        /** @description 单个对象属性筛选条件 */
        ObjectFilterVO: {
            /** @description 比较方式 EQ、CONTAINS、GT、LT 或 EMPTY */
            operator: string;
            /** @description 属性 API 名称 */
            property: string;
            /** @description 比较值，判断空值时传空串 */
            value: string;
        };
        /** @description 最近成功提交的对象实例 */
        ObjectInstanceVO: {
            /** @description 审计信息 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 业务主键 */
            businessKey: string;
            /** @description 是否待删除 */
            deletionCandidate: boolean;
            /** @description 内部对象标识 */
            id: string;
            /** @description 按属性 API 名称索引的非空值 */
            properties: {
                [key: string]: string;
            };
            /**
             * Format: int64
             * @description 对应的对象类型版本
             */
            release: number;
            /** @description 最近变更的同步运行 */
            runId: string;
            /** @description 对象标题 */
            title: string;
            /**
             * Format: int64
             * @description 对象版本
             */
            version: number;
        };
        /** @description 映射试跑结果，样例行不落盘 */
        ObjectMappingPreviewVO: {
            /** @description 映射后属性 API 名称 */
            fields: string[];
            /** @description 映射和质量问题 */
            issues: string[];
            /**
             * Format: date-time
             * @description 读取时间
             */
            readAt: string;
            /** @description 按属性顺序排列的样例，单元格可为空值 */
            rows: (string | null)[][];
            /** @description 生成的JSON结构定义 */
            schema: string;
            /** @description 是否截断 */
            truncated: boolean;
        };
        /** @description 对象属性定义及来源 */
        ObjectPropertyVO: {
            /** @description 属性 API 名称 */
            code: string;
            /** @description 默认值文本，空串表示未设置 */
            defaultValue: string;
            /** @description 属性说明 */
            description: string;
            /**
             * @description 展示方式
             * @enum {string}
             */
            display: "TEXT" | "BADGE" | "NUMBER" | "DATE" | "HIDDEN";
            /** @description 数据集字段名，非来源属性留空 */
            field: string;
            /** @description 是否声明查询索引 */
            indexed: boolean;
            /** @description 属性名称 */
            name: string;
            /** @description 枚举候选值 */
            options: string[];
            /**
             * Format: int32
             * @description 小数总精度
             */
            precision: number;
            /** @description 受控引用目标类型标识，非引用属性留空 */
            referenceTypeId: string;
            /** @description 是否必填 */
            required: boolean;
            /**
             * Format: int32
             * @description 小数位数
             */
            scale: number;
            /**
             * @description 属性来源
             * @enum {string}
             */
            source: "DATASET" | "ACTION" | "RULE";
            /**
             * @description 属性类型
             * @enum {string}
             */
            type: "STRING" | "BOOLEAN" | "INTEGER" | "DECIMAL" | "DATE" | "DATETIME" | "ENUM" | "REFERENCE";
            /** @description 单位 */
            unit: string;
        };
        /** @description 按类型查询对象实例 */
        ObjectQueryVO: {
            /** @description 是否倒序 */
            descending: boolean;
            /** @description 先对同类型对象做集合运算，再应用主查询条件并分页 */
            expression?: components["schemas"]["ObjectSetStepVO"][];
            /** @description 同时满足的属性条件 */
            filters: components["schemas"]["ObjectFilterVO"][];
            /** @description 在当前集合中进一步搜索 */
            keyword?: string;
            /**
             * Format: int32
             * @description 页码
             */
            page: number;
            /**
             * Format: int32
             * @description 每页行数
             */
            pageSize: number;
            /** @description 搜索关键字 */
            search: string;
            /** @description 排序属性，为空按更新时间 */
            sort: string;
        };
        /** @description 对象定时同步设置 */
        ObjectScheduleVO: {
            /**
             * Format: int32
             * @description 执行间隔分钟数，零表示关闭
             */
            intervalMinutes: number;
            /** @description 最近执行结果 */
            lastResult: string;
            /**
             * Format: date-time
             * @description 下次执行时间，可空
             */
            nextRun?: string | null;
            /**
             * Format: int64
             * @description 固定对象类型版本
             */
            release: number;
            /**
             * Format: int64
             * @description 计划并发版本
             */
            version: number;
        };
        /** @description 变更对象同步计划 */
        ObjectScheduleWriteVO: {
            /**
             * Format: int32
             * @description 零关闭或十五至一万零八十分钟
             */
            intervalMinutes: number;
            /**
             * Format: int64
             * @description 生效对象类型版本
             */
            release: number;
            /**
             * Format: int64
             * @description 计划并发版本
             */
            version: number;
        };
        /** @description 对象集合运算步骤 */
        ObjectSetStepVO: {
            /** @description 当前集合的筛选条件 */
            filters: components["schemas"]["ObjectFilterVO"][];
            /** @description 选择的实例标识，省略时不限制，空数组表示空集合 */
            ids?: string[];
            /**
             * @description MATCH 建立基础集合，其他算子依次组合左、右集合
             * @enum {string}
             */
            operator: "MATCH" | "INTERSECT" | "UNION" | "SUBTRACT";
            /** @description 当前集合关键字 */
            search: string;
        };
        /** @description 对象同步执行参数 */
        ObjectSyncRequestVO: {
            /** @description 仅预览差异，实际同步将重新读取 */
            preview: boolean;
            /**
             * Format: int64
             * @description 当前类型版本
             */
            release: number;
            /** @description 重试来源 UUID，首次为空串 */
            retryOf: string;
            /** @description 运行 UUID */
            runId: string;
        };
        /** @description 对象同步运行与差异汇总 */
        ObjectSyncRunVO: {
            /** @description 运行审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /**
             * Format: int32
             * @description 新增对象数
             */
            created: number;
            /** @description 逻辑数据集标识 */
            datasetId: string;
            /**
             * Format: date-time
             * @description 运行结束时间
             */
            finishedAt?: string | null;
            /** @description 同步运行标识 */
            id: string;
            /** @description 质量问题或失败原因，最多二十条 */
            issues: string[];
            /**
             * Format: int32
             * @description 新标记为待删除的对象数
             */
            missing: number;
            /** @description 仅试算，不改变对象 */
            preview: boolean;
            /** @description 分配给数据集读取的标识 */
            readId: string;
            /**
             * Format: int64
             * @description 对象类型与映射发布版本
             */
            release: number;
            /** @description 原失败或取消运行标识，首次为空串 */
            retryOf: string;
            /**
             * Format: int64
             * @description 数据集版本
             */
            revision: number;
            /**
             * Format: date-time
             * @description 开始读取时间
             */
            startedAt: string;
            /**
             * @description 运行状态
             * @enum {string}
             */
            status: "RUNNING" | "SUCCEEDED" | "FAILED" | "CANCELLED";
            /** @description 对象类型标识 */
            typeId: string;
            /**
             * Format: int32
             * @description 未改变的来源对象数
             */
            unchanged: number;
            /**
             * Format: int32
             * @description 变化或恢复对象数
             */
            updated: number;
        };
        /** @description 对象类型删除条件 */
        ObjectTypeChangeVO: {
            /**
             * Format: int64
             * @description 并发版本
             */
            version: number;
        };
        /** @description 对象类型工作定义及固定版本映射 */
        ObjectTypeDefinitionVO: {
            /** @description 对象类型 API 名称 */
            code: string;
            /** @description 图标颜色 */
            color: string;
            /** @description 绑定的数据集标识，空串表示无绑定 */
            datasetId: string;
            /** @description 计划停用日期 */
            deprecationDate: string;
            /** @description 弃用原因 */
            deprecationReason: string;
            /** @description 类型说明 */
            description: string;
            /** @description 图标名 */
            icon: string;
            /** @description 唯一业务标识属性 API 名称 */
            identity: string[];
            /** @description 类型名称 */
            name: string;
            /** @description 显示复数名 */
            pluralName: string;
            /** @description 有序属性定义 */
            properties: components["schemas"]["ObjectPropertyVO"][];
            /** @description 替代类型标识 */
            replacementId: string;
            /**
             * Format: int64
             * @description 固定数据集定义版本，零表示无绑定
             */
            revision: number;
            /**
             * @description 类型状态
             * @enum {string}
             */
            status: "EXPERIMENTAL" | "ACTIVE" | "DEPRECATED";
            /** @description 标题属性 API 名称 */
            titleProperty: string;
            /**
             * @description 展示级别
             * @enum {string}
             */
            visibility: "PROMINENT" | "NORMAL" | "HIDDEN";
        };
        /** @description 对象类型详情与版本记录 */
        ObjectTypeDetailVO: {
            /** @description 类型定义 */
            definition: components["schemas"]["ObjectTypeDefinitionVO"];
            /** @description 当前引用该类型的资源说明 */
            references: string[];
            /**
             * Format: int64
             * @description 当前查看的版本，零表示当前版本
             */
            release: number;
            /** @description 目录摘要 */
            summary: components["schemas"]["ObjectTypeSummaryVO"];
            /** @description 最近保存记录 */
            versions: components["schemas"]["ObjectTypeVersionVO"][];
        };
        /** @description 对象类型目录摘要 */
        ObjectTypeSummaryVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 对象类型 API 名称 */
            code: string;
            /** @description 图标颜色 */
            color: string;
            /** @description 类型说明 */
            description: string;
            /** @description 图标名 */
            icon: string;
            /** @description 类型标识 */
            id: string;
            /** @description 类型名称 */
            name: string;
            /** @description 负责人显示名 */
            owner: string;
            /**
             * Format: int64
             * @description 当前生效版本
             */
            publishedVersion: number;
            /**
             * @description 类型状态
             * @enum {string}
             */
            status: "EXPERIMENTAL" | "ACTIVE" | "DEPRECATED";
            /**
             * Format: int64
             * @description 并发版本
             */
            version: number;
            /**
             * @description 展示级别
             * @enum {string}
             */
            visibility: "PROMINENT" | "NORMAL" | "HIDDEN";
        };
        /** @description 不可变对象类型版本摘要 */
        ObjectTypeVersionVO: {
            /** @description 记录审计信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 保存时绑定的数据集标识，空串表示无绑定 */
            datasetId: string;
            /**
             * Format: date-time
             * @description 保存时间
             */
            publishedAt: string;
            /**
             * Format: int64
             * @description 类型保存版本
             */
            release: number;
            /**
             * Format: int64
             * @description 固定数据集定义版本，零表示无绑定
             */
            revision: number;
        };
        /** @description 对象类型保存和试跑请求 */
        ObjectTypeWriteVO: {
            /** @description 对象类型定义 */
            definition: components["schemas"]["ObjectTypeDefinitionVO"];
            /**
             * Format: int64
             * @description 并发版本，新建时为零
             */
            version: number;
        };
        /** @description 在线文档内容 */
        OnlineDocumentContentVO: {
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 原始文档的 Base64 编码 */
            contentBase64: string;
            /** @description 已验证的媒体类型 */
            contentType: string;
            /**
             * Format: date-time
             * @description 远程读取时间
             */
            fetchedAt: string;
            /** @description 内容 SHA-256 */
            sha256: string;
            /**
             * Format: int32
             * @description 原始字节数
             */
            size: number;
        };
        /** @description 在线文档同步摘要 */
        OnlineDocumentRecordVO: {
            /** @description 发起人 */
            actor: string;
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 是否更新快照 */
            changed: boolean;
            /** @description 媒体类型，失败时为空 */
            contentType: string;
            /**
             * Format: int64
             * @description 用时毫秒
             */
            elapsedMs: number;
            /** @description 同步记录标识 */
            id: string;
            /** @description 受控结果说明 */
            message: string;
            /** @description 是否定时同步 */
            scheduled: boolean;
            /** @description 内容 SHA-256，失败时为空 */
            sha256: string;
            /**
             * Format: int32
             * @description 原始字节数
             */
            size: number;
            /**
             * Format: int64
             * @description 来源配置版本
             */
            sourceVersion: number;
            /** @description 是否成功 */
            success: boolean;
            /**
             * Format: date-time
             * @description 记录时间
             */
            syncedAt: string;
        };
        /** @description 提供统一操作类型目录的不可变配置快照。 */
        OperationTypeVO: {
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
        PageDataActionReviewVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["ActionReviewVO"][];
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
        PageDataActionRunVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["ActionRunVO"][];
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
        PageDataActionTypeVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["ActionTypeVO"][];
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
        PageDataApiEndpointVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["ApiEndpointVO"][];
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
        PageDataAutomationApprovalVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["AutomationApprovalVO"][];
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
        PageDataAutomationRunVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["AutomationRunVO"][];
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
        PageDataAutomationSummaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["AutomationSummaryVO"][];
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
        PageDataDataSourceVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["DataSourceVO"][];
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
        PageDataDatasetSummaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["DatasetSummaryVO"][];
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
        PageDataFlowIssueVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["FlowIssueVO"][];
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
        PageDataFlowSummaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["FlowSummaryVO"][];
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
        PageDataLinkInstanceVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["LinkInstanceVO"][];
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
        PageDataLinkSyncRunVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["LinkSyncRunVO"][];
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
        PageDataLinkTypeVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["LinkTypeVO"][];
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
        PageDataLogicRunVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["LogicRunVO"][];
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
        PageDataLogicSummaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["LogicSummaryVO"][];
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
        PageDataObjectInstanceVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["ObjectInstanceVO"][];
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
        PageDataObjectSyncRunVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["ObjectSyncRunVO"][];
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
        PageDataObjectTypeSummaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["ObjectTypeSummaryVO"][];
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
        PageDataOnlineDocumentRecordVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["OnlineDocumentRecordVO"][];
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
        PageDataRawTableSummaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["RawTableSummaryVO"][];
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
        PageDataRawTableVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["RawTableVO"][];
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
        /** @description 统一分页结果，不将jOOQ或模块内部分页类型暴露为HTTP包装。 */
        PageDataSourceActivityVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["SourceActivityVO"][];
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
        PageDataSourceFileVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["SourceFileVO"][];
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
        PageDataSourceVersionVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["SourceVersionVO"][];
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
        PageDataTaskVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["TaskVO"][];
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
        PageDataWorkshopSummaryVO: {
            /** @description 当前页数据 */
            items: components["schemas"]["WorkshopSummaryVO"][];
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
        PageResponseActionReviewVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataActionReviewVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseActionRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataActionRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseActionTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataActionTypeVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseApiEndpointVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataApiEndpointVO"];
            /** @description 可公开的响应提示 */
            msg: string;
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
        PageResponseAutomationApprovalVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataAutomationApprovalVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseAutomationRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataAutomationRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseAutomationSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataAutomationSummaryVO"];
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
        PageResponseDataSourceVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataDataSourceVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseDatasetSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataDatasetSummaryVO"];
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
        PageResponseFlowIssueVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataFlowIssueVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseFlowSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataFlowSummaryVO"];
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
        PageResponseLinkInstanceVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataLinkInstanceVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseLinkSyncRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataLinkSyncRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseLinkTypeVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataLinkTypeVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseLogicRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataLogicRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseLogicSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataLogicSummaryVO"];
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
        PageResponseObjectInstanceVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataObjectInstanceVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseObjectSyncRunVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataObjectSyncRunVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseObjectTypeSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataObjectTypeSummaryVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseOnlineDocumentRecordVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataOnlineDocumentRecordVO"];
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
        PageResponseRawTableSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataRawTableSummaryVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseRawTableVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataRawTableVO"];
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
        /** @description 包含分页数据的响应 */
        PageResponseSourceActivityVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataSourceActivityVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseSourceFileVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataSourceFileVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseSourceVersionVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataSourceVersionVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseTaskVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataTaskVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含分页数据的响应 */
        PageResponseWorkshopSummaryVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["PageDataWorkshopSummaryVO"];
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
        /** @description 原始表拉取或同步请求 */
        RawTablePullVO: {
            /** @description 重新同步时提供登记标识 */
            id?: string;
            /** @description 库或模式 */
            schemaName: string;
            /**
             * Format: int64
             * @description 数据源版本
             */
            sourceVersion: number;
            /** @description 表名 */
            tableName: string;
            /**
             * Format: int64
             * @description 重新同步时提供登记版本
             */
            version?: number;
        };
        /** @description 原始表及所属数据源摘要 */
        RawTableSummaryVO: {
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 连接器，旧目录已移除时为空字符串 */
            connector: string;
            /**
             * Format: int32
             * @description 字段数
             */
            fieldCount: number;
            /** @description 结构指纹，按字段顺序计算的 SHA-256 */
            fingerprint: string;
            /** @description 登记标识 */
            id: string;
            /** @description 库或模式 */
            schemaName: string;
            /** @description 数据源是否启用 */
            sourceEnabled: boolean;
            /** @description 数据源标识 */
            sourceId: string;
            /** @description 数据源名称 */
            sourceName: string;
            /**
             * Format: int64
             * @description 数据源版本
             */
            sourceVersion: number;
            /**
             * Format: date-time
             * @description 最近同步时间
             */
            syncedAt: string;
            /** @description 表名 */
            tableName: string;
            /**
             * Format: int64
             * @description 登记版本
             */
            version: number;
        };
        /** @description 原始表登记摘要 */
        RawTableVO: {
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /**
             * Format: int32
             * @description 字段数
             */
            fieldCount: number;
            /** @description 结构指纹，按字段顺序计算的 SHA-256 */
            fingerprint: string;
            /** @description 登记标识 */
            id: string;
            /** @description 库或模式 */
            schemaName: string;
            /**
             * Format: date-time
             * @description 最近同步时间
             */
            syncedAt: string;
            /** @description 表名 */
            tableName: string;
            /**
             * Format: int64
             * @description 登记版本
             */
            version: number;
        };
        /** @description 记录创建与最近修改信息 */
        RecordAuditDTO: {
            /**
             * Format: date-time
             * @description 创建时间
             */
            createTime?: string | null;
            /** @description 创建人 */
            creator?: string | null;
            /** @description 创建人标识 */
            creatorId?: string | null;
            /**
             * Format: date-time
             * @description 修改时间
             */
            updateTime?: string | null;
            /** @description 修改人 */
            updater?: string | null;
            /** @description 修改人标识 */
            updaterId?: string | null;
        };
        /**
         * @description 远程来源授权方式
         * @enum {string}
         */
        RemoteAuthType: "NONE" | "BASIC" | "BEARER" | "API_KEY" | "OAUTH2" | "CUSTOM" | "FEISHU";
        /** @description 远程授权，仅写入，NONE 表示移除授权 */
        RemoteAuthVO: {
            /** @description API Key 或自定义请求头，所有值均保密 */
            headers?: {
                [key: string]: string;
            };
            /** @description 当前会话已完成的飞书登录标识 */
            loginId?: string;
            /** @description 用户名或 OAuth 客户端标识 */
            principal?: string;
            /** @description 以空格分隔的授权范围 */
            scope?: string;
            /**
             * Format: password
             * @description 密码、令牌或客户端密钥
             */
            secret?: string;
            /** @description OAuth 令牌端点 */
            tokenUrl?: string;
            /** @description 授权方式 */
            type: components["schemas"]["RemoteAuthType"];
        };
        /** @description 修改文件显示名称 */
        RenameSourceFileVO: {
            /** @description 包含 .csv 的文件名 */
            name: string;
            /**
             * Format: int64
             * @description 当前版本
             */
            version: number;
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
        /** @description 文档或接口连接 */
        ResourceConnectionVO: {
            /** @description 授权信息，省略时仅允许原地址沿用已有授权 */
            auth?: components["schemas"]["RemoteAuthVO"];
            /** @description 仅保存接口基础地址，不对基础地址执行 GET 试连 */
            baseOnly?: boolean;
            /** @description 来源类型 */
            connector: string;
            /** @description 原件标识或受信任的 HTTPS 直链 */
            target: string;
        };
        /** @description 恢复本地内容版本 */
        RestoreSourceVersionVO: {
            /** @description 操作前看到的当前版本标识 */
            currentId: string;
            /** @description 接口标识，在线文档可空 */
            endpointId?: string;
            /**
             * Format: int64
             * @description 接口配置版本，在线文档为零
             */
            endpointVersion: number;
            /**
             * Format: int64
             * @description 来源配置版本
             */
            sourceVersion: number;
        };
        ReviewDecisionVO: {
            /** @description 是否通过 */
            approve: boolean;
            /** @description 审核意见 */
            comment: string;
        };
        ReviewerVO: {
            /** @description 显示姓名 */
            name: string;
            /** @description 用户标识 */
            subject: string;
        };
        /** @description 角色数据范围管理视图，展示稳定目标、名称快照及独立并发版本。 */
        RoleDataScopeVO: {
            /** @description 范围创建与修改信息，未配置时为空 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
        /** @description 新增或修改接口 */
        SaveApiEndpointVO: {
            /** @description 是否启用 */
            enabled: boolean;
            /** @description GET 或 POST */
            method: string;
            /** @description 接口名称 */
            name: string;
            /** @description 来源地址下的相对路径，空串表示来源本身 */
            path: string;
            /** @description 请求参数和提取规则 */
            rules: components["schemas"]["ApiEndpointRulesVO"];
            /**
             * Format: int64
             * @description 预期数据源版本
             */
            sourceVersion: number;
            /**
             * Format: int64
             * @description 修改时必填的接口配置版本，新建时省略
             */
            version?: number | null;
        };
        /** @description 直接下级变更 */
        SaveDictionaryChildVO: {
            /** @description 稳定字典编码 */
            code: string;
            /** @description 是否启用 */
            enabled: boolean;
            /** @description 已有选项标识，新增为空 */
            id?: string | null;
            /** @description 字典名称 */
            name: string;
            /** @description 备注 */
            remark?: string | null;
            /**
             * Format: int32
             * @description 显示顺序
             */
            sortOrder: number;
        };
        /** @description 新增或修改字典节点 */
        SaveDictionaryVO: {
            /** @description 新增或修改的直接下级，省略不删除 */
            children?: components["schemas"]["SaveDictionaryChildVO"][];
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
        /** @description 管道规则图 */
        SaveFlowVO: {
            /** @description 用途说明 */
            description: string;
            /** @description 管道名称 */
            name: string;
            /** @description 规则及布局 */
            nodes: components["schemas"]["FlowNodeVO"][];
            /**
             * Format: int64
             * @description 预期保存版本
             */
            version: number;
        };
        /** @description 注册模型接入点及允许调用的模型 */
        SaveLlmProviderVO: {
            /** @description API 密钥，编辑时留空沿用原值 */
            apiKey?: string;
            /** @description 明确移除已保存的密钥 */
            clearApiKey?: boolean;
            /** @description 是否启用 */
            enabled: boolean;
            /** @description 完整 Chat Completions 接口地址 */
            endpoint: string;
            /** @description 允许调用的模型标识 */
            models: string[];
            /** @description 提供商名称 */
            name: string;
            /** @description 模板标识，自定义时省略 */
            preset?: string;
            /**
             * Format: int64
             * @description 预期版本，注册时为零
             */
            version: number;
        };
        /** @description 创建菜单或整体更新菜单配置；应用、目录、页面使用明确类型，按钮在页面下独立配置。 */
        SaveMenuVO: {
            /** @description 页面必填的已注册且启用的读取权限编码，例如system:role:read；应用和目录必须为空 */
            accessPermissionCode?: string | null;
            /** @description 是否启用当前节点；停用隐藏该节点及其子树，不自动撤销已授予的权限 */
            enabled: boolean;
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
        /** @description 保存或停用定时同步 */
        SaveSourceSyncPlanVO: {
            /** @description 启用定时同步 */
            enabled: boolean;
            /** @description GET 接口标识，在线文档省略 */
            endpointId?: string;
            /**
             * Format: int64
             * @description 接口版本，在线文档传零
             */
            endpointVersion: number;
            /**
             * Format: int32
             * @description 间隔分钟
             */
            intervalMinutes: number;
            /**
             * Format: int64
             * @description 来源版本
             */
            sourceVersion: number;
            /**
             * Format: int64
             * @description 计划版本
             */
            version: number;
        };
        /** @description 保存个人时区 */
        SaveTimeZoneVO: {
            /** @description 时区，空字符串跟随设备 */
            timeZone: string;
        };
        /** @description 数据源操作或检查记录 */
        SourceActivityVO: {
            /** @description 操作名称 */
            action: string;
            /** @description 操作人 */
            actor: string;
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 操作摘要 */
            detail: string;
            /**
             * Format: int64
             * @description 检查耗时（毫秒）
             */
            elapsedMs: number;
            /** @description 记录标识 */
            id: string;
            /**
             * Format: date-time
             * @description 发生时间
             */
            occurredAt: string;
            /**
             * Format: int64
             * @description 操作时的数据源版本
             */
            sourceVersion: number;
            /** @description 操作结果 */
            success: boolean;
        };
        /** @description 接入文件配额 */
        SourceFileQuotaVO: {
            /** @description 存储已配置 */
            available: boolean;
            /**
             * Format: int64
             * @description 单文件上限
             */
            limit: number;
            /**
             * Format: int64
             * @description 总配额
             */
            quota: number;
            /**
             * Format: int64
             * @description 已占字节
             */
            used: number;
        };
        /**
         * @description 接入原件状态
         * @enum {string}
         */
        SourceFileState: "UPLOADING" | "READY" | "BOUND" | "REMOVING" | "REMOVED";
        /** @description 接入原件 */
        SourceFileVO: {
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 所属目录，根目录为空 */
            folderId?: string | null;
            /** @description 资源标识 */
            id: string;
            /** @description 文件名 */
            name: string;
            /** @description 上传时的文件名 */
            originalName: string;
            /** @description 允许移除 */
            removable: boolean;
            /** @description 内容摘要 */
            sha256?: string | null;
            /**
             * Format: int64
             * @description 字节数
             */
            size: number;
            /** @description 原件状态 */
            state: components["schemas"]["SourceFileState"];
            /**
             * Format: int64
             * @description 版本
             */
            version: number;
        };
        /** @description 选中的文件及版本 */
        SourceFileVersionVO: {
            /** @description 文件标识 */
            id: string;
            /**
             * Format: int64
             * @description 当前版本
             */
            version: number;
        };
        /** @description 文件逻辑目录 */
        SourceFolderVO: {
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 目录标识 */
            id: string;
            /** @description 目录名称 */
            name: string;
            /** @description 父级标识，根目录为空 */
            parentId?: string | null;
            /**
             * Format: int64
             * @description 版本
             */
            version: number;
        };
        /** @description 源对象 */
        SourceMetadataVO: {
            /** @description 名称 */
            name: string;
            /** @description 字段类型 */
            type: string;
        };
        /** @description 来源样例，最多二十行和五十列 */
        SourceSampleVO: {
            /** @description 列名 */
            columns: string[];
            /** @description 样例中非空且唯一的单列键候选，非源库主键声明 */
            keyCandidates: string[];
            /** @description 按列顺序统计的样例空值数量，不含文本 NULL */
            nullCounts: number[];
            /** @description 按列顺序排列的样例值，长值截断 */
            rows: string[][];
        };
        /** @description 远程来源定时同步设置 */
        SourceSyncPlanVO: {
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 服务端是否启用调度 */
            available: boolean;
            /** @description 是否定时执行 */
            enabled: boolean;
            /**
             * Format: int32
             * @description 间隔分钟
             */
            intervalMinutes: number;
            /** @description 最近执行时间，未执行为空 */
            lastRun: string;
            /** @description 下次执行时间，未启用为空 */
            nextRun: string;
            /** @description 最近执行结果或暂停原因 */
            outcome: string;
            /**
             * Format: int64
             * @description 计划版本，尚未设置为零
             */
            version: number;
        };
        /** @description 来源内容版本摘要 */
        SourceVersionVO: {
            /** @description 操作人 */
            actor: string;
            /** @description 创建及最近修改信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 媒体类型 */
            contentType: string;
            /**
             * Format: date-time
             * @description 版本生成时间
             */
            createdAt: string;
            /** @description 内容版本标识 */
            id: string;
            /**
             * Format: int64
             * @description 内容版本号
             */
            number: number;
            /**
             * Format: int32
             * @description 记录数量，在线文档为零
             */
            recordCount: number;
            /**
             * Format: int64
             * @description 恢复自哪个版本，直接同步时为零
             */
            restoredFrom: number;
            /** @description 内容摘要 */
            sha256: string;
            /**
             * Format: int32
             * @description 原始字节数
             */
            size: number;
        };
        /** @description 请求飞书文档授权 */
        StartFeishuLoginVO: {
            /** @description 飞书文档链接 */
            target: string;
            /**
             * Format: int64
             * @description 当前来源版本
             */
            version: number;
        };
        /** @description 启停数据源 */
        SwitchDataSourceVO: {
            /** @description 启用状态 */
            enabled: boolean;
            /**
             * Format: int64
             * @description 版本
             */
            version: number;
        };
        /** @description 系统参数的声明和生效值 */
        SystemParameterVO: {
            /** @description 创建和修改记录 */
            audit?: components["schemas"]["RecordAuditDTO"];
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
        /**
         * @description 任务状态
         * @enum {string}
         */
        TaskState: "QUEUED" | "RUNNING" | "CANCEL_REQUESTED" | "CANCELLED" | "SUCCEEDED" | "FAILED" | "TIMED_OUT" | "UNKNOWN";
        /** @description 任务提交请求 */
        TaskSubmissionVO: {
            /** @description 请求幂等键 UUID */
            requestKey: string;
        };
        /** @description 后台任务及可用操作 */
        TaskVO: {
            /**
             * Format: int32
             * @description 执行次数
             */
            attempt: number;
            /** @description 任务提交信息 */
            audit?: components["schemas"]["RecordAuditDTO"];
            /** @description 可申请终止 */
            canCancel: boolean;
            /** @description 可重试 */
            canRetry: boolean;
            /**
             * Format: date-time
             * @description 创建时间
             */
            createdAt: string;
            /** @description 错误码 */
            errorCode?: string | null;
            /**
             * Format: date-time
             * @description 结束时间
             */
            finishedAt?: string | null;
            /** @description 日志 */
            history?: string | null;
            /** @description 跟踪标识 */
            id: string;
            /** @description 任务类型 */
            name: string;
            /**
             * Format: int32
             * @description 进度百分比
             */
            progress: number;
            /** @description 结果摘要 */
            result?: string | null;
            /** @description 阶段 */
            stage: string;
            /**
             * Format: date-time
             * @description 开始时间
             */
            startedAt?: string | null;
            /** @description 状态 */
            state: components["schemas"]["TaskState"];
            /**
             * Format: date-time
             * @description 更新时间
             */
            updatedAt: string;
            /**
             * Format: int64
             * @description 版本
             */
            version: number;
        };
        /** @description 任务操作请求 */
        TaskVersionVO: {
            /**
             * Format: int64
             * @description 任务版本
             */
            version: number;
        };
        /** @description 编辑数据源 */
        UpdateDataSourceVO: {
            /** @description 替换连接参数，省略时只修改基础信息 */
            connection?: components["schemas"]["DatabaseConnectionVO"];
            /** @description 名称 */
            name: string;
            /** @description 用途 */
            purpose: string;
            /** @description 替换文档或接口连接 */
            resource?: components["schemas"]["ResourceConnectionVO"];
            /**
             * Format: int64
             * @description 版本
             */
            version: number;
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
        /** @description 移动或重命名接入目录 */
        UpdateSourceFolderVO: {
            /** @description 目录名 */
            name: string;
            /** @description 父级标识，根目录为空 */
            parentId?: string | null;
            /**
             * Format: int64
             * @description 当前版本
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
        /** @description 组件聚合设置 */
        WorkshopAnalysisVO: {
            /**
             * @description 展示形式
             * @enum {string}
             */
            display: "TABLE" | "BAR" | "LINE" | "AREA" | "PIE" | "DONUT";
            /** @description 数值属性编码，计数时为空 */
            measure: string;
            /**
             * @description 聚合方法
             * @enum {string}
             */
            operator: "COUNT" | "SUM" | "AVG" | "MIN" | "MAX";
        };
        /** @description 按钮组内的独立按钮 */
        WorkshopButtonVO: {
            /** @description 禁用条件的布尔变量标识，无条件为空 */
            disabledWhen: string;
            /** @description 点击时顺序执行的事件 */
            events: components["schemas"]["WorkshopEventVO"][];
            /** @description 按钮文字 */
            label: string;
            /**
             * @description 按钮外观
             * @enum {string}
             */
            style: "PRIMARY" | "DEFAULT" | "DANGER";
        };
        /** @description 变量输入控件 */
        WorkshopControlVO: {
            /** @description 文本框是否多行 */
            multiline: boolean;
            /** @description 字符串下拉选项 */
            options: string[];
            /** @description 输入提示 */
            placeholder: string;
            /** @description 绑定的可写标量变量标识 */
            variable: string;
        };
        /** @description 应用定义 */
        WorkshopDefinitionVO: {
            /** @description 应用说明 */
            description: string;
            /** @description 应用名称 */
            name: string;
            /** @description 应用页面，至少一页 */
            pages: components["schemas"]["WorkshopPageVO"][];
            /** @description 应用变量 */
            variables: components["schemas"]["WorkshopVariableVO"][];
        };
        /** @description 应用详情 */
        WorkshopDetailVO: {
            /** @description 应用定义 */
            definition: components["schemas"]["WorkshopDefinitionVO"];
            /** @description 应用摘要 */
            summary: components["schemas"]["WorkshopSummaryVO"];
        };
        /** @description 按组件内顺序执行的界面事件 */
        WorkshopEventVO: {
            /**
             * @description 事件类型
             * @enum {string}
             */
            kind: "SET" | "RESET" | "RECOMPUTE" | "NAVIGATE" | "OPEN" | "CLOSE" | "TOGGLE" | "EXPAND" | "COLLAPSE";
            /** @description 赋值来源变量标识，其他事件为空 */
            source: string;
            /** @description 目标变量、页面或分区标识 */
            target: string;
            /** @description 执行条件的布尔变量标识，无条件为空 */
            when: string;
        };
        /** @description 运行应用中配置的函数 */
        WorkshopFunctionRequestVO: {
            /** @description 选中的对象实例，没有则为空字符串 */
            objectId: string;
            /**
             * Format: int64
             * @description 当前发布号，零表示已保存草稿
             */
            release: number;
            /**
             * Format: int64
             * @description 已打开的应用工作版本
             */
            version: number;
            /** @description 函数组件标识 */
            widgetId: string;
        };
        /** @description 组件计算结果 */
        WorkshopFunctionResultVO: {
            /** @description 函数输出类型 */
            type: string;
            /** @description 计算结果 */
            value: string;
        };
        /** @description 分区布局 */
        WorkshopLayoutVO: {
            /** @description 初始折叠状态 */
            collapsed: boolean;
            /** @description 允许折叠 */
            collapsible: boolean;
            /**
             * Format: int32
             * @description 高度，0 自适应或 120 至 1600 像素
             */
            height: number;
            /**
             * @description 展示方式
             * @enum {string}
             */
            mode: "INLINE" | "DRAWER" | "MODAL";
            /** @description 同页父分区标识，根分区为空 */
            parent: string;
            /**
             * @description 抽屉所在侧
             * @enum {string}
             */
            side: "LEFT" | "RIGHT";
            /** @description 控制折叠或浮层打开状态的可写布尔变量标识，未绑定为空 */
            stateVariable: string;
            /** @description 可见条件的布尔变量标识，无条件为空 */
            visibleWhen: string;
            /**
             * Format: int32
             * @description 宽度，0 自适应或 120 至 1600 像素
             */
            width: number;
        };
        /** @description 应用页面 */
        WorkshopPageVO: {
            /** @description 页面标识 */
            id: string;
            /** @description 页面名称 */
            name: string;
            /** @description 按顺序排列的分区 */
            sections: components["schemas"]["WorkshopSectionVO"][];
        };
        /** @description 回退已发布版本 */
        WorkshopRollbackVO: {
            /**
             * Format: int64
             * @description 目标历史发布序号
             */
            release: number;
            /**
             * Format: int64
             * @description 当前工作版本
             */
            version: number;
        };
        /** @description 页面分区 */
        WorkshopSectionVO: {
            /**
             * Format: int32
             * @description 布局列数，1 至 4
             */
            columns: number;
            /** @description 分区标识 */
            id: string;
            /** @description 分区布局，省略使用普通分区 */
            layout?: components["schemas"]["WorkshopLayoutVO"];
            /** @description 分区名称 */
            name: string;
            /** @description 按顺序排列的组件 */
            widgets: components["schemas"]["WorkshopWidgetVO"][];
        };
        /** @description 应用摘要 */
        WorkshopSummaryVO: {
            /** @description 创建与更新信息，历史发布只含创建信息 */
            audit: components["schemas"]["RecordAuditDTO"];
            /** @description 是否有未发布更改 */
            changed: boolean;
            /** @description 应用说明 */
            description: string;
            /** @description 应用标识 */
            id: string;
            /** @description 应用名称 */
            name: string;
            /**
             * Format: int64
             * @description 发布序号，未发布为零
             */
            release: number;
            /**
             * Format: int64
             * @description 工作版本
             */
            version: number;
        };
        /** @description 按引用计算的变量转换 */
        WorkshopTransformVO: {
            /**
             * @description 转换类型
             * @enum {string}
             */
            kind: "CONCAT" | "UPPER" | "LOWER" | "EQUALS" | "NOT" | "AND" | "OR" | "ADD" | "INTERSECT" | "UNION" | "SUBTRACT";
            /** @description 输入变量标识 */
            left: string;
            /** @description 第二个输入变量标识，单输入转换为空 */
            right: string;
        };
        /** @description 应用变量 */
        WorkshopVariableVO: {
            /** @description 变量标识 */
            id: string;
            /**
             * @description 变量类型
             * @enum {string}
             */
            kind: "OBJECT_SET" | "STRING" | "NUMBER" | "BOOLEAN";
            /** @description 变量名称 */
            name: string;
            /** @description 变量转换，省略使用静态值或基础对象集合 */
            transform?: components["schemas"]["WorkshopTransformVO"];
            /** @description 对象集合的对象类型标识，标量为空 */
            typeId: string;
            /** @description 标量初始值，集合为空 */
            value: string;
        };
        /** @description 校验工作版本 */
        WorkshopVersionVO: {
            /**
             * Format: int64
             * @description 当前工作版本
             */
            version: number;
        };
        /** @description 分区组件 */
        WorkshopWidgetVO: {
            /** @description 聚合配置 */
            analysis?: components["schemas"]["WorkshopAnalysisVO"];
            /** @description 函数参数名称与值来源 */
            bindings: {
                [key: string]: string;
            };
            /** @description 按钮组列表 */
            buttons?: components["schemas"]["WorkshopButtonVO"][];
            /** @description 输入控件配置 */
            control?: components["schemas"]["WorkshopControlVO"];
            /** @description 按顺序执行的界面事件，省略或空表示无事件 */
            events?: components["schemas"]["WorkshopEventVO"][];
            /** @description 按显示顺序指定的属性编码 */
            fields: string[];
            /** @description 组件标识 */
            id: string;
            /**
             * @description 组件类型
             * @enum {string}
             */
            kind: "TABLE" | "FILTER" | "DETAIL" | "METRIC" | "CHART" | "GRAPH" | "TEXT" | "FUNCTION" | "ACTION" | "BUTTON" | "LIST" | "OBJECT_PICKER" | "OBJECT_SELECTOR" | "DROPDOWN" | "DATE_PICKER" | "TEXT_INPUT" | "NUMBER_INPUT" | "CHECKBOX" | "BUTTON_GROUP" | "PIVOT" | "XY" | "PIE";
            /** @description 组件名称 */
            name: string;
            /** @description 函数或动作标识，未绑定为空 */
            refId: string;
            /** @description 多选结果写入的对象集合标识 */
            selection?: string;
            /** @description 对象集合变量标识，未绑定为空 */
            source: string;
            /** @description 静态文本，未使用为空 */
            text: string;
            /**
             * Format: int64
             * @description 函数或动作发布版本，未绑定为零
             */
            version: number;
        };
        /** @description 保存工作定义 */
        WorkshopWriteVO: {
            /** @description 应用定义 */
            definition: components["schemas"]["WorkshopDefinitionVO"];
            /**
             * Format: int64
             * @description 新增为零，更新为当前工作版本
             */
            version: number;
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
    machineApplicationClients: {
        parameters: {
            query?: {
                /** @description Client ID 搜索词 */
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
                    "application/json": components["schemas"]["DataResponseMachineClientOptionsVO"];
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
    actionReviewList: {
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
                    "application/json": components["schemas"]["PageResponseActionReviewVO"];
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
    actionReviewReviewers: {
        parameters: {
            query?: {
                /** @description 用户搜索条件 */
                q?: string;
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
                    "application/json": components["schemas"]["ListResponseReviewerVO"];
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
    actionReviewDecide: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 申请标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ReviewDecisionVO"];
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
    automationApprovalList: {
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
                    "application/json": components["schemas"]["PageResponseAutomationApprovalVO"];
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
    automationApprovalReviewers: {
        parameters: {
            query?: {
                /** @description 用户搜索条件 */
                q?: string;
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
                    "application/json": components["schemas"]["ListResponseReviewerVO"];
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
    automationApprovalDecide: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 审批请求标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ReviewDecisionVO"];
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
    automationRuleCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AutomationWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseAutomationDetailVO"];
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
    automationRuleList: {
        parameters: {
            query?: {
                /** @description 名称或说明关键字 */
                query?: string;
                /** @description 按状态筛选，空值不限 */
                status?: "ACTIVE" | "PAUSED" | "DRAFT";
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
                    "application/json": components["schemas"]["PageResponseAutomationSummaryVO"];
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
    automationRuleDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 规则标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AutomationVersionVO"];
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
    automationRuleDetail: {
        parameters: {
            query?: {
                /** @description 发布序号，零为当前工作定义 */
                release?: number;
            };
            header?: never;
            path: {
                /** @description 规则标识 */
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
                    "application/json": components["schemas"]["DataResponseAutomationDetailVO"];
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
    automationRuleDisable: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 规则标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AutomationVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseAutomationDetailVO"];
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
    automationRunPreview: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 规则标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AutomationVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseAutomationPreviewVO"];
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
    automationRulePublish: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 规则标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AutomationVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseAutomationDetailVO"];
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
    automationRunList: {
        parameters: {
            query?: {
                /** @description 留空查询全部，DEAD 仅查死信 */
                status?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 规则标识 */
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
                    "application/json": components["schemas"]["PageResponseAutomationRunVO"];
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
    automationRunRetry: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 规则标识 */
                id: string;
                /** @description 运行标识 */
                runId: string;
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
                    "application/json": components["schemas"]["DataResponseAutomationRunVO"];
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
    automationRuleUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 规则标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AutomationWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseAutomationDetailVO"];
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
    dataSourceCatalogs: {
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
                    "application/json": components["schemas"]["ListResponseCatalogVO"];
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
    dataSourceCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreateDataSourceVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDataSourceVO"];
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
    finishFeishuLogin: {
        parameters: {
            query?: {
                /** @description 一次性状态 */
                state?: string;
                /** @description 授权码 */
                code?: string;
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
                content?: never;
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
    feishuLoginResult: {
        parameters: {
            query: {
                /** @description 回调是否成功 */
                success: boolean;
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
                    "text/plain;charset=UTF-8": string;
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
    startFeishuLogin: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["StartFeishuLoginVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseFeishuLoginVO"];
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
    feishuLoginStatus: {
        parameters: {
            query: {
                /** @description 当前登录标识 */
                loginId: string;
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
                    "application/json": components["schemas"]["DataResponseBoolean"];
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
    dataSourceList: {
        parameters: {
            query?: {
                /** @description 名称、地址或目录 */
                query?: string;
                /** @description 仅查询数据库来源 */
                databaseOnly?: boolean;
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
                    "application/json": components["schemas"]["PageResponseDataSourceVO"];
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
    testResourceConnection: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ResourceConnectionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseBoolean"];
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
    testDataSourceConnection: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DatabaseConnectionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseInteger"];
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
    dataSourceTypes: {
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
                    "application/json": components["schemas"]["ListResponseDataSourceTypeVO"];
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
    checkSavedDatabase: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["DataResponseInteger"];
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
    sourceDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["DataResponseDataSourceVO"];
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
    editFeishuLogin: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 来源标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["StartFeishuLoginVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseFeishuLoginVO"];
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
    sourceHistory: {
        parameters: {
            query: {
                /** @description 日志类别 CHANGE、HEALTH、TABLE */
                category: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["PageResponseSourceActivityVO"];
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
    dataSourceMetadata: {
        parameters: {
            query?: {
                /** @description 库或模式 */
                schema?: string;
                /** @description 表名 */
                table?: string;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["ListResponseSourceMetadataVO"];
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
    checkSavedResource: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["DataResponseBoolean"];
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
    testEditedResource: {
        parameters: {
            query: {
                /** @description 当前版本 */
                version: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ResourceConnectionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseBoolean"];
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
    sourceSample: {
        parameters: {
            query: {
                /** @description 库或模式 */
                schema: string;
                /** @description 表名 */
                table: string;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["DataResponseSourceSampleVO"];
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
    dataSourceSwitch: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SwitchDataSourceVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDataSourceVO"];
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
    sourceSyncPlan: {
        parameters: {
            query?: {
                /** @description 接口标识 */
                endpointId?: string;
                /** @description 接口当前版本 */
                endpointVersion?: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["DataResponseSourceSyncPlanVO"];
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
    saveSourceSyncPlan: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveSourceSyncPlanVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseSourceSyncPlanVO"];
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
    testEditedDataSource: {
        parameters: {
            query: {
                /** @description 预期版本 */
                version: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DatabaseConnectionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseInteger"];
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
    dataSourceUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateDataSourceVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDataSourceVO"];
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
    dataSourceEditUsername: {
        parameters: {
            query: {
                /** @description 预期版本 */
                version: number;
                /** @description 数据库类型 */
                connector: string;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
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
                    "application/json": components["schemas"]["DataResponseString"];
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
    apiEndpointCreate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveApiEndpointVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseApiEndpointVO"];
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
    apiEndpointList: {
        parameters: {
            query?: {
                /** @description 名称或路径 */
                query?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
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
                    "application/json": components["schemas"]["PageResponseApiEndpointVO"];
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
    apiEndpointDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 接口标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ApiEndpointActionVO"];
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
    apiEndpointPreview: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 接口标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ApiEndpointActionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseApiEndpointResultVO"];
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
    apiEndpointSnapshot: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 接口标识 */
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
                    "application/json": components["schemas"]["DataResponseApiEndpointResultVO"];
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
    apiEndpointSwitch: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 接口标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ApiEndpointActionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseApiEndpointVO"];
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
    apiEndpointSync: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 接口标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ApiEndpointActionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseApiEndpointResultVO"];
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
    apiEndpointUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 接口标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveApiEndpointVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseApiEndpointVO"];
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
    onlineDocumentHistory: {
        parameters: {
            query?: {
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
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
                    "application/json": components["schemas"]["PageResponseOnlineDocumentRecordVO"];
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
    onlineDocumentPreview: {
        parameters: {
            query: {
                /** @description 来源配置版本 */
                version: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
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
                    "application/json": components["schemas"]["DataResponseOnlineDocumentContentVO"];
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
    onlineDocumentSnapshot: {
        parameters: {
            query: {
                /** @description 来源配置版本 */
                version: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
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
                    "application/json": components["schemas"]["DataResponseOnlineDocumentContentVO"];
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
    onlineDocumentSync: {
        parameters: {
            query: {
                /** @description 来源配置版本 */
                version: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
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
                    "application/json": components["schemas"]["DataResponseOnlineDocumentRecordVO"];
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
    rawTableList: {
        parameters: {
            query?: {
                /** @description 库或表名 */
                query?: string;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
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
                    "application/json": components["schemas"]["PageResponseRawTableVO"];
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
    registeredTableNames: {
        parameters: {
            query: {
                /** @description 库或模式 */
                schema: string;
            };
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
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
    rawTablePull: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RawTablePullVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseRawTableVO"];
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
    rawTableDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 原始表标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DeleteRawTableVO"];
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
    rawTableFields: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据源标识 */
                sourceId: string;
                /** @description 原始表标识 */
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
                    "application/json": components["schemas"]["ListResponseSourceMetadataVO"];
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
    listSourceVersions: {
        parameters: {
            query: {
                /** @description 来源配置版本 */
                sourceVersion: number;
                /** @description 接口标识 */
                endpointId?: string;
                /** @description 接口配置版本 */
                endpointVersion?: number;
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 来源标识 */
                sourceId: string;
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
                    "application/json": components["schemas"]["PageResponseSourceVersionVO"];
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
    readSourceVersion: {
        parameters: {
            query: {
                /** @description 来源配置版本 */
                sourceVersion: number;
                /** @description 接口标识 */
                endpointId?: string;
                /** @description 接口配置版本 */
                endpointVersion?: number;
            };
            header?: never;
            path: {
                /** @description 来源标识 */
                sourceId: string;
                /** @description 内容版本标识 */
                versionId: string;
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
                    "application/json": components["schemas"]["DataResponseOnlineDocumentContentVO"];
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
    restoreSourceVersion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 来源标识 */
                sourceId: string;
                /** @description 内容版本标识 */
                versionId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RestoreSourceVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseSourceVersionVO"];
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
    sourceFolderCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreateSourceFolderVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseSourceFolderVO"];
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
    sourceFolderList: {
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
                    "application/json": components["schemas"]["ListResponseSourceFolderVO"];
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
    sourceFolderDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目录标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DeleteSourceFolderVO"];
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
    sourceFolderUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 目录标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["UpdateSourceFolderVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseSourceFolderVO"];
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
    sourceFileBatchDelete: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DeleteSourceFilesVO"];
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
    sourceFileList: {
        parameters: {
            query?: {
                /** @description 文件名 */
                query?: string;
                /** @description 目录标识，省略时为根目录 */
                folderId?: string;
                /** @description 是否检索全部目录 */
                allFolders?: boolean;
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
                    "application/json": components["schemas"]["PageResponseSourceFileVO"];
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
    sourceFileMove: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["MoveSourceFilesVO"];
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
    sourceFileQuota: {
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
                    "application/json": components["schemas"]["DataResponseSourceFileQuotaVO"];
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
    sourceFileUpload: {
        parameters: {
            query: {
                /** @description 原始文件名 */
                name: string;
                /** @description 指定目录，普通上传省略时为根目录 */
                folderId?: string;
                /** @description 使用已有文档来源的默认目录 */
                documentSourceId?: string;
                /** @description 新建文档来源时的同名默认目录 */
                documentSourceName?: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/octet-stream": string;
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseSourceFileVO"];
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
    sourceFileDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 文件标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DeleteSourceFileVO"];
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
    sourceFileDownload: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 文件标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description 原始文件字节 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/octet-stream": string;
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
    sourceFileRename: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 文件标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["RenameSourceFileVO"];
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
    rawTableManagementList: {
        parameters: {
            query?: {
                /** @description 数据源标识，留空时不限来源 */
                sourceId?: string;
                /** @description 数据源名称、库名或表名 */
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
                    "application/json": components["schemas"]["PageResponseRawTableSummaryVO"];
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
    datasetDeploy: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DatasetDeployVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseDatasetSummaryVO"];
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
    datasetList: {
        parameters: {
            query?: {
                /** @description 名称或说明 */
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
                    "application/json": components["schemas"]["PageResponseDatasetSummaryVO"];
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
    datasetOutputs: {
        parameters: {
            query: {
                /** @description 管道标识 */
                flowId: string;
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
                    "application/json": components["schemas"]["ListResponseDatasetSummaryVO"];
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
    datasetCancel: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据集标识 */
                id: string;
                /** @description 读取标识 */
                requestId: string;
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
                    "application/json": components["schemas"]["DataResponseBoolean"];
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
    datasetDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据集标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DatasetChangeVO"];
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
    datasetDetail: {
        parameters: {
            query?: {
                /** @description 定义版本，零为当前版本 */
                revision?: number;
            };
            header?: never;
            path: {
                /** @description 数据集标识 */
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
                    "application/json": components["schemas"]["DataResponseDatasetDetailVO"];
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
    datasetExport: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据集标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DatasetQueryVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDatasetPreviewVO"];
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
    datasetLogic: {
        parameters: {
            query?: {
                /** @description 定义版本，零为当前版本 */
                revision?: number;
            };
            header?: never;
            path: {
                /** @description 数据集标识 */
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
                    "application/json": components["schemas"]["DataResponseDatasetDetailVO"];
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
    datasetMappings: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据集标识 */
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
    datasetPreview: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据集标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DatasetQueryVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDatasetPreviewVO"];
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
    datasetRuns: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据集标识 */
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
                    "application/json": components["schemas"]["ListResponseDatasetRunVO"];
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
    datasetUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 数据集标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DatasetReleaseVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseDatasetSummaryVO"];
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
    logicFunctionCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogicWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLogicDetailVO"];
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
    logicFunctionList: {
        parameters: {
            query?: {
                /** @description 名称、API 名称或说明关键字 */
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
                    "application/json": components["schemas"]["PageResponseLogicSummaryVO"];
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
    logicFunctionDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 函数标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogicVersionVO"];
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
    logicFunctionDetail: {
        parameters: {
            query?: {
                /** @description 指定发布序号，零为当前工作定义 */
                release?: number;
            };
            header?: never;
            path: {
                /** @description 函数标识 */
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
                    "application/json": components["schemas"]["DataResponseLogicDetailVO"];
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
    logicExecutionExecute: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 函数标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogicExecuteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLogicResultVO"];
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
    logicExecutionPreview: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 函数标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogicPreviewVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLogicResultVO"];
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
    logicFunctionPublish: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 函数标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogicVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLogicDetailVO"];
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
    logicExecutionRuns: {
        parameters: {
            query?: {
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 函数标识 */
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
                    "application/json": components["schemas"]["PageResponseLogicRunVO"];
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
    logicExecutionTest: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 函数标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogicTestRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLogicResultVO"];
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
    logicFunctionUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 函数标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogicWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLogicDetailVO"];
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
    actionTypeCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ActionTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseActionTypeVO"];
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
    actionTypeList: {
        parameters: {
            query?: {
                /** @description 名称或 API 名称关键字 */
                q?: string;
                /** @description 限定适用对象类型 */
                typeId?: string;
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
                    "application/json": components["schemas"]["PageResponseActionTypeVO"];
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
    actionExecutionRuns: {
        parameters: {
            query?: {
                /** @description 动作标识 */
                actionId?: string;
                /** @description 对象标识 */
                objectId?: string;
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
                    "application/json": components["schemas"]["PageResponseActionRunVO"];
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
    actionExecutionRun: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 动作请求标识 */
                requestId: string;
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
                    "application/json": components["schemas"]["DataResponseActionRunVO"];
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
    actionTypeDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 动作类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeChangeVO"];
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
    actionTypeDetail: {
        parameters: {
            query?: {
                /** @description 指定版本，零表示当前 */
                release?: number;
            };
            header?: never;
            path: {
                /** @description 动作类型标识 */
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
                    "application/json": components["schemas"]["DataResponseActionTypeVO"];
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
    actionExecutionExecute: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 动作标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ActionRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseActionRunVO"];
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
    actionExecutionPreview: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 动作标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ActionRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseActionResultVO"];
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
    actionTypeUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 动作类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ActionTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseActionTypeVO"];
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
    objectGraphPaths: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["GraphQueryVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseGraphResultVO"];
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
    objectGraphRebuild: {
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
                    "application/json": components["schemas"]["DataResponseGraphProjectionVO"];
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
    objectGraphStatus: {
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
                    "application/json": components["schemas"]["DataResponseGraphProjectionVO"];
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
    objectExplorerTypes: {
        parameters: {
            query?: {
                /** @description 类型名称或 API 名称 */
                keyword?: string;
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
                    "application/json": components["schemas"]["PageResponseObjectTypeSummaryVO"];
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
    objectInstanceAggregate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 类型标识 */
                typeId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectAggregateVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseListObjectBucketVO"];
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
    objectInstanceQuery: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 类型标识 */
                typeId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectQueryVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PageResponseObjectInstanceVO"];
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
    objectScheduleGet: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 类型标识 */
                typeId: string;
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
                    "application/json": components["schemas"]["DataResponseObjectScheduleVO"];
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
    objectScheduleUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 类型标识 */
                typeId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectScheduleWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectScheduleVO"];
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
    objectInstanceDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 类型标识 */
                typeId: string;
                /** @description 实例标识 */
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
                    "application/json": components["schemas"]["DataResponseObjectDetailVO"];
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
    linkTypeCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LinkTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLinkTypeVO"];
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
    linkSyncInstances: {
        parameters: {
            query?: {
                /** @description 限定关联类型 */
                typeId?: string;
                /** @description 限定任一端对象 */
                objectId?: string;
                /** @description 仅来源端，须指定来源 */
                outgoingOnly?: boolean;
                /** @description 仅历史关联 */
                history?: boolean;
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
                    "application/json": components["schemas"]["PageResponseLinkInstanceVO"];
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
    linkSyncUnlink: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 关联实例标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeChangeVO"];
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
    linkTypeList: {
        parameters: {
            query?: {
                /** @description 名称或 API 名称关键字 */
                query?: string;
                /** @description 限定任一端对象类型 */
                objectTypeId?: string;
                /** @description 仅来源端，须指定来源 */
                outgoingOnly?: boolean;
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
                    "application/json": components["schemas"]["PageResponseLinkTypeVO"];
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
    linkTypeDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 关联类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeChangeVO"];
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
    linkTypeDetail: {
        parameters: {
            query?: {
                /** @description 指定版本，零表示当前 */
                release?: number;
            };
            header?: never;
            path: {
                /** @description 关联类型标识 */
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
                    "application/json": components["schemas"]["DataResponseLinkTypeVO"];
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
    linkSyncRuns: {
        parameters: {
            query?: {
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 关联类型标识 */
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
                    "application/json": components["schemas"]["PageResponseLinkSyncRunVO"];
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
    linkSyncSync: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 关联类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LinkSyncRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLinkSyncRunVO"];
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
    linkTypeUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 关联类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LinkTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLinkTypeVO"];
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
    objectSyncList: {
        parameters: {
            query?: {
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 对象类型标识 */
                typeId: string;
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
                    "application/json": components["schemas"]["PageResponseObjectSyncRunVO"];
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
    objectSyncRun: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 对象类型标识 */
                typeId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectSyncRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectSyncRunVO"];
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
    objectSyncCancel: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 对象类型标识 */
                typeId: string;
                /** @description 同步运行标识 */
                runId: string;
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
                    "application/json": components["schemas"]["DataResponseObjectSyncRunVO"];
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
    objectTypeCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectTypeDetailVO"];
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
    objectTypeList: {
        parameters: {
            query?: {
                /** @description 名称、API 名称或说明关键字 */
                query?: string;
                /** @description 对象类型状态 */
                status?: "EXPERIMENTAL" | "ACTIVE" | "DEPRECATED";
                /** @description 对象类型展示级别 */
                visibility?: "PROMINENT" | "NORMAL" | "HIDDEN";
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
                    "application/json": components["schemas"]["PageResponseObjectTypeSummaryVO"];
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
    objectTypePreview: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectMappingPreviewVO"];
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
    standaloneTypeCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectTypeDetailVO"];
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
    standaloneTypePreview: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectMappingPreviewVO"];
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
    standaloneTypeUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 对象类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectTypeDetailVO"];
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
    objectTypeDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 对象类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeChangeVO"];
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
    objectTypeDetail: {
        parameters: {
            query?: {
                /** @description 保存版本，零表示当前版本 */
                release?: number;
            };
            header?: never;
            path: {
                /** @description 对象类型标识 */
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
                    "application/json": components["schemas"]["DataResponseObjectTypeDetailVO"];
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
    objectTypeUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 对象类型标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ObjectTypeWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseObjectTypeDetailVO"];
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
    pipelineFlowCompile: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["FlowPreviewRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseFlowPreviewVO"];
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
    pipelineFlowCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveFlowVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseFlowDetailVO"];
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
    pipelineFlowList: {
        parameters: {
            query?: {
                /** @description 名称或说明关键字 */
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
                    "application/json": components["schemas"]["PageResponseFlowSummaryVO"];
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
    pipelineFlowPreview: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["FlowPreviewRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseFlowPreviewVO"];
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
    pipelineFlowDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 管道标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["FlowVersionVO"];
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
    pipelineFlowDetail: {
        parameters: {
            query?: {
                /** @description 历史部署版本 */
                release?: number;
            };
            header?: never;
            path: {
                /** @description 管道标识 */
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
                    "application/json": components["schemas"]["DataResponseFlowDetailVO"];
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
    pipelineFlowIssues: {
        parameters: {
            query?: {
                /** @description 页码，从1开始 */
                page?: number;
                /** @description 每页条数 */
                pageSize?: number;
            };
            header?: never;
            path: {
                /** @description 管道标识 */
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
                    "application/json": components["schemas"]["PageResponseFlowIssueVO"];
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
    pipelineFlowPreviewRelease: {
        parameters: {
            query: {
                /** @description 已部署版本 */
                release: number;
                /** @description 输出节点标识 */
                outputId: string;
            };
            header?: never;
            path: {
                /** @description 管道标识 */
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
                    "application/json": components["schemas"]["DataResponseFlowPreviewVO"];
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
    pipelineFlowUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 管道标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveFlowVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseFlowDetailVO"];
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
    pipelineValidateDeployment: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 管道标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["FlowVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ListResponseFlowOutputVO"];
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
    llmProviderCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveLlmProviderVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLlmProviderVO"];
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
    llmProviderDiscover: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ModelLookupVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseListString"];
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
    llmProviderList: {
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
                    "application/json": components["schemas"]["DataResponseListLlmProviderVO"];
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
    llmProviderModels: {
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
                    "application/json": components["schemas"]["DataResponseListModelChoiceVO"];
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
    llmProviderPresets: {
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
                    "application/json": components["schemas"]["DataResponseListModelPresetVO"];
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
    llmProviderDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 提供商标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ModelVersionVO"];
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
    llmProviderDiscoverExisting: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 提供商标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ModelLookupVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseListString"];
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
    llmProviderTest: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 提供商标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ModelVersionVO"];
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
    llmProviderUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 提供商标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SaveLlmProviderVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseLlmProviderVO"];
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
    taskDirectoryCheck: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["TaskSubmissionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseTaskVO"];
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
    taskList: {
        parameters: {
            query?: {
                /** @description 任务状态 */
                state?: components["schemas"]["TaskState"];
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
                    "application/json": components["schemas"]["PageResponseTaskVO"];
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
    taskCancel: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 任务标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["TaskVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseTaskVO"];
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
    taskDetail: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 任务标识 */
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
                    "application/json": components["schemas"]["DataResponseTaskVO"];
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
    taskRetry: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 任务标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["TaskVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseTaskVO"];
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
    workshopAppCreate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["WorkshopWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseWorkshopDetailVO"];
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
    workshopAppList: {
        parameters: {
            query?: {
                /** @description 名称或说明关键字 */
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
                    "application/json": components["schemas"]["PageResponseWorkshopSummaryVO"];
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
    workshopAppCopy: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 应用标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["WorkshopVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseWorkshopDetailVO"];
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
    workshopAppDelete: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 应用标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["WorkshopVersionVO"];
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
    workshopAppDetail: {
        parameters: {
            query?: {
                /** @description 发布序号，零为工作定义 */
                release?: number;
            };
            header?: never;
            path: {
                /** @description 应用标识 */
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
                    "application/json": components["schemas"]["DataResponseWorkshopDetailVO"];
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
    workshopFunctionExecute: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 应用标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["WorkshopFunctionRequestVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseWorkshopFunctionResultVO"];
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
    workshopAppPublish: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 应用标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["WorkshopVersionVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseWorkshopDetailVO"];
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
    workshopAppRollback: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 应用标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["WorkshopRollbackVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseWorkshopDetailVO"];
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
    workshopAppRun: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 应用标识 */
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
                    "application/json": components["schemas"]["DataResponseWorkshopDetailVO"];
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
    workshopAppUpdate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description 应用标识 */
                id: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["WorkshopWriteVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseWorkshopDetailVO"];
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
