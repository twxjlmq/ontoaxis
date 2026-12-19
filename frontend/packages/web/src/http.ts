import axios from 'axios'
import type { components } from '@ontoaxis/contract/session'

type CsrfToken = components['schemas']['CsrfTokenView']

/** 调用方只可控制取消与超时，不覆盖认证、地址和适配器策略。 */
export interface RequestOptions {
    signal?: AbortSignal
    timeoutMs?: number
}

/** HTTP错误只保留状态，禁止向业务层传播包含配置、响应原文的AxiosError。 */
export class HttpError extends Error {
    readonly status: number

    constructor(status: number) {
        super(`HTTP ${status}`)
        this.name = 'HttpError'
        this.status = status
    }
}

/** 唯一Axios实例；Fetch adapter用于保留禁止重定向和no-store语义。 */
const httpClient = axios.create({
    adapter: 'fetch',
    timeout: 30_000,
    // Fetch adapter缺省凭据策略为same-origin，避免开启跨域凭据。
    withXSRFToken: false,
    responseType: 'json',
    transitional: { silentJSONParsing: false },
    headers: { Accept: 'application/json' },
    fetchOptions: { redirect: 'error', cache: 'no-store' },
})

httpClient.interceptors.response.use(
    (response) => response,
    (error: unknown) => {
        if (axios.isAxiosError(error)) {
            const status = error.response?.status
            if (status !== undefined && (status < 200 || status >= 300)) {
                if (status === 401 || status === 403) {
                    window.dispatchEvent(
                        new CustomEvent('ont-session-invalid', {
                            detail: status,
                        })
                    )
                }
                return Promise.reject(new HttpError(status))
            }
            if (error.code === 'ERR_BAD_RESPONSE') {
                return Promise.reject(new Error('Invalid JSON response'))
            }
            if (axios.isCancel(error)) {
                return Promise.reject(new Error('Request cancelled'))
            }
            if (error.code === 'ETIMEDOUT' || error.code === 'ECONNABORTED') {
                return Promise.reject(new Error('Request timed out'))
            }
        }
        return Promise.reject(new Error('Request failed'))
    }
)

/** 同源JSON请求出口，不持有OAuth令牌，不自动重试写入。 */
export async function requestJson(
    path: string,
    body?: unknown,
    options: RequestOptions = {}
): Promise<unknown> {
    return requestData(path, body, options, false)
}

/** 使用与 JSON 请求一致的同源和 CSRF 限制上传原始字节。 */
export function uploadFile(
    path: string,
    file: File,
    options: RequestOptions = {}
) {
    return requestData(path, file, options, true)
}
function apiTarget(path: string) {
    if (!path.startsWith('/api/')) {
        throw new Error('Invalid API path')
    }
    let target: URL
    try {
        target = new URL(path, window.location.origin)
    } catch {
        throw new Error('Invalid API path')
    }
    if (
        target.origin !== window.location.origin ||
        !target.pathname.startsWith('/api/') ||
        target.hash
    ) {
        throw new Error('Invalid API path')
    }
    return target.href
}
/** 拒绝将重定向、错误页或登录 HTML 作为下载内容。 */
export async function downloadFile(
    path: string,
    signal?: AbortSignal
): Promise<Blob> {
    const url = apiTarget(path)
    const response = await httpClient.get<Blob>(url, {
        responseType: 'blob',
        headers: { Accept: 'application/octet-stream, application/json' },
        signal,
        timeout: 180000,
    })
    if (
        !(response.data instanceof Blob) ||
        response.data.type.split(';')[0] !== 'application/octet-stream'
    )
        throw new Error('Invalid file response')
    return response.data
}
/** 逐行解析经过同源校验和 CSRF 保护的响应。流中断时不重放请求。 */
export async function requestStream(
    path: string,
    body: unknown,
    onFrame: (frame: unknown) => void,
    options: RequestOptions = {}
): Promise<void> {
    const url = apiTarget(path)
    const timeout = options.timeoutMs ?? 60_000
    if (!Number.isInteger(timeout) || timeout < 1 || timeout > 300_000)
        throw new Error('Invalid request timeout')
    const csrf = await fetchCsrfToken(options)
    const response = await httpClient.request<ReadableStream<Uint8Array>>({
        url,
        method: 'POST',
        data: JSON.stringify(body),
        timeout,
        signal: options.signal,
        responseType: 'stream',
        headers: {
            'Content-Type': 'application/json',
            Accept: 'application/x-ndjson, application/json',
            [csrf.headerName]: csrf.token,
        },
    })
    const reader = response.data.getReader()
    let complete = false
    try {
        if (
            String(response.headers['content-type']).split(';')[0] !==
            'application/x-ndjson'
        )
            throw new Error('Invalid stream response')
        const decoder = new TextDecoder('utf-8', { fatal: true })
        let buffer = ''
        let bytes = 0
        for (;;) {
            const part = await reader.read()
            bytes += part.value?.length ?? 0
            if (bytes > 1024 * 1024) throw new Error('Response too large')
            buffer += decoder.decode(part.value, { stream: !part.done })
            const lines = buffer.split('\n')
            buffer = lines.pop() ?? ''
            for (const line of lines) if (line.trim()) onFrame(JSON.parse(line))
            if (part.done) {
                if (buffer.trim()) throw new Error('Incomplete response')
                complete = true
                return
            }
        }
    } finally {
        if (!complete) await reader.cancel().catch(() => {})
        reader.releaseLock()
    }
}

async function requestData(
    path: string,
    body: unknown,
    options: RequestOptions,
    binary: boolean
): Promise<unknown> {
    const url = apiTarget(path)
    const timeout = options.timeoutMs ?? 30_000
    if (!Number.isInteger(timeout) || timeout < 1 || timeout > 300_000) {
        throw new Error('Invalid request timeout')
    }
    // CSRF查询与业务请求均继承取消信号；每次写入重新取得当前会话token。
    const csrf = body === undefined ? null : await fetchCsrfToken(options)
    const response = await httpClient.request<unknown>({
        url,
        method: body === undefined ? 'GET' : 'POST',
        data:
            body === undefined
                ? undefined
                : binary
                  ? body
                  : JSON.stringify(body),
        timeout,
        signal: options.signal,
        headers: csrf
            ? {
                  'Content-Type': binary
                      ? 'application/octet-stream'
                      : 'application/json',
                  [csrf.headerName]: csrf.token,
              }
            : undefined,
    })
    const result = response.data
    if (
        typeof result !== 'object' ||
        result === null ||
        !('code' in result) ||
        typeof result.code !== 'number' ||
        !Number.isInteger(result.code) ||
        !('msg' in result) ||
        typeof result.msg !== 'string'
    ) {
        throw new Error('Invalid API response')
    }
    if (result.code !== response.status) {
        throw new Error('Request rejected')
    }
    return 'data' in result ? result.data : undefined
}

/** 获取当前框架 CSRF token，登录和退出后不得复用旧值。 */
export async function fetchCsrfToken(
    options: RequestOptions = {}
): Promise<CsrfToken> {
    const data = await requestJson('/api/session/csrf', undefined, options)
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
