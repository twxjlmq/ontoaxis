import { expect, test } from '@playwright/test'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'

test('导航与更新绑定缺失时，可从显式入口按实际更新权限恢复菜单', async ({
    page,
}) => {
    await mockWorkspace(page)
    await page.route('**/api/session/current', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    subject: 'operator',
                    username: 'operator',
                    displayName: '配置维护者',
                    administrator: false,
                },
            },
        })
    )
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: ['system:menu:read', 'system:menu:update'],
            },
        })
    )
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: [] } })
    )
    let menu = {
        id: 'system',
        parentId: null,
        menuType: 'APPLICATION',
        name: '系统管理',
        icon: 'Setting',
        sortOrder: 0,
        enabled: false,
        entryCode: null,
        routePath: null,
        accessPermissionCode: null,
        operations: [],
        version: 0,
    }
    const writes: Record<string, unknown>[] = []
    await page.route('**/api/system/menu/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: [menu] } })
    )
    await page.route('**/api/system/menu/system/update', async (route) => {
        const body = route.request().postDataJSON()
        writes.push(body)
        menu = { ...menu, ...body, version: menu.version + 1 }
        await route.fulfill({
            json: { code: 200, msg: '成功', data: configuredMenus(menu) },
        })
    })
    await page.goto('/system/menus')
    await expect(
        page.getByRole('button', { name: '编辑', exact: true })
    ).toHaveCount(0)
    await page.goto('/settings')
    await page.getByRole('link', { name: '恢复菜单配置', exact: true }).click()
    await expect(page).toHaveURL(/\/system\/menus\?recovery=true$/)
    await expect(page.getByText(/菜单配置恢复模式/)).toBeVisible()
    await expect(
        page.getByRole('button', { name: '新增菜单', exact: true })
    ).toHaveCount(0)
    await expect(
        page.getByRole('button', { name: '删除', exact: true })
    ).toHaveCount(0)
    await page.getByRole('button', { name: '编辑', exact: true }).click()
    await page.getByRole('dialog').locator('.el-switch').click()
    await expect(
        page
            .getByRole('dialog')
            .getByRole('switch', { name: '启用', exact: true })
    ).toBeChecked()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '保存菜单', exact: true })
        .click()
    await expect(page.getByRole('dialog')).not.toBeVisible()
    expect(writes[0]?.enabled).toBe(true)
    await page.getByRole('link', { name: '退出恢复模式', exact: true }).click()
    await expect(
        page.getByRole('button', { name: '编辑', exact: true })
    ).toHaveCount(0)
})

test('仅查看者没有恢复入口，直接恢复地址仍不可写', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: { code: 200, msg: '成功', data: ['system:menu:read'] },
        })
    )
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: [] } })
    )
    await page.goto('/settings')
    await expect(
        page.getByRole('link', { name: '恢复菜单配置', exact: true })
    ).toHaveCount(0)
    await page.goto('/system/menus?recovery=true')
    await expect(
        page.getByText('恢复菜单配置需要菜单查看权限和至少一项菜单写入权限。')
    ).toBeVisible()
    for (const name of ['新增菜单', '编辑', '删除'])
        await expect(
            page.getByRole('button', { name, exact: true })
        ).toHaveCount(0)
})

test('页面绑定被删除后，仅持有新增权限者可显式重建配置', async ({ page }) => {
    const state = await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: ['system:menu:read', 'system:menu:create'],
            },
        })
    )
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: [] } })
    )
    await page.goto('/settings')
    await page.getByRole('link', { name: '恢复菜单配置', exact: true }).click()
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    await page
        .getByRole('dialog')
        .getByRole('textbox', { name: '名称', exact: true })
        .fill('恢复的应用')
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '保存菜单', exact: true })
        .click()
    await expect(page.getByRole('dialog')).not.toBeVisible()
    expect(state.writes[0]?.name).toBe('恢复的应用')
    await expect(
        page.getByRole('button', { name: '编辑', exact: true })
    ).toHaveCount(0)
})
