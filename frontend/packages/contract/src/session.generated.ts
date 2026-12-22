/**
 * Generated from Controller OpenAPI by openapi-typescript.
 * Do not edit directly; run pnpm generate:contract.
 */

export interface paths {
    "/api/session/csrf": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 触发框架生成 CSRF token。 */
        get: operations["csrfCsrfToken"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/session/current": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** 获取已通过请求准入检查的当前用户。 */
        get: operations["sessionCurrentUser"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/session/handoff": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 为当前会话签发新标签页一次性交接令牌。 */
        post: operations["sessionHandoffIssue"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/session/handoff/exchange": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** 核验新标签页交接令牌并确认或建立会话。 */
        post: operations["sessionHandoffExchange"];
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
        /** @description 定义浏览器提交写请求所需的 CSRF 信息。 */
        CsrfTokenView: {
            /** @description 写请求需要附加的请求头 */
            headerName: string;
            /** @description 表单提交使用的参数名 */
            parameterName: string;
            /** @description 框架生成并按默认处理器编码的 CSRF 值 */
            token: string;
        };
        /** @description 提供给浏览器的最小当前用户信息，不包含认证令牌。 */
        CurrentUserView: {
            /** @description 当前稳定身份是否具有本枢管理员授权 */
            administrator: boolean;
            /** @description 展示名称 */
            displayName: string;
            /** @description 身份源内稳定主体标识 */
            subject: string;
            /** @description 展示用户名，不作为身份主键 */
            username: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseCsrfTokenView: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["CsrfTokenView"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseCurrentUserView: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["CurrentUserView"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 包含单个数据对象的响应 */
        DataResponseSessionHandoffVO: {
            /**
             * Format: int32
             * @description HTTP 状态码
             */
            code: number;
            /** @description 响应数据 */
            data: components["schemas"]["SessionHandoffVO"];
            /** @description 可公开的响应提示 */
            msg: string;
        };
        /** @description 核验新标签页会话交接令牌 */
        ExchangeSessionHandoffVO: {
            /** @description 新标签页地址中携带的一次性交接令牌 */
            token: string;
        };
        /** @description 新标签页一次性会话交接令牌，短时有效且只能使用一次 */
        SessionHandoffVO: {
            /**
             * Format: int64
             * @description 令牌有效期秒数
             */
            expiresInSeconds: number;
            /** @description 一次性交接令牌，新标签页核验后立即从地址移除 */
            token: string;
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
    csrfCsrfToken: {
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
                    "application/json": components["schemas"]["DataResponseCsrfTokenView"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    sessionCurrentUser: {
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
                    "application/json": components["schemas"]["DataResponseCurrentUserView"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    sessionHandoffIssue: {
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
                    "application/json": components["schemas"]["DataResponseSessionHandoffVO"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
        };
    };
    sessionHandoffExchange: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ExchangeSessionHandoffVO"];
            };
        };
        responses: {
            /** @description OK */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DataResponseCurrentUserView"];
                };
            };
            /** @description 参数或业务规则不满足 */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 未登录或会话失效 */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 准入、功能、数据权限或 CSRF 校验拒绝 */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 目标不存在 */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BaseResponse"];
                };
            };
            /** @description 版本、引用或状态冲突 */
            409: {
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
