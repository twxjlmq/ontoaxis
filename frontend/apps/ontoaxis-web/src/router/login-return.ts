import { router } from './index'

const key = 'ontoaxis:login-return'
const lifetime = 15 * 60 * 1000

/** 仅保留页面使用的导航参数，不保存完整地址、认证参数或业务表单。 */
function navigationQuery(query: Record<string, unknown>) {
    const result: Record<string, string> = {}
    if (
        typeof query.application === 'string' &&
        /^[a-zA-Z0-9_-]{1,50}$/.test(query.application)
    )
        result.application = query.application
    if (query.recovery === 'true') result.recovery = 'true'
    return result
}

/** 在离开当前标签页去登录前记录目的页。失败回到首页重试时沿用原目标。 */
export function rememberLoginPage(retry: boolean) {
    // 首次直达时，登录按钮可能早于设计器的异步组件加载完成。
    const route = router.resolve(
        window.location.pathname + window.location.search
    )
    if (retry && route.path === '/') return
    try {
        sessionStorage.removeItem(key)
        if (typeof route.name !== 'string' || route.name === 'not-found') return
        sessionStorage.setItem(
            key,
            JSON.stringify({
                name: route.name,
                id: route.meta.designerList ? route.params.id : undefined,
                query: navigationQuery(route.query),
                time: Date.now(),
            })
        )
    } catch {
        // 浏览器限制存储时仍可正常登录。
    }
}

/** 会话确认后只消费一次。使用当前路由表解析，工作台仍按新会话检查权限。 */
export async function restoreLoginPage() {
    await router.isReady()
    try {
        const raw = sessionStorage.getItem(key)
        if (!raw) return
        sessionStorage.removeItem(key)
        if (router.currentRoute.value.path !== '/') return
        const target = JSON.parse(raw)
        if (
            typeof target?.name !== 'string' ||
            target.name === 'not-found' ||
            !router.hasRoute(target.name) ||
            !Number.isSafeInteger(target.time) ||
            target.time > Date.now() ||
            Date.now() - target.time > lifetime
        )
            return
        if (
            target.id &&
            (typeof target.id !== 'string' ||
                !/^[a-zA-Z0-9_-]{1,128}$/.test(target.id))
        )
            return
        await router.replace({
            name: target.name,
            params: target.id ? { id: target.id } : {},
            query: navigationQuery(target.query ?? {}),
        })
    } catch {
        // 目标损坏、路由已移除或存储不可用时保留登录落地页。
    }
}
