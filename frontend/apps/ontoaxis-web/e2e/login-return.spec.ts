import { expect, test, type Page } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

const login = '/oauth2/authorization/keycloak'
const roles = '/system/roles?application=system'
const session = '**/api/session/current'

async function expire(page: Page, path = session) {
    await page.route(
        path,
        (route) =>
            route.fulfill({
                status: 401,
                json: { code: 401, msg: '请登录' },
            }),
        { times: 1 }
    )
}

async function signIn(page: Page, destination = '/') {
    await page.route(
        '**' + login,
        (route) =>
            route.fulfill({
                status: 302,
                headers: { location: destination },
            }),
        { times: 1 }
    )
    await page.getByRole('button', { name: '登录 OntoAxis' }).click()
}

test('匿名深链登录后恢复应用上下文，返回目标只使用一次', async ({ page }) => {
    await mockWorkspace(page)
    await expire(page)
    await page.goto(roles + '&redirect=https://example.invalid&code=secret')
    await signIn(page)
    await expect(page.getByRole('button', { name: '新增角色' })).toBeVisible()
    await expect(page).toHaveURL(roles)
    await page.goto('/')
    await expect(
        page.getByRole('button', { name: /^用户菜单：/ })
    ).toBeVisible()
    await expect(page).toHaveURL('/')
})

test('会话过期后重新登录回到正在使用的页面，按新权限拒绝访问', async ({
    page,
}) => {
    const state = await mockWorkspace(page)
    await page.goto(roles)
    await expect(page.getByRole('button', { name: '新增角色' })).toBeVisible()
    await expire(page, '**/api/access/current-permission/list')
    await page.getByRole('button', { name: '刷新权限与菜单' }).click()
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis' })
    ).toBeVisible()
    state.allowed = false
    await signIn(page)
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    await expect(page).toHaveURL(roles)
    await expect(page.getByRole('button', { name: '新增角色' })).toHaveCount(0)
})

test('登录失败重试后仍回到原页面', async ({ page }) => {
    await mockWorkspace(page)
    await expire(page)
    await page.goto('/system/menus?recovery=true')
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis' })
    ).toBeVisible()
    await expire(page)
    await signIn(page, '/?loginError=authentication_failed')
    await expect(page.getByRole('alert')).toContainText('登录未完成')
    await signIn(page)
    await expect(page).toHaveURL('/system/menus?recovery=true')
})

test('登录后保留设计页资源标识并重新检查权限', async ({ page }) => {
    await mockWorkspace(page)
    await expire(page)
    const path = '/pipeline/flows/design/orders'
    await page.goto(path + '?code=secret')
    await signIn(page)
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    await expect(page).toHaveURL(path)
})

test('未注册的路径不能成为登录回跳目标', async ({ page }) => {
    await mockWorkspace(page)
    await expire(page)
    await page.goto('/unknown?returnTo=https://example.invalid')
    await signIn(page)
    await expect(
        page.getByRole('button', { name: /^用户菜单：/ })
    ).toBeVisible()
    await expect(page).toHaveURL('/')
})

test('确认会话期间显示中性加载状态，不闪现登录入口', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/session/current', async (route) => {
        await new Promise((resolve) => setTimeout(resolve, 300))
        await route.fallback()
    })
    await page.goto('/')
    await expect(page.locator('.ont-session-loading')).toContainText(
        '正在进入工作区'
    )
    await expect(page.locator('.ont-login-card')).toHaveCount(0)
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis' })
    ).toHaveCount(0)
    await expect(
        page.getByRole('button', { name: /^用户菜单：/ })
    ).toBeVisible()
})
