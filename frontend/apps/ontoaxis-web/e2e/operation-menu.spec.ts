import { expect, test } from '@playwright/test'
import { expectActionIcons } from './fixtures/actions'
import {
    mockWorkspace,
    managementNavigation,
    configuredMenus,
} from './fixtures/workspace'

test('操作类型CRUD：稳定编码、内置删除保护和版本保存', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await mockWorkspace(page)
    let items = [
        {
            id: 'builtin',
            code: 'create',
            name: '新增',
            description: '内置操作',
            builtin: true,
            enabled: true,
            sortOrder: 0,
            version: 0,
        },
    ]
    const writes: Record<string, unknown>[] = []
    await page.route('**/api/system/operation-type/**', async (route) => {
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
        if (path.endsWith('/list'))
            data = { items, total: items.length, page: 1, pageSize: 20 }
        else if (path.endsWith('/create')) {
            const body = route.request().postDataJSON()
            writes.push(body)
            const value = { ...body, id: 'custom', builtin: false, version: 0 }
            items.push(value)
            data = value
        } else if (path.endsWith('/update')) {
            const body = route.request().postDataJSON()
            writes.push(body)
            items = items.map((item) =>
                item.id === 'custom'
                    ? { ...item, ...body, version: item.version + 1 }
                    : item
            )
            data = items.find((item) => item.id === 'custom')
        } else if (path.endsWith('/delete')) {
            items = items.filter((item) => item.id !== 'custom')
            await route.fulfill({ json: { code: 200, msg: '成功' } })
            return
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/operation-types')
    await expect(
        page.getByRole('button', { name: '删除', exact: true })
    ).toBeDisabled()
    await expectActionIcons(page.getByRole('main'), [
        '新增操作类型',
        '编辑',
        '删除',
    ])
    await page
        .getByRole('button', { name: '新增操作类型', exact: true })
        .click()
    let dialog = page.getByRole('dialog')
    await expectActionIcons(dialog, ['取消', '保存操作类型'])
    await dialog
        .getByRole('textbox', { name: '编码', exact: true })
        .fill('download')
    await dialog
        .getByRole('textbox', { name: '名称', exact: true })
        .fill('下载文件')
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await page.screenshot({
        animations: 'disabled',
        path: '../.local/operation-type-editor-dark.png',
        fullPage: true,
    })
    await dialog.getByRole('button', { name: '保存操作类型' }).click()
    await expect(dialog).not.toBeVisible()
    await page.getByRole('button', { name: '编辑', exact: true }).last().click()
    dialog = page.getByRole('dialog')
    await expect(
        dialog.getByRole('textbox', { name: '编码', exact: true })
    ).toBeDisabled()
    await dialog
        .getByRole('textbox', { name: '名称', exact: true })
        .fill('下载资料')
    await dialog.getByRole('button', { name: '保存操作类型' }).click()
    await expect(dialog).not.toBeVisible()
    expect(writes[1]?.version).toBe(0)
    await page.setViewportSize({ width: 1440, height: 960 })
    await page.screenshot({
        path: '../.local/operation-actions.png',
        animations: 'disabled',
    })
    await page.setViewportSize({ width: 390, height: 844 })
    await page.getByRole('button', { name: '删除', exact: true }).last().click()
    await expectActionIcons(
        page.getByRole('dialog', { name: '删除操作类型' }),
        ['取消', '确定']
    )
    await page.keyboard.press('Escape')
    await expect(page.getByRole('dialog')).not.toBeVisible()
    await expect(page.getByText('下载资料', { exact: true })).toBeVisible()
    await page.getByRole('button', { name: '删除', exact: true }).last().click()
    await page.getByRole('button', { name: '确定', exact: true }).click()
    await expect(page.getByText('下载资料', { exact: true })).toHaveCount(0)
})

test('菜单手填路由与权限，操作绑定选择稳定类型并防重复', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    const state = await mockWorkspace(page)
    await page.goto('/system/menus')
    await expectActionIcons(page.getByRole('main'), [
        '新增菜单',
        '刷新菜单',
        '编辑',
        '删除',
    ])
    await page.setViewportSize({ width: 1440, height: 960 })
    await page.emulateMedia({ colorScheme: 'light' })
    await expect(page.locator('html')).not.toHaveClass(/dark/)
    await page.screenshot({
        path: '../.local/menu-actions.png',
        animations: 'disabled',
    })
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    const dialog = page.getByRole('dialog')
    await expectActionIcons(dialog, ['保存菜单', '取消'])
    await dialog
        .getByRole('textbox', { name: '名称', exact: true })
        .fill('业务角色页')
    await dialog
        .getByRole('combobox', { name: '类型', exact: true })
        .press('Enter')
    await page.getByRole('option', { name: '页面', exact: true }).click()
    await dialog
        .getByRole('combobox', { name: '所属应用或目录', exact: true })
        .press('Enter')
    await page.getByRole('option', { name: '系统管理', exact: true }).click()
    await dialog
        .getByRole('textbox', { name: '页面路径', exact: true })
        .fill('/example/reports')
    await dialog
        .getByRole('combobox', { name: '页面访问权限', exact: true })
        .fill('system:role:read')
    await page.getByRole('option', { name: /system:role:read/ }).click()
    await dialog.getByRole('button', { name: '添加操作', exact: true }).click()
    await expectActionIcons(dialog, ['添加操作', '移除操作'])
    await dialog
        .getByRole('combobox', { name: '操作类型', exact: true })
        .press('Enter')
    await page
        .getByRole('option', { name: 'create（create）', exact: true })
        .click()
    await dialog
        .getByRole('textbox', { name: '操作显示名称', exact: true })
        .fill('新建记录')
    await dialog
        .getByRole('combobox', { name: '操作功能权限', exact: true })
        .fill('system:role:create')
    await page.getByRole('option', { name: /system:role:create/ }).click()
    await dialog
        .getByRole('combobox', { name: '操作功能权限', exact: true })
        .press('Escape')
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await page.screenshot({
        animations: 'disabled',
        path: '../.local/menu-operation-editor-dark.png',
        fullPage: true,
    })
    await dialog.getByRole('button', { name: '保存菜单' }).click()
    await expect(dialog).not.toBeVisible()
    expect(state.writes[0]).toMatchObject({
        routePath: '/example/reports',
        accessPermissionCode: 'system:role:read',
        entryCode: null,
        operations: [
            {
                operationTypeId: 'type-create',
                name: '新建记录',
                permissionCode: 'system:role:create',
            },
        ],
    })
})

test('无操作绑定或绑定停用时，有功能权限也不显示按钮；未知路由不生成入口', async ({
    page,
}) => {
    await mockWorkspace(page)
    const menus = structuredClone(managementNavigation) as Record<
        string,
        unknown
    >[]
    for (const menu of menus)
        if (menu.routePath === '/system/roles') menu.operations = []
    menus.push({
        id: 'unknown',
        parentId: 'system',
        menuType: 'PAGE',
        name: '不存在页面',
        icon: 'Menu',
        sortOrder: 9,
        enabled: true,
        entryCode: null,
        routePath: '/not-implemented',
        accessPermissionCode: 'system:role:read',
        operations: [],
        version: 0,
    })
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({
            json: { code: 200, msg: '成功', data: configuredMenus(menus) },
        })
    )
    await page.goto('/system/roles')
    await expect(
        page.getByRole('button', { name: '新增角色', exact: true })
    ).toHaveCount(0)
    await expect(
        page.getByRole('link', { name: '不存在页面', exact: true })
    ).toHaveCount(0)
    for (const menu of menus)
        if (menu.routePath === '/system/menus')
            menu.operations = (
                menu.operations as Record<string, unknown>[]
            ).map((item) => ({ ...item, enabled: false }))
    await page.goto('/system/menus')
    await expect(
        page.getByRole('button', { name: '新增菜单', exact: true })
    ).toHaveCount(0)
})

test('仅菜单权限的管理者可加载配置目录，无角色权限依赖', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: ['system:menu:read', 'system:menu:create'],
            },
        })
    )
    await page.route('**/api/system/permission/list', (route) =>
        route.fulfill({ status: 403, json: { code: 403, msg: '禁止' } })
    )
    await page.goto('/system/menus')
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    await expect(
        page
            .getByRole('dialog')
            .getByRole('button', { name: '保存菜单', exact: true })
    ).toBeEnabled()
    await expect(
        page.getByRole('button', { name: '重新加载配置目录', exact: true })
    ).toHaveCount(0)
})
