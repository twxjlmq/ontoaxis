import {
    managementPermissions,
    managementNavigation,
    configuredMenus,
    operationTypes,
} from './fixtures/workspace'
import { expect, test } from '@playwright/test'
import {
    expectActionIcons,
    expectButtonContentCentered,
} from './fixtures/actions'

// 独立前端交互测试：HTTP 在浏览器内模拟，不代表真实后端授权验收。
test('模拟接口：角色CRUD、授权、按部门选择目录成员与菜单恢复入口', async ({
    page,
}) => {
    await page.setViewportSize({ width: 390, height: 844 })
    let roles = [
        {
            id: '00000000-0000-4000-8000-000000000001',
            code: 'viewer',
            name: '查看者',
            enabled: true,
            builtin: false,
            version: 0,
        },
    ]
    let members: {
        issuer: string
        subject: string
        username: string
        displayName: string
    }[] = []
    let menus: {
        id: string
        parentId: null
        menuType: string
        name: string
        icon: string
        sortOrder: number
        enabled: boolean
        entryCode: null
        version: number
    }[] = []
    const identity = {
        issuer: 'https://identity.example',
        subject: 'directory-user',
        username: 'alice',
        displayName: '艾丽丝',
    }
    const bob = {
        ...identity,
        subject: 'search-user',
        username: 'bob',
        displayName: '鲍勃',
    }
    let attempts = 0
    const permissions = managementPermissions
    let csrfCount = 0
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const request = route.request(),
                url = new URL(request.url()),
                path = url.pathname
            if (path === '/api/system/menu/type-options') {
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            {
                                value: 'APPLICATION',
                                label: '应用',
                                description: '根节点应用',
                            },
                            {
                                value: 'DIRECTORY',
                                label: '目录',
                                description: '应用内目录',
                            },
                            {
                                value: 'PAGE',
                                label: '页面',
                                description: '绑定路由的页面',
                            },
                        ],
                    },
                })
                return
            }
            let result: unknown
            if (request.method() === 'POST') {
                expect(request.headers()['x-csrf-token']).toBe('fresh-token')
                const body = request.postDataJSON()
                if (path.endsWith('/delete')) expect(body).toEqual({})
                if (path.endsWith('/member/revoke'))
                    expect(body).toEqual({
                        issuer: identity.issuer,
                        subject: identity.subject,
                    })
                if (
                    path.endsWith('/update') ||
                    path.endsWith('/permission/replace')
                )
                    expect(body.version).toEqual(expect.any(Number))
                if (path.endsWith('/permission/change'))
                    expect(body).toEqual({
                        grantedPermissionCodes: [permissions[2]],
                        revokedPermissionCodes: [],
                    })
                if (path.includes('/role/') && !path.endsWith('/create'))
                    expect(path).toMatch(/role\/[0-9a-f-]{36}\//)
            }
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
            } else if (path === '/api/access/current-permission/list')
                result = permissions
            else if (path === '/api/system/navigation/list')
                result = managementNavigation
            else if (path === '/api/system/role/list')
                result = { items: roles, total: roles.length }
            else if (path === '/api/system/role/create') {
                const body = request.postDataJSON()
                const role = {
                    ...body,
                    id: '00000000-0000-4000-8000-000000000002',
                    builtin: false,
                    version: 0,
                }
                roles.push(role)
                result = role
            } else if (
                path ===
                '/api/system/role/00000000-0000-4000-8000-000000000002/update'
            ) {
                const body = request.postDataJSON()
                roles = roles.map((r) =>
                    r.code === 'editor'
                        ? { ...r, ...body, version: r.version + 1 }
                        : r
                )
                result = roles.find((r) => r.code === 'editor')
            } else if (
                path ===
                '/api/system/role/00000000-0000-4000-8000-000000000002/delete'
            ) {
                roles = roles.filter((r) => r.code !== 'editor')
                result = { success: true }
            } else if (path === '/api/system/authorization-menu/list')
                result = [
                    {
                        id: 'root',
                        parentId: null,
                        menuType: 'PAGE',
                        name: '角色页面',
                        icon: 'Menu',
                        entryCode: null,
                        routePath: '/system/roles',
                        accessPermissionCode: null,
                        requiredPermissions: [],
                        operations: permissions
                            .filter((code) => !code.endsWith(':read'))
                            .map((code, index) => ({
                                operationTypeId: `type-${index}`,
                                operationCode: String(index),
                                name: code,
                                permissionCode: code,
                                enabled: true,
                                sortOrder: index,
                            })),
                    },
                ]
            else if (
                path === '/api/system/permission/list' ||
                path === '/api/system/menu/permission-options'
            )
                result = permissions.map((code) => ({
                    code,
                    name: code,
                    module: 'system',
                }))
            else if (
                path.endsWith('/permission/list') &&
                request.method() === 'GET'
            )
                result = []
            else if (path.endsWith('/permission/change')) {
                roles[0] = { ...roles[0], version: roles[0].version + 1 }
                result = roles[0]
            } else if (
                path.endsWith('/identity-platform/member/department/list')
            ) {
                result =
                    url.searchParams.get('parentId') === 'company'
                        ? [
                              {
                                  id: 'dept',
                                  parentId: 'company',
                                  name: '研发部门',
                                  path: '/本体/研发部门',
                                  hasChildren: false,
                              },
                          ]
                        : [
                              {
                                  id: 'empty',
                                  parentId: null,
                                  name: 'Departments',
                                  path: '/Departments',
                                  hasChildren: false,
                              },
                              {
                                  id: 'company',
                                  parentId: null,
                                  name: '本体',
                                  path: '/本体',
                                  hasChildren: true,
                              },
                          ]
            } else if (path.endsWith('/identity-platform/member/user/list')) {
                const department = url.searchParams.get('departmentId')
                const filtered =
                    department === 'company' || department === 'dept'
                const query = url.searchParams.get('q')
                const searched = query === 'bob' || query === 'carol'
                const parentFirstPage =
                    department === 'company' &&
                    url.searchParams.get('page') === '1'
                const user =
                    query === 'carol'
                        ? {
                              subject: 'another-user',
                              username: 'carol',
                              displayName: '卡萝',
                          }
                        : searched || parentFirstPage
                          ? bob
                          : identity
                result = {
                    issuer: identity.issuer,
                    users: [
                        {
                            id:
                                filtered || searched
                                    ? user.subject
                                    : 'disabled-user',
                            username: user.username,
                            displayName: user.displayName,
                            enabled: filtered || searched,
                        },
                    ],
                    hasMore: parentFirstPage,
                }
            } else if (path.endsWith('/member/list')) result = members
            else if (path.endsWith('/member/assign')) {
                expect(request.postDataJSON()).toEqual({
                    issuer: identity.issuer,
                    subjects: [bob.subject, identity.subject],
                })
                if (++attempts === 1) {
                    await route.fulfill({
                        status: 409,
                        json: { code: 409, msg: '成员变更失败，请重试' },
                    })
                    return
                }
                members = [identity, bob]
                result = roles[0]
            } else if (path.endsWith('/member/revoke')) {
                members = [bob]
                result = roles[0]
            } else if (path === '/api/system/entry/list')
                result = [
                    {
                        entryCode: 'system.roles',
                        name: '角色管理',
                        icon: 'User',
                        requiredPermissions: [permissions[0]],
                    },
                ]
            else if (path === '/api/system/operation-type/options')
                result = operationTypes
            else if (path === '/api/system/menu/list') result = menus
            else if (path === '/api/system/menu/create') {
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
                    json: { code: 404, msg: 'not found' },
                })
                return
            }
            await route.fulfill({
                json: new URL(route.request().url()).pathname.endsWith(
                    '/delete'
                )
                    ? { code: 200, msg: '成功' }
                    : { code: 200, msg: '成功', data: configuredMenus(result) },
            })
        }
    )
    await page.goto('/system/roles')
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
    await page.screenshot({
        path: '../.local/appearance-roles.png',
        animations: 'disabled',
    })
    await page.emulateMedia({ colorScheme: 'dark' })
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.screenshot({
        path: '../.local/appearance-roles-dark.png',
        animations: 'disabled',
    })
    await page.emulateMedia({ colorScheme: 'light' })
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
    await dialog.getByRole('tab', { name: '菜单与操作' }).click()
    await dialog.locator('label:not(.is-disabled)').first().click()
    await expect(dialog.getByRole('checkbox').nth(1)).toBeChecked()
    await dialog.getByRole('tab', { name: '菜单与操作' }).click()
    await dialog.getByRole('button', { name: '保存授权' }).click()
    await expect(dialog).not.toBeVisible()
    await page
        .getByRole('button', { name: '成员', exact: true })
        .first()
        .click()
    const users = dialog.getByRole('combobox', { name: '选择用户' })
    const department = dialog.getByRole('combobox', { name: '筛选部门' })
    const query = dialog.getByPlaceholder('输入姓名或用户名')
    const search = dialog.getByRole('button', { name: '搜索用户' })
    await expect(query).toBeVisible()
    await expect(search).toBeEnabled()
    await expect(dialog.locator('.el-input-group__append')).toContainText(
        '搜索'
    )
    await expectActionIcons(dialog, [
        '刷新成员',
        '搜索用户',
        '关闭',
        '分配成员',
    ])
    const filterCenters = () =>
        dialog
            .locator('.ont-form-grid .ont-field-control, button[type="submit"]')
            .evaluateAll((controls) =>
                controls.map((control) => {
                    const { top, height } = control.getBoundingClientRect()
                    return top + height / 2
                })
            )
    const [departmentY, queryY] = await filterCenters()
    expect(queryY).toBeGreaterThan(departmentY)
    await page.setViewportSize({ width: 1440, height: 1000 })
    const centers = await filterCenters()
    expect(centers).toHaveLength(3)
    expect(Math.max(...centers) - Math.min(...centers)).toBeLessThanOrEqual(1)
    await expectButtonContentCentered(search)
    await page.setViewportSize({ width: 390, height: 844 })
    const alice = page.getByRole('option', {
        name: '艾丽丝（alice）',
        exact: true,
    })
    await users.press('Enter')
    await expect(
        page.getByRole('option', {
            name: '艾丽丝（alice）（已停用）',
            exact: true,
        })
    ).toBeDisabled()
    await users.press('Escape')
    await query.fill('bob')
    await query.press('Enter')
    await users.press('Enter')
    await page.getByRole('option', { name: '鲍勃（bob）', exact: true }).click()
    await users.press('Escape')
    await expect(dialog.getByText('鲍勃（bob）', { exact: true })).toBeVisible()
    await expect(dialog).not.toContainText('search-user')
    await department.press('Enter')
    await expect(page.getByText('Departments', { exact: true })).toBeVisible()
    await page.getByText('本体', { exact: true }).click()
    await dialog.getByRole('button', { name: '下一页', exact: true }).click()
    await expect(dialog.getByText('第 2 页')).toBeVisible()
    await users.press('Enter')
    await alice.click()
    await users.press('Escape')
    await expect(dialog.getByText('鲍勃（bob）', { exact: true })).toBeVisible()
    await expect(
        dialog.getByText('艾丽丝（alice）', { exact: true })
    ).toBeVisible()
    await department.press('Enter')
    await page
        .getByRole('treeitem', { name: '本体' })
        .locator('.el-tree-node__expand-icon')
        .first()
        .click()
    await page.getByText('研发部门', { exact: true }).click()
    await expect(dialog.getByText('第 2 页')).toHaveCount(0)
    await users.press('Enter')
    await expect(alice).toHaveAttribute('aria-selected', 'true')
    await alice.click()
    await expect(
        dialog.getByText('艾丽丝（alice）', { exact: true })
    ).toHaveCount(0)
    await alice.click()
    await users.press('Escape')
    await expect(dialog.getByText('鲍勃（bob）', { exact: true })).toBeVisible()
    await expect(dialog).not.toContainText(identity.subject)
    await dialog.getByRole('button', { name: '分配成员' }).click()
    await expect(dialog.getByRole('alert')).toContainText('请刷新后重试')
    await expect(dialog.getByText('已选 2 / 100 人')).toBeVisible()
    await expect(dialog.getByText('鲍勃（bob）', { exact: true })).toBeVisible()
    await expect(
        dialog.getByText('艾丽丝（alice）', { exact: true })
    ).toBeVisible()
    await dialog.getByRole('button', { name: '分配成员' }).click()
    // 自身权限变更后重新读取能力，关闭旧页面状态。
    await expect(dialog).not.toBeVisible()
    await page
        .getByRole('button', { name: '成员', exact: true })
        .first()
        .click()
    await expect(dialog.getByText('alice', { exact: true })).toBeVisible()
    await expect(dialog.getByText('bob', { exact: true })).toBeVisible()
    await query.fill('bob')
    await search.click()
    await users.press('Enter')
    await expect(
        page.getByRole('option', {
            name: '鲍勃（bob）（已是成员）',
            exact: true,
        })
    ).toBeDisabled()
    await users.press('Escape')
    await expect(
        dialog.getByRole('button', { name: '分配成员' })
    ).toBeDisabled()
    await expect(dialog.getByText('艾丽丝', { exact: true })).toBeVisible()
    await expect(
        dialog.getByText('directory-user', { exact: true })
    ).toBeVisible()
    await query.fill('carol')
    await search.click()
    await users.press('Enter')
    await page.getByRole('option', { name: '卡萝（carol）' }).click()
    await users.press('Escape')
    const revokeAlice = dialog
        .getByRole('row')
        .filter({ hasText: 'alice' })
        .getByRole('button', { name: '撤销', exact: true })
    await expect(revokeAlice.locator('svg')).toBeVisible()
    const panel = dialog.locator('.el-dialog')
    await panel.screenshot({
        path: '../.local/role-members-mobile.png',
        animations: 'disabled',
    })
    await page.setViewportSize({ width: 1440, height: 1000 })
    await panel.screenshot({
        path: '../.local/role-members-desktop.png',
        animations: 'disabled',
    })
    await page.emulateMedia({ colorScheme: 'dark' })
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expectButtonContentCentered(search)
    await panel.screenshot({
        path: '../.local/role-members-dark.png',
        animations: 'disabled',
    })
    await page.emulateMedia({ colorScheme: 'light' })
    await page.setViewportSize({ width: 390, height: 844 })
    const confirmation = page.getByRole('dialog', { name: '撤销成员' })
    await revokeAlice.click()
    await expectActionIcons(confirmation, ['返回选人', '继续撤销'])
    await confirmation.getByRole('button', { name: '返回选人' }).click()
    await expect(confirmation).not.toBeVisible()
    await expect(
        dialog.getByText('卡萝（carol）', { exact: true })
    ).toBeVisible()
    await revokeAlice.click()
    await confirmation.getByRole('button', { name: '继续撤销' }).click()
    await expect(confirmation).not.toBeVisible()
    await expect(dialog).toHaveCount(0)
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
        .getByRole('link', { name: '系统设置', exact: true })
        .click()
    await page.getByRole('link', { name: '菜单管理', exact: true }).click()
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
            if (path === '/api/system/menu/type-options') {
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            {
                                value: 'APPLICATION',
                                label: '应用',
                                description: '根节点应用',
                            },
                            {
                                value: 'DIRECTORY',
                                label: '目录',
                                description: '应用中的目录',
                            },
                            {
                                value: 'PAGE',
                                label: '页面',
                                description: '绑定路由的页面',
                            },
                        ],
                    },
                })
                return
            }
            const result =
                path === '/api/session/current'
                    ? {
                          subject: 'ordinary',
                          username: 'ordinary',
                          displayName: '普通用户',
                          administrator: true,
                      }
                    : []
            await route.fulfill({
                json: new URL(route.request().url()).pathname.endsWith(
                    '/delete'
                )
                    ? { code: 200, msg: '成功' }
                    : { code: 200, msg: '成功', data: configuredMenus(result) },
            })
        }
    )
    await page.goto('/system/roles')
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    await expect(
        page.getByRole('button', { name: '新增角色' })
    ).not.toBeVisible()
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            status: 401,
            json: { code: 401, msg: 'secret not displayed' },
        })
    )
    await page.getByRole('button', { name: '刷新权限与菜单' }).click()
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis' })
    ).toBeVisible()
    await expect(page.getByText('secret not displayed')).not.toBeVisible()
})

// 写入失败不能自动重试；403使能力失效，409保留可理解的冲突提示。
test('模拟接口：403撤权不重试写入，未知路由可识别', async ({ page }) => {
    let capabilities = [...managementPermissions]
    let writes = 0
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            if (path === '/api/system/menu/type-options') {
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            {
                                value: 'APPLICATION',
                                label: '应用',
                                description: '根节点应用',
                            },
                            {
                                value: 'DIRECTORY',
                                label: '目录',
                                description: '应用中的目录',
                            },
                            {
                                value: 'PAGE',
                                label: '页面',
                                description: '绑定路由的页面',
                            },
                        ],
                    },
                })
                return
            }
            if (path === '/api/system/role/create') {
                writes++
                capabilities = []
                await route.fulfill({
                    status: 403,
                    json: { code: 403, msg: 'secret' },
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
                      : path === '/api/access/current-permission/list'
                        ? capabilities
                        : path === '/api/system/navigation/list'
                          ? managementNavigation
                          : path === '/api/system/role/list'
                            ? { items: [], total: 0 }
                            : []
            await route.fulfill({
                json: new URL(route.request().url()).pathname.endsWith(
                    '/delete'
                )
                    ? { code: 200, msg: '成功' }
                    : { code: 200, msg: '成功', data: configuredMenus(result) },
            })
        }
    )
    await page.goto('/system/roles')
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
            if (path === '/api/system/menu/type-options') {
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            {
                                value: 'APPLICATION',
                                label: '应用',
                                description: '根节点应用',
                            },
                            {
                                value: 'DIRECTORY',
                                label: '目录',
                                description: '应用中的目录',
                            },
                            {
                                value: 'PAGE',
                                label: '页面',
                                description: '绑定路由的页面',
                            },
                        ],
                    },
                })
                return
            }
            if (path === '/api/session/current') {
                await route.fulfill({
                    json: new URL(route.request().url()).pathname.endsWith(
                        '/delete'
                    )
                        ? { code: 200, msg: '成功' }
                        : {
                              code: 200,
                              msg: '成功',
                              data: {
                                  subject: 'admin',
                                  username: 'admin',
                                  displayName: '管理员',
                                  administrator: true,
                              },
                          },
                })
                return
            }
            if (path === '/api/access/current-permission/list') {
                counts.capabilities++
                await new Promise((resolve) => setTimeout(resolve, 100))
            } else if (path === '/api/system/navigation/list') {
                counts.navigation++
                await new Promise((resolve) => setTimeout(resolve, 200))
            }
            await route.fulfill({
                status: 403,
                json: { code: 403, msg: 'not exposed' },
            })
        }
    )
    await page.goto('/system/roles')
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

// 模拟接口验证页面仅提交用户差量，不覆盖他人并发授予的权限。
test('模拟接口：授权快照差量、无变更保存、取消重开与并发新增保留', async ({
    page,
}) => {
    const role = {
        id: '00000000-0000-4000-8000-000000000003',
        code: 'delta',
        name: '差量角色',
        enabled: true,
        builtin: false,
        version: 2,
    }
    const codes = ['feature:a', 'feature:b', 'feature:c']
    const currentCodes = new Set([codes[0]])
    const writes: unknown[] = []
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            if (path === '/api/system/menu/type-options') {
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            {
                                value: 'APPLICATION',
                                label: '应用',
                                description: '根节点应用',
                            },
                            {
                                value: 'DIRECTORY',
                                label: '目录',
                                description: '应用中的目录',
                            },
                            {
                                value: 'PAGE',
                                label: '页面',
                                description: '绑定路由的页面',
                            },
                        ],
                    },
                })
                return
            }
            let result: unknown
            if (path === '/api/session/current')
                result = {
                    subject: 'admin',
                    username: 'admin',
                    displayName: '管理员',
                    administrator: true,
                }
            else if (path === '/api/session/csrf')
                result = {
                    token: 'fresh',
                    headerName: 'X-CSRF-TOKEN',
                    parameterName: '_csrf',
                }
            else if (path === '/api/access/current-permission/list')
                result = managementPermissions
            else if (path === '/api/system/navigation/list')
                result = managementNavigation
            else if (path === '/api/system/role/list')
                result = { items: [role], total: 1 }
            else if (path === '/api/system/authorization-menu/list')
                result = [
                    {
                        id: 'root',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: '目录',
                        icon: 'Menu',
                        entryCode: null,
                        routePath: null,
                        accessPermissionCode: null,
                        requiredPermissions: [],
                        operations: [],
                    },
                    {
                        id: 'page',
                        parentId: 'root',
                        menuType: 'PAGE',
                        name: '业务页面',
                        icon: 'Menu',
                        entryCode: null,
                        routePath: '/features',
                        accessPermissionCode: null,
                        requiredPermissions: [],
                        operations: codes.map((code, index) => ({
                            operationTypeId: `type-${index}`,
                            operationCode: String(index),
                            name: code,
                            permissionCode: code,
                            enabled: true,
                            sortOrder: index,
                        })),
                    },
                ]
            else if (
                path === '/api/system/permission/list' ||
                path === '/api/system/menu/permission-options'
            )
                result = codes.map((code) => ({
                    code,
                    name: code,
                    module: 'feature',
                }))
            else if (
                path.endsWith('/permission/list') &&
                route.request().method() === 'GET'
            )
                result = [...currentCodes]
            else if (path.endsWith('/permission/change')) {
                const body = route.request().postDataJSON()
                writes.push(body)
                expect(body).toEqual({
                    grantedPermissionCodes: [codes[1]],
                    revokedPermissionCodes: [codes[0]],
                })
                expect(route.request().headers()['x-csrf-token']).toBe('fresh')
                currentCodes.delete(codes[0])
                currentCodes.add(codes[1])
                role.version++
                result = role
            } else {
                await route.fulfill({
                    status: 404,
                    json: { code: 404, msg: 'unknown endpoint' },
                })
                return
            }
            await route.fulfill({
                json: new URL(route.request().url()).pathname.endsWith(
                    '/delete'
                )
                    ? { code: 200, msg: '成功' }
                    : { code: 200, msg: '成功', data: configuredMenus(result) },
            })
        }
    )
    await page.goto('/system/roles')
    const dialog = page.getByRole('dialog')
    const open = async () => {
        await page.getByRole('button', { name: '授权', exact: true }).click()
        await dialog.getByRole('tab', { name: '菜单与操作' }).click()
        await expect(
            dialog.locator('input[type=checkbox]:not(:disabled)').first()
        ).toBeChecked()
    }
    await open()
    await dialog.getByRole('tab', { name: '菜单与操作' }).click()
    await dialog.getByRole('button', { name: '保存授权' }).click()
    await expect(dialog).not.toBeVisible()
    expect(writes).toEqual([])
    await open()
    await dialog.locator('label:not(.is-disabled)').nth(1).click()
    await dialog.getByRole('button', { name: '取消', exact: true }).click()
    await expect(dialog).not.toBeVisible()
    await open()
    await expect(
        dialog.locator('input[type=checkbox]:not(:disabled)').nth(1)
    ).not.toBeChecked()
    await dialog.locator('label:not(.is-disabled)').nth(0).click()
    await dialog.locator('label:not(.is-disabled)').nth(1).click()
    // 读取快照之后，另一位管理员新增未在此次页面修改的第三项权限。
    currentCodes.add(codes[2])
    await dialog.getByRole('tab', { name: '菜单与操作' }).click()
    await dialog.getByRole('button', { name: '保存授权' }).click()
    await expect(dialog).not.toBeVisible()
    expect(writes).toHaveLength(1)
    expect([...currentCodes].sort()).toEqual([codes[1], codes[2]])
    await page.getByRole('button', { name: '授权', exact: true }).click()
    await dialog.getByRole('tab', { name: '菜单与操作' }).click()
    await expect(
        dialog.locator('input[type=checkbox]:not(:disabled)').nth(0)
    ).not.toBeChecked()
    await expect(
        dialog.locator('input[type=checkbox]:not(:disabled)').nth(1)
    ).toBeChecked()
    await expect(
        dialog.locator('input[type=checkbox]:not(:disabled)').nth(2)
    ).toBeChecked()
})

test('模拟接口：动态菜单按入口名称跳转，撤权刷新隐藏菜单及页面', async ({
    page,
}) => {
    let allowed = true
    let menuName = '自定义菜单名称'
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const path = new URL(route.request().url()).pathname
            if (path === '/api/system/menu/type-options') {
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            {
                                value: 'APPLICATION',
                                label: '应用',
                                description: '根节点应用',
                            },
                            {
                                value: 'DIRECTORY',
                                label: '目录',
                                description: '应用中的目录',
                            },
                            {
                                value: 'PAGE',
                                label: '页面',
                                description: '绑定路由的页面',
                            },
                        ],
                    },
                })
                return
            }
            let data: unknown
            if (path === '/api/session/current')
                data = {
                    subject: 'operator',
                    username: 'operator',
                    displayName: '操作员',
                    administrator: false,
                }
            else if (path === '/api/access/current-permission/list')
                data = allowed ? ['system:menu:read'] : []
            else if (path === '/api/system/navigation/list')
                data = allowed
                    ? [
                          {
                              id: 'system',
                              parentId: null,
                              menuType: 'APPLICATION',
                              name: '系统管理',
                              icon: 'Setting',
                              sortOrder: 0,
                              enabled: true,
                              entryCode: null,
                              version: 0,
                          },
                          {
                              id: 'menu-test',
                              parentId: 'system',
                              menuType: 'PAGE',
                              name: menuName,
                              icon: 'Setting',
                              sortOrder: 0,
                              enabled: true,
                              entryCode: 'system.menus',
                              version: 0,
                          },
                      ]
                    : []
            else if (
                path === '/api/system/menu/list' ||
                path === '/api/system/entry/list'
            )
                data = []
            else {
                await route.fulfill({
                    status: 404,
                    json: { code: 404, msg: 'unknown endpoint' },
                })
                return
            }
            await route.fulfill({
                json: { code: 200, msg: '成功', data: configuredMenus(data) },
            })
        }
    )
    await page.goto('/')
    await page
        .getByRole('navigation', { name: '应用导航' })
        .getByRole('link', { name: '系统管理', exact: true })
        .click()
    const navigation = page.getByRole('navigation', { name: '工作台导航' })
    await navigation.getByRole('link', { name: menuName }).click()
    await expect(page).toHaveURL(/\/system\/menus\?application=system$/)
    menuName = '更新后的菜单名称'
    await page.getByRole('button', { name: '刷新权限与菜单' }).click()
    await expect(navigation.getByRole('link', { name: menuName })).toBeVisible()
    await expect(
        navigation.getByRole('link', { name: '自定义菜单名称' })
    ).toHaveCount(0)
    allowed = false
    await page.getByRole('button', { name: '刷新权限与菜单' }).click()
    await expect(navigation.getByRole('link', { name: menuName })).toHaveCount(
        0
    )
    await expect(
        page
            .getByRole('navigation', { name: '管理工具' })
            .getByRole('link', { name: '菜单管理' })
    ).toHaveCount(0)
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
})
