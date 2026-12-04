import { expect, test } from '@playwright/test'

// 独立前端交互测试：HTTP 在浏览器内模拟，不代表真实后端授权验收。
test('模拟接口：角色CRUD、授权、已登记身份成员与菜单恢复入口', async ({
    page,
}) => {
    await page.setViewportSize({ width: 390, height: 844 })
    let roles = [
        {
            code: 'viewer',
            name: '查看者',
            enabled: true,
            builtin: false,
            version: 0,
        },
    ]
    let members: { issuer: string; subject: string; username: string }[] = []
    let menus: {
        id: string
        parentId: null
        kind: string
        name: string
        icon: string
        sortOrder: number
        enabled: boolean
        entryCode: null
        version: number
    }[] = []
    const identity = {
        issuer: 'https://identity.example',
        subject: 'registered-user',
        username: 'alice',
    }
    const permissions = ['system:authorization:manage', 'system:menu:manage']
    let csrfCount = 0
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const request = route.request(),
                url = new URL(request.url()),
                path = url.pathname
            let result: unknown
            if (request.method() === 'POST')
                expect(request.headers()['x-csrf-token']).toBe('fresh-token')
            if (path === '/api/session/current')
                result = {
                    subject: 'admin',
                    username: 'admin',
                    displayName: '管理员',
                    administrator: true,
                }
            else if (path === '/api/session/csrf') {
                csrfCount++
                result = {
                    token: 'fresh-token',
                    headerName: 'X-CSRF-TOKEN',
                    parameterName: '_csrf',
                }
            } else if (path === '/api/access/capabilities') result = permissions
            else if (path === '/api/system/navigation') result = []
            else if (path === '/api/access/roles')
                result = { items: roles, total: roles.length }
            else if (path === '/api/access/roles/create') {
                const body = request.postDataJSON()
                const role = { ...body, builtin: false, version: 0 }
                roles.push(role)
                result = role
            } else if (path === '/api/access/roles/editor/update') {
                const body = request.postDataJSON()
                roles = roles.map((r) =>
                    r.code === 'editor'
                        ? { ...r, ...body, version: r.version + 1 }
                        : r
                )
                result = roles.find((r) => r.code === 'editor')
            } else if (path === '/api/access/roles/editor/delete') {
                roles = roles.filter((r) => r.code !== 'editor')
                result = { success: true }
            } else if (path === '/api/access/permissions')
                result = permissions.map((code) => ({
                    code,
                    name: code,
                    module: 'system',
                }))
            else if (path.endsWith('/permissions'))
                result =
                    request.method() === 'GET'
                        ? []
                        : { ...roles[0], version: 1 }
            else if (path === '/api/access/identities')
                result = {
                    items: [
                        identity,
                        { ...identity, subject: 'recreated-user' },
                    ],
                    total: 2,
                }
            else if (path.endsWith('/members')) result = members
            else if (path.endsWith('/members/assign')) {
                members = [identity]
                result = { ...roles[0], version: 2 }
            } else if (path.endsWith('/members/revoke')) {
                members = []
                result = { ...roles[0], version: 3 }
            } else if (path === '/api/system/entries')
                result = [
                    {
                        entryCode: 'access.roles',
                        name: '角色管理',
                        path: '/access/roles',
                        icon: 'User',
                        requiredPermissions: [permissions[0]],
                    },
                ]
            else if (path === '/api/system/menus') result = menus
            else if (path === '/api/system/menus/create') {
                const body = request.postDataJSON()
                const menu = { ...body, id: 'menu-1', version: 0 }
                menus.push(menu)
                result = menu
            } else if (path.endsWith('/menu-1/delete')) {
                menus = []
                result = { success: true }
            } else {
                await route.fulfill({
                    status: 404,
                    json: { code: 'NOT_FOUND', message: 'not found' },
                })
                return
            }
            await route.fulfill({ json: result })
        }
    )
    await page.goto('/access/roles')
    await expect(
        page.getByRole('heading', { name: '角色管理', exact: true })
    ).toBeVisible()
    await page.screenshot({
        path: 'test-results/management-mobile.png',
        fullPage: true,
    })
    await page.setViewportSize({ width: 1440, height: 1000 })
    await page.screenshot({
        path: 'test-results/management-desktop.png',
        fullPage: true,
    })
    await page.setViewportSize({ width: 390, height: 844 })
    await page.getByRole('button', { name: '新增角色', exact: true }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByRole('textbox').nth(0).fill('editor')
    await dialog.getByRole('textbox').nth(1).fill('编辑者')
    await dialog.getByRole('button', { name: '保存', exact: true }).click()
    await expect(page.getByText('编辑者', { exact: true })).toBeVisible()
    await page
        .getByRole('button', { name: '授权', exact: true })
        .first()
        .click()
    await dialog.locator('label').first().click()
    await expect(dialog.getByRole('checkbox').first()).toBeChecked()
    await dialog.getByRole('button', { name: '保存授权' }).click()
    await expect(dialog).not.toBeVisible()
    await page
        .getByRole('button', { name: '成员', exact: true })
        .first()
        .click()
    await dialog.getByRole('button', { name: '搜索身份' }).click()
    await dialog.locator('.el-select').click()
    await page.getByRole('option', { name: /alice.*registered-user$/ }).click()
    await dialog.getByRole('button', { name: '分配成员' }).click()
    // 自身权限变更后重新读取能力，关闭旧页面状态。
    await expect(dialog).not.toBeVisible()
    await page
        .getByRole('button', { name: '成员', exact: true })
        .first()
        .click()
    await expect(dialog.getByText('alice', { exact: true })).toBeVisible()
    await expect(
        dialog.getByText('registered-user', { exact: true })
    ).toBeVisible()
    await dialog.getByRole('button', { name: '撤销', exact: true }).click()
    await expect(dialog).not.toBeVisible()
    await page
        .getByRole('row')
        .filter({ hasText: 'editor' })
        .getByRole('button', { name: '删除', exact: true })
        .click()
    await page.getByRole('button', { name: '确定', exact: true }).click()
    await expect(
        page.getByText('内容编辑者', { exact: true })
    ).not.toBeVisible()
    await page
        .getByRole('navigation', { name: '管理工具' })
        .getByRole('link', { name: '菜单管理' })
        .click()
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    await dialog.getByRole('textbox').first().fill('业务目录')
    await dialog.getByRole('button', { name: '保存菜单' }).click()
    await expect(page.getByText('业务目录', { exact: true })).toBeVisible()
    await page.getByRole('button', { name: '删除', exact: true }).click()
    await page.getByRole('button', { name: '确定', exact: true }).click()
    await expect(page.getByText('业务目录', { exact: true })).not.toBeVisible()
    expect(csrfCount).toBeGreaterThanOrEqual(6)
})

test('模拟接口：深链拒绝管理员标志旁路与401清理', async ({ page }) => {
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            const result =
                path === '/api/session/current'
                    ? {
                          subject: 'ordinary',
                          username: 'ordinary',
                          displayName: '普通用户',
                          administrator: true,
                      }
                    : []
            await route.fulfill({ json: result })
        }
    )
    await page.goto('/access/roles')
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    await expect(
        page.getByRole('button', { name: '新增角色' })
    ).not.toBeVisible()
    await page.route('**/api/access/capabilities', (route) =>
        route.fulfill({
            status: 401,
            json: { code: 'UNAUTHORIZED', message: 'secret not displayed' },
        })
    )
    await page.getByRole('button', { name: '刷新权限与菜单' }).click()
    await expect(page.getByRole('button', { name: '登录本枢' })).toBeVisible()
    await expect(page.getByText('secret not displayed')).not.toBeVisible()
})

// 写入失败不能自动重试；403使能力失效，409保留可理解的冲突提示。
test('模拟接口：403撤权不重试写入，未知路由可识别', async ({ page }) => {
    let capabilities = ['system:authorization:manage']
    let writes = 0
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            if (path === '/api/access/roles/create') {
                writes++
                capabilities = []
                await route.fulfill({
                    status: 403,
                    json: { code: 'FORBIDDEN', message: 'secret' },
                })
                return
            }
            const result =
                path === '/api/session/current'
                    ? {
                          subject: 'admin',
                          username: 'admin',
                          displayName: '管理员',
                          administrator: true,
                      }
                    : path === '/api/session/csrf'
                      ? {
                            token: 'fresh',
                            headerName: 'X-CSRF-TOKEN',
                            parameterName: '_csrf',
                        }
                      : path === '/api/access/capabilities'
                        ? capabilities
                        : path === '/api/access/roles'
                          ? { items: [], total: 0 }
                          : []
            await route.fulfill({ json: result })
        }
    )
    await page.goto('/access/roles')
    await page.getByRole('button', { name: '新增角色' }).click()
    await page.getByRole('dialog').getByRole('textbox').nth(0).fill('denied')
    await page
        .getByRole('dialog')
        .getByRole('textbox')
        .nth(1)
        .fill('无权限角色')
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '保存', exact: true })
        .click()
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    expect(writes).toBe(1)
    await expect(page.getByText('secret', { exact: true })).not.toBeVisible()
    await page.goto('/unknown-page')
    await expect(
        page.getByRole('heading', { name: '页面不存在' })
    ).toBeVisible()
})

// 两个独立查询错开拒绝，第一项失败不能提前解除刷新保护。
test('模拟接口：错开的双403不会递归刷新能力', async ({ page }) => {
    const counts = { capabilities: 0, navigation: 0 }
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            if (path === '/api/session/current') {
                await route.fulfill({
                    json: {
                        subject: 'admin',
                        username: 'admin',
                        displayName: '管理员',
                        administrator: true,
                    },
                })
                return
            }
            if (path === '/api/access/capabilities') {
                counts.capabilities++
                await new Promise((resolve) => setTimeout(resolve, 100))
            } else if (path === '/api/system/navigation') {
                counts.navigation++
                await new Promise((resolve) => setTimeout(resolve, 200))
            }
            await route.fulfill({
                status: 403,
                json: { code: 'FORBIDDEN', message: 'not exposed' },
            })
        }
    )
    await page.goto('/access/roles')
    await expect(page.getByText('权限已变化，请刷新当前能力。')).toBeVisible()
    await expect(
        page.getByRole('button', { name: '刷新权限与菜单' })
    ).toBeEnabled()
    // 观察超过三轮潜在递归周期，确认没有后台请求持续增长。
    await page.waitForTimeout(800)
    expect(counts).toEqual({ capabilities: 1, navigation: 1 })
    await page.getByRole('button', { name: '刷新权限与菜单' }).click()
    await expect(
        page.getByRole('button', { name: '刷新权限与菜单' })
    ).toBeEnabled()
    await page.waitForTimeout(800)
    expect(counts).toEqual({ capabilities: 2, navigation: 2 })
    await expect(
        page.getByRole('button', { name: '新增角色' })
    ).not.toBeVisible()
})
