import type { components } from '@ontoaxis/contract/session'

type CsrfToken = components['schemas']['CsrfToken']

/** HTTP 失败只保存状态，避免把服务器原文或秘密展示给用户。 */
export class HttpError extends Error {
    constructor(public readonly status: number) {
        super(`HTTP ${status}`)
    }
}

/** 同源 JSON 请求的唯一出口，不持有 OAuth 令牌。 */
export async function requestJson(
    path: string,
    body?: unknown
): Promise<unknown> {
    const csrf = body === undefined ? null : await fetchCsrfToken()
    const response = await fetch(path, {
        credentials: 'same-origin',
        cache: 'no-store',
        method: body === undefined ? 'GET' : 'POST',
        body: body === undefined ? undefined : JSON.stringify(body),
        headers: {
            Accept: 'application/json',
            ...(csrf
                ? {
                      'Content-Type': 'application/json',
                      [csrf.headerName]: csrf.token,
                  }
                : {}),
        },
        redirect: 'error',
    })
    if (!response.ok) {
        if (response.status === 401 || response.status === 403)
            window.dispatchEvent(
                new CustomEvent('ont-session-invalid', {
                    detail: response.status,
                })
            )
        throw new HttpError(response.status)
    }
    return response.json()
}

/** 获取当前框架 CSRF token，登录和退出后不得复用旧值。 */
export async function fetchCsrfToken(): Promise<CsrfToken> {
    const data = await requestJson('/api/session/csrf')
    if (
        typeof data !== 'object' ||
        data === null ||
        !('token' in data) ||
        typeof data.token !== 'string' ||
        !('headerName' in data) ||
        typeof data.headerName !== 'string' ||
        !('parameterName' in data) ||
        typeof data.parameterName !== 'string'
    )
        throw new Error('Invalid CSRF response')
    return {
        token: data.token,
        headerName: data.headerName,
        parameterName: data.parameterName,
    }
}

/** 顶层导航进入后端授权入口，不通过 AJAX 跟随跨域登录跳转。 */
export function navigateToLogin(): void {
    window.location.assign('/oauth2/authorization/keycloak')
}

/** 使用 CSRF 保护的顶层表单退出，以便浏览器完成 OIDC 退出跳转。 */
export async function submitLogout(): Promise<void> {
    const csrfToken = await fetchCsrfToken()
    const form = document.createElement('form')
    form.method = 'post'
    form.action = '/logout'
    const input = document.createElement('input')
    input.type = 'hidden'
    input.name = csrfToken.parameterName
    input.value = csrfToken.token
    form.append(input)
    document.body.append(form)
    form.submit()
}
