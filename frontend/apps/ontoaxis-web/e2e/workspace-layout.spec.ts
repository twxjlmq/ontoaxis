import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('应用栏常驻，切换应用仅展示所属菜单并保留深链上下文', async ({ page }) => {
    await page.setViewportSize({ width: 1440, height: 960 })
    await mockWorkspace(page)
    await page.goto('/')
    const applications = page.getByRole('navigation', { name: '应用导航' })
    await expect(applications).toBeVisible()
    await expect(
        page.getByRole('heading', { name: '工作空间', exact: true })
    ).toBeVisible()
    const search = page.getByRole('textbox', { name: '搜索应用', exact: true })
    await search.fill('不存在的应用')
    await expect(
        page.getByText('没有匹配的应用，请尝试其他名称。')
    ).toBeVisible()
    await expect(
        applications.getByRole('link', { name: '系统管理', exact: true })
    ).toBeVisible()
    await search.clear()
    await applications
        .getByRole('link', { name: '系统管理', exact: true })
        .click()
    await expect(page).toHaveURL(/\/access\/roles\?application=system$/)
    const menu = page.getByRole('navigation', { name: '工作台导航' })
    await expect(
        menu.getByRole('link', { name: '角色管理', exact: true })
    ).toBeVisible()
    await menu.getByRole('link', { name: '菜单管理', exact: true }).click()
    await expect(
        page.getByRole('heading', { name: '菜单管理', exact: true })
    ).toBeVisible()
    await expect(applications).toBeVisible()
    await applications
        .getByRole('link', { name: '业务工作台', exact: true })
        .click()
    await expect(page).toHaveURL(/\/system\/menus\?application=business$/)
    await expect(menu.getByRole('link', { name: '业务设置' })).toBeVisible()
    await expect(menu.getByRole('link', { name: '角色管理' })).toHaveCount(0)
    await page.reload()
    await expect(menu.getByRole('link', { name: '业务设置' })).toBeVisible()
    await expect(
        applications.getByRole('link', { name: '业务工作台' })
    ).toHaveAttribute('aria-current', 'true')
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 1440)
})

test('窄屏应用栏保留，菜单抽屉可用，撤权后入口与页面关闭', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    const state = await mockWorkspace(page)
    await page.goto('/')
    const applications = page.getByRole('navigation', { name: '应用导航' })
    await applications
        .getByRole('link', { name: '系统管理', exact: true })
        .click()
    await page.getByRole('button', { name: '展开应用菜单' }).click()
    const drawer = page.getByRole('dialog', { name: '应用菜单' })
    await expect(
        drawer.getByRole('link', { name: '菜单管理', exact: true })
    ).toBeVisible()
    await drawer.getByRole('link', { name: '菜单管理', exact: true }).click()
    await expect(drawer).not.toBeVisible()
    state.allowed = false
    await page.getByRole('button', { name: '刷新权限与菜单' }).click()
    await expect(
        applications.getByRole('link', { name: '系统管理', exact: true })
    ).toHaveCount(0)
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
})

test('菜单配置明确区分应用、分组、页面，并按现有树结构提交', async ({
    page,
}) => {
    const state = await mockWorkspace(page)
    await page.goto('/system/menus')
    const create = async (name: string) => {
        await page
            .getByRole('button', { name: '新增菜单', exact: true })
            .click()
        const dialog = page.getByRole('dialog', { name: '新增菜单' })
        await dialog.getByRole('textbox').first().fill(name)
        return dialog
    }
    let dialog = await create('数据工作台')
    await expect(
        dialog.getByText('应用显示在最左侧应用栏，内部配置分组和页面。')
    ).toBeVisible()
    await dialog.getByRole('button', { name: '保存菜单' }).click()
    await expect(dialog).not.toBeVisible()
    expect(state.writes[0]).toMatchObject({
        kind: 'DIRECTORY',
        parentId: null,
        entryCode: null,
    })
    await expect(
        page
            .getByRole('navigation', { name: '应用导航' })
            .getByRole('link', { name: '数据工作台' })
    ).toHaveCount(0)
    dialog = await create('业务分组')
    await dialog.locator('.el-select').nth(0).click()
    await page.getByRole('option', { name: '分组', exact: true }).click()
    await dialog.locator('.el-select').nth(1).click()
    await page.getByRole('option', { name: '数据工作台', exact: true }).click()
    await dialog.getByRole('button', { name: '保存菜单' }).click()
    await expect(dialog).not.toBeVisible()
    expect(state.writes[1]).toMatchObject({
        kind: 'DIRECTORY',
        parentId: 'created-1',
        entryCode: null,
    })
    dialog = await create('业务页面')
    await dialog.locator('.el-select').nth(0).click()
    await page.getByRole('option', { name: '页面', exact: true }).click()
    await dialog.locator('.el-select').nth(1).click()
    await page.getByRole('option', { name: '业务分组', exact: true }).click()
    await dialog.locator('.el-select').nth(2).click()
    await page.getByRole('option', { name: '菜单管理', exact: true }).click()
    await dialog.getByRole('button', { name: '保存菜单' }).click()
    await expect(dialog).not.toBeVisible()
    expect(state.writes[2]).toMatchObject({
        kind: 'ENTRY',
        parentId: 'created-2',
        entryCode: 'system.menus',
    })
    await expect(
        page
            .getByRole('navigation', { name: '应用导航' })
            .getByRole('link', { name: '数据工作台', exact: true })
    ).toBeVisible()
})
