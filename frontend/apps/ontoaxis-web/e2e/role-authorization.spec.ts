import {
    managementPermissions,
    managementNavigation,
    configuredMenus,
} from './fixtures/workspace'
import { expect, test, type Page } from './fixtures/browser'

// 浏览器模拟接口验证交互；后端的数据范围执行另由集成测试验证。
async function setup(
    page: Page,
    builtin = false,
    permissions = managementPermissions,
    open = true,
    currentCodes: string[] = []
) {
    const role = {
        id: '00000000-0000-4000-8000-000000000001',
        code: 'reader',
        name: '数据查看者',
        enabled: true,
        builtin,
        version: 0,
    }
    const saves: Record<string, unknown>[] = []
    let directoryFailed = false
    await page.route(
        (url) => url.pathname.startsWith('/api/'),
        async (route) => {
            const url = new URL(route.request().url()),
                path = url.pathname
            let data: unknown = []
            if (path === '/api/session/current')
                data = {
                    subject: 'admin',
                    username: 'admin',
                    displayName: '管理员',
                    administrator: true,
                }
            else if (path === '/api/session/csrf')
                data = {
                    token: 'token',
                    headerName: 'X-CSRF-TOKEN',
                    parameterName: '_csrf',
                }
            else if (path === '/api/access/current-permission/list')
                data = permissions
            else if (
                path.includes('/role/') &&
                path.endsWith('/permission/list')
            )
                data = currentCodes
            else if (path === '/api/system/navigation/list')
                data = managementNavigation
            else if (path === '/api/system/role/list')
                data = { items: [role], total: 1 }
            else if (path === '/api/system/permission/list')
                data = managementPermissions.map((code) => ({
                    code,
                    name:
                        (
                            {
                                'system:role:read': '查看角色页面',
                                'system:role:create': '新增角色',
                                'system:role:update': '修改角色',
                                'system:role:delete': '删除角色',
                                'system:role:authorize': '配置角色授权',
                                'system:role:members': '管理角色成员',
                                'system:menu:read': '查看菜单页面',
                                'system:menu:create': '新增菜单',
                                'system:menu:update': '修改菜单',
                                'system:menu:delete': '删除菜单',
                            } as Record<string, string>
                        )[code] ?? code,
                    module: code.startsWith('system:role:') ? 'role' : 'menu',
                }))
            else if (path === '/api/system/authorization-menu/list')
                data = [
                    {
                        id: 'root',
                        parentId: null,
                        name: '系统管理',
                        menuType: 'APPLICATION',
                        icon: '',
                        requiredPermissions: [],
                        routePath: null,
                        accessPermissionCode: null,
                        operations: [],
                    },
                    ...['角色页面', '共享页面'].map((name, i) => ({
                        id: `entry${i}`,
                        parentId: 'root',
                        name,
                        menuType: 'PAGE',
                        icon: '',
                        requiredPermissions: ['system:role:read'],
                        routePath: '/system/roles',
                        accessPermissionCode: 'system:role:read',
                        operations: [
                            {
                                operationTypeId: 'type-create',
                                operationCode: 'create',
                                name: '新增角色',
                                permissionCode: 'system:role:create',
                                enabled: true,
                                sortOrder: 0,
                            },
                        ],
                    })),
                ]
            else if (path.endsWith('/data-scope'))
                data = {
                    roleId: role.id,
                    mode: builtin ? 'ALL' : 'SELF',
                    audit: builtin
                        ? null
                        : {
                              creator: '范围创建者',
                              createTime: '2026-12-01T08:00:00Z',
                          },
                    userIds: [],
                    departmentIds: [],
                    users: [],
                    departments: [],
                    version: 0,
                    editable: !builtin,
                }
            else if (path.endsWith('/data-scope/save')) {
                const body = route.request().postDataJSON()
                saves.push(body)
                data = {
                    ...body,
                    roleId: role.id,
                    users: [],
                    departments: [],
                    version: saves.length,
                    audit: {
                        creator: '范围创建者',
                        createTime: '2026-12-01T08:00:00Z',
                        updater: '范围修改者',
                        updateTime: '2026-12-03T08:00:00Z',
                    },
                    editable: true,
                }
            } else if (path.endsWith('/permission/change')) {
                saves.push(route.request().postDataJSON())
                data = role
            } else if (path.includes('/identity-platform/')) {
                if (directoryFailed) {
                    await route.fulfill({
                        status: 503,
                        json: { code: 503, msg: '目录未配置' },
                    })
                    return
                }
                if (path.includes('/user/'))
                    data = {
                        items: [
                            {
                                id: '63c34a91-93b4-4825-a33e-b813e6367972',
                                username: 'alice',
                                displayName: '艾丽丝',
                                enabled: true,
                            },
                            {
                                id: 'other-user',
                                username: 'bob',
                                displayName: 'bob',
                                enabled: true,
                            },
                        ],
                        total: 2,
                        page: 1,
                        pageSize: 20,
                    }
                else
                    data = [
                        {
                            id: 'dept',
                            parentId: null,
                            name: '研发部门',
                            path: '/研发部门',
                            hasChildren: false,
                        },
                    ]
            }
            await route.fulfill({
                json: { code: 200, msg: 'ok', data: configuredMenus(data) },
            })
        }
    )
    await page.goto('/system/roles')
    if (open)
        await page.getByRole('button', { name: '授权', exact: true }).click()
    return {
        saves,
        setPermissions: (codes: string[]) => {
            permissions = codes
        },
        failDirectory: () => {
            directoryFailed = true
        },
    }
}

test('应用折叠与搜索仅改变显示，共用页脚只保存当前标签', async ({ page }) => {
    const { saves } = await setup(page)
    const dialog = page.getByRole('dialog', { name: /角色授权/ })
    const footer = dialog.locator('.ont-dialog-actions')
    const save = footer.getByRole('button', { name: '保存', exact: true })
    await expect(
        footer.getByRole('button', { name: '关闭', exact: true })
    ).toBeVisible()
    await expect(
        dialog.getByRole('button', { name: '保存', exact: true })
    ).toHaveCount(1)
    const query = dialog.getByRole('textbox', { name: '搜索菜单与操作' })
    const search = async (value: string) => {
        await query.fill(value)
        await query.press('Enter')
    }
    const shared = dialog.getByRole('checkbox', { name: '共享页面' })
    await dialog.getByRole('button', { name: '折叠系统管理' }).click()
    await expect(shared).toHaveCount(0)
    await search('共享页面')
    await expect(dialog.getByText('共享页面', { exact: true })).toBeVisible()
    await expect(
        dialog.getByRole('checkbox', { name: '角色页面' })
    ).toHaveCount(0)
    await dialog.getByText('共享页面', { exact: true }).click()
    await search('')
    await expect(
        dialog.getByRole('button', { name: '展开系统管理' })
    ).toBeVisible()
    await expect(shared).toHaveCount(0)
    await query.fill('SYSTEM:ROLE:CREATE')
    await dialog.getByRole('button', { name: '搜索', exact: true }).click()
    await expect(
        dialog.getByRole('checkbox', { name: '新增角色' })
    ).toHaveCount(2)
    await dialog.getByText('新增角色', { exact: true }).first().click()
    await search('没有这样的权限')
    await expect(dialog.getByText('没有匹配的菜单或操作')).toBeVisible()
    await dialog.getByRole('tab', { name: '数据权限' }).click()
    await save.click()
    await expect(dialog.getByText('数据权限已保存')).toBeVisible()
    expect(saves).toHaveLength(1)
    expect(saves[0]).toMatchObject({ mode: 'SELF', version: 0 })
    await dialog.getByRole('tab', { name: '菜单与操作' }).click()
    await expect(query).toHaveValue('没有这样的权限')
    await search('新增角色')
    await expect(shared).toBeChecked()
    await expect(
        dialog.getByRole('checkbox', { name: '新增角色' }).last()
    ).toBeChecked()
    await search('角色页面')
    await save.click()
    await expect(dialog).toHaveCount(0)
    expect(saves[1]).toEqual({
        grantedPermissionCodes: ['system:role:read', 'system:role:create'],
        revokedPermissionCodes: [],
    })
})

test('五种范围独立保存并递增版本，CUSTOM远程用户与部门选择', async ({
    page,
}) => {
    const { saves } = await setup(page)
    await page.getByRole('tab', { name: '数据权限' }).click()
    await expect(page.getByText('范围创建者')).toBeVisible()
    for (const [index, label] of [
        '个人',
        '部门',
        '部门及下级',
        '全部',
        '指定用户/部门',
    ].entries()) {
        await page
            .getByRole('combobox', { name: '数据范围', exact: true })
            .press('Enter')
        await page.getByRole('option', { name: label, exact: true }).click()
        if (index === 4) {
            await page
                .getByRole('combobox', { name: '指定用户', exact: true })
                .press('Enter')
            await expect(
                page.getByRole('option', {
                    name: '艾丽丝（alice）',
                    exact: true,
                })
            ).toBeVisible()
            await expect(
                page.getByRole('option', { name: 'bob', exact: true })
            ).toBeVisible()
            await page
                .getByRole('combobox', { name: '指定用户', exact: true })
                .fill('alice')
            await page
                .getByRole('option', { name: '艾丽丝（alice）', exact: true })
                .click()
            await expect(page.getByRole('dialog')).not.toContainText(
                '63c34a91-93b4-4825-a33e-b813e6367972'
            )
            await page
                .getByRole('combobox', { name: '指定部门', exact: true })
                .press('Enter')
            await page.getByText('研发部门', { exact: true }).click()
            await page.getByRole('heading', { name: /角色授权/ }).click()
        }
        await page.getByRole('button', { name: '保存', exact: true }).click()
        await expect(
            page.getByText('数据权限已保存', { exact: true })
        ).toBeVisible()
        expect(saves[index]?.version).toBe(index)
    }
    await expect(page.getByText('范围修改者')).toBeVisible()
    for (const request of saves) expect(request).not.toHaveProperty('audit')
    expect(saves.map((item) => item.mode)).toEqual([
        'SELF',
        'DEPARTMENT',
        'DEPARTMENT_AND_DESCENDANTS',
        'ALL',
        'CUSTOM',
    ])
    expect(saves[4]?.userIds).toEqual(['63c34a91-93b4-4825-a33e-b813e6367972'])
    expect(saves[4]?.departmentIds).toEqual(['dept'])
})

test('菜单与功能同步且共享权限联动', async ({ page }) => {
    const { saves } = await setup(page)
    await page.getByText('角色页面', { exact: true }).click()
    await expect(page.getByRole('checkbox', { name: '共享页面' })).toBeChecked()
    await page.getByRole('tab', { name: '菜单与操作' }).click()
    await expect(
        page.getByRole('checkbox', { name: /新增角色/ }).first()
    ).not.toBeChecked()
    await expect(
        page.getByRole('checkbox', { name: /system:role:read/ })
    ).toHaveCount(0)
    await page.getByText('新增角色', { exact: true }).last().click()
    await page.screenshot({
        path: '../.local/role-authorization-operations.png',
        fullPage: true,
    })
    await page.getByRole('button', { name: '保存', exact: true }).click()
    await expect
        .poll(() => saves[0])
        .toEqual({
            grantedPermissionCodes: ['system:role:read', 'system:role:create'],
            revokedPermissionCodes: [],
        })
})

test('目录失败明确提示且禁用CUSTOM保存，内置角色只读', async ({ page }) => {
    const { failDirectory } = await setup(page)
    failDirectory()
    await page.getByRole('tab', { name: '数据权限' }).click()
    await page
        .getByRole('combobox', { name: '数据范围', exact: true })
        .press('Enter')
    await page
        .getByRole('option', { name: '指定用户/部门', exact: true })
        .click()
    await page
        .getByRole('combobox', { name: '指定用户', exact: true })
        .fill('alice')
    await expect(page.getByText(/用户目录不可用/)).toBeVisible()
    await expect(
        page.getByRole('button', { name: '保存', exact: true })
    ).toBeDisabled()
})

test('内置管理员全部范围和菜单功能均只读', async ({ page }) => {
    await setup(page, true)
    await expect(
        page.getByRole('checkbox', { name: '角色页面' })
    ).toBeDisabled()
    await page.getByRole('tab', { name: '数据权限' }).click()
    await expect(
        page.getByRole('combobox', { name: '数据范围', exact: true })
    ).toBeDisabled()
    await expect(
        page.getByRole('button', { name: '保存', exact: true })
    ).toBeDisabled()
})

test('只读角色无操作按钮，新增权限只显示新增，能力刷新立即撤销按钮', async ({
    page,
}) => {
    const state = await setup(page, false, ['system:role:read'], false)
    for (const name of ['新增角色', '编辑', '删除', '授权', '成员'])
        await expect(
            page.getByRole('button', { name, exact: true })
        ).toHaveCount(0)
    state.setPermissions(['system:role:read', 'system:role:create'])
    await page.evaluate(() =>
        window.dispatchEvent(
            new CustomEvent('ont-session-invalid', { detail: 403 })
        )
    )
    await expect(
        page.getByRole('button', { name: '新增角色', exact: true })
    ).toBeVisible()
    for (const name of ['编辑', '删除', '授权', '成员'])
        await expect(
            page.getByRole('button', { name, exact: true })
        ).toHaveCount(0)
    state.setPermissions(['system:role:read'])
    await page.evaluate(() =>
        window.dispatchEvent(
            new CustomEvent('ont-session-invalid', { detail: 403 })
        )
    )
    await expect(
        page.getByRole('button', { name: '新增角色', exact: true })
    ).toHaveCount(0)
})

test('停用绑定和已删除绑定的已有授权仍可手动撤销', async ({ page }) => {
    const { saves } = await setup(page, false, managementPermissions, true, [
        'system:role:create',
        'system:role:delete',
    ])
    await page.getByRole('button', { name: '关闭', exact: true }).click()
    await page.route('**/api/system/authorization-menu/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [
                    {
                        id: 'page',
                        parentId: null,
                        menuType: 'PAGE',
                        name: '角色页面',
                        icon: 'Menu',
                        routePath: '/system/roles',
                        accessPermissionCode: 'system:role:read',
                        requiredPermissions: ['system:role:read'],
                        operations: [
                            {
                                operationTypeId: 'type-create',
                                operationCode: 'create',
                                name: '新增角色',
                                permissionCode: 'system:role:create',
                                enabled: false,
                                sortOrder: 0,
                            },
                        ],
                    },
                ],
            },
        })
    )
    await page.getByRole('button', { name: '授权', exact: true }).click()
    const dialog = page.getByRole('dialog')
    await expect(
        dialog.getByRole('heading', { name: '未绑定到当前菜单的已有授权' })
    ).toBeVisible()
    const query = dialog.getByRole('textbox', { name: '搜索菜单与操作' })
    await query.fill('删除角色')
    await query.press('Enter')
    await expect(
        dialog.getByText('删除角色（system:role:delete）', { exact: true })
    ).toBeVisible()
    await expect(
        dialog.getByRole('checkbox', { name: /新增角色/ })
    ).toHaveCount(0)
    await query.fill('')
    await query.press('Enter')
    await dialog.getByText('新增角色', { exact: false }).last().click()
    await expect(
        dialog.getByRole('checkbox', { name: /新增角色/ })
    ).toBeDisabled()
    await dialog
        .getByText('删除角色（system:role:delete）', { exact: true })
        .click()
    await dialog.getByRole('button', { name: '保存', exact: true }).click()
    await expect
        .poll(() => saves[0])
        .toEqual({
            grantedPermissionCodes: [],
            revokedPermissionCodes: [
                'system:role:create',
                'system:role:delete',
            ],
        })
})
