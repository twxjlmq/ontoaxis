import { requestJson } from './http'

export const sessionHandoffParam = 'token'

function handoffToken(value: unknown): string {
    if (
        typeof value !== 'object' ||
        value === null ||
        !('token' in value) ||
        typeof value.token !== 'string' ||
        !value.token ||
        !('expiresInSeconds' in value) ||
        typeof value.expiresInSeconds !== 'number' ||
        !Number.isSafeInteger(value.expiresInSeconds) ||
        value.expiresInSeconds <= 0
    )
        throw new Error('Invalid handoff response')
    return value.token
}

/** 为当前已登录会话申请一次性新标签页交接令牌。 */
export async function fetchSessionHandoffToken(): Promise<string> {
    return handoffToken(await requestJson('/api/session/handoff', {}))
}

/** 核验一次性交接令牌，必要时为当前标签页建立会话。 */
export async function exchangeSessionHandoff(token: string): Promise<void> {
    const data = await requestJson('/api/session/handoff/exchange', { token })
    if (typeof data !== 'object' || data === null)
        throw new Error('Invalid handoff response')
}

/** 读取地址中的一次性令牌并立即从地址移除，避免保留在历史或刷新重放。 */
export function takeSessionHandoffToken(): string | null {
    const url = new URL(window.location.href)
    if (!url.searchParams.has(sessionHandoffParam)) return null
    const token = url.searchParams.get(sessionHandoffParam) ?? ''
    url.searchParams.delete(sessionHandoffParam)
    window.history.replaceState(
        window.history.state,
        '',
        url.pathname + url.search + url.hash
    )
    return token
}

function internalRoute(href: string): string {
    if (!href.startsWith('/') || href.startsWith('//'))
        throw new Error('Invalid internal route')
    const url = new URL(href, window.location.origin)
    if (url.origin !== window.location.origin)
        throw new Error('Invalid internal route')
    return href
}

/** 给站内地址附加一次性交接令牌，保留原路径、查询参数和片段。 */
export function withSessionHandoffToken(href: string, token: string): string {
    const url = new URL(internalRoute(href), window.location.origin)
    url.searchParams.set(sessionHandoffParam, token)
    return url.pathname + url.search + url.hash
}

export interface NewTabOptions {
    name?: string
}

export interface PreparedNewTab {
    /** 在异步保存等操作完成后跳转到站内目标地址。 */
    navigate(href: string): Promise<void>
    /** 目标未生成时关闭预先打开的空白标签。 */
    close(): void
}

/** 在用户点击事件中同步打开空白标签，避免异步操作后被浏览器拦截。 */
export function prepareInternalRouteInNewTab(
    options: NewTabOptions = {}
): PreparedNewTab | null {
    const tab = window.open('about:blank', '_blank')
    if (!tab) return null
    tab.opener = null
    if (options.name) tab.name = options.name
    return {
        async navigate(href: string) {
            const target = internalRoute(href)
            let url = target
            try {
                url = withSessionHandoffToken(
                    target,
                    await fetchSessionHandoffToken()
                )
            } catch {
                // 令牌申请失败时仍进入目标页，由统一会话校验处理未登录状态。
            }
            if (!tab.closed) tab.location.replace(url)
        },
        close() {
            if (!tab.closed) tab.close()
        },
    }
}

/**
 * 在新标签页打开站内页面：先同步打开标签避免被拦截，再携带一次性令牌跳转。
 * 令牌申请失败时仍进入目标页，由统一会话校验处理未登录状态。
 */
export function openInternalRouteInNewTab(
    href: string,
    options: NewTabOptions = {}
): boolean {
    const target = internalRoute(href)
    const tab = prepareInternalRouteInNewTab(options)
    if (!tab) return false
    void tab.navigate(target)
    return true
}
