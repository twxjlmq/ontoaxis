import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('英文品牌及固定系统设置入口不依赖动态菜单', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: [] } })
    )
    await page.goto('/')
    await expect(page).toHaveTitle('OntoAxis')
    await expect(page.locator('.ont-workspace-title')).toHaveText('OntoAxis')
    await page.getByRole('link', { name: '打开系统设置', exact: true }).click()
    await expect(page).toHaveURL(/\/settings$/)
    await expect(
        page.getByRole('heading', { name: '系统设置', exact: true })
    ).toBeVisible()
    await expect(
        page.getByRole('textbox', { name: '搜索应用', exact: true })
    ).toHaveCount(0)
    await page.getByRole('link', { name: '菜单管理', exact: true }).click()
    await expect(
        page.getByRole('heading', { name: '菜单管理', exact: true })
    ).toBeVisible()
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    await expect(page.getByRole('dialog', { name: '新增菜单' })).toBeVisible()
})

test('无管理权限仍可发现设置入口，不能借设置页进入管理功能', async ({
    page,
}) => {
    const state = await mockWorkspace(page)
    state.allowed = false
    await page.setViewportSize({ width: 390, height: 844 })
    await page.goto('/')
    await page
        .getByRole('navigation', { name: '管理工具' })
        .getByRole('link', { name: '系统设置', exact: true })
        .click()
    await expect(
        page.getByText('当前账号暂无系统管理权限，请联系管理员授权。')
    ).toBeVisible()
    await expect(
        page.getByRole('link', { name: '菜单管理', exact: true })
    ).toHaveCount(0)
    await expect(
        page.getByRole('link', { name: '角色管理', exact: true })
    ).toHaveCount(0)
    await page.goto('/system/menus')
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    await expect(
        page.getByRole('button', { name: '新增菜单', exact: true })
    ).toHaveCount(0)
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
})

test('设置项按功能权限显示，角色权限不隐式开放菜单管理', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: ['system:authorization:manage'],
            },
        })
    )
    await page.goto('/settings')
    await expect(
        page.getByRole('heading', { name: '系统设置', exact: true })
    ).toBeVisible()
    await expect(
        page.getByRole('link', { name: '角色管理', exact: true })
    ).toBeVisible()
    await expect(
        page.getByRole('link', { name: '菜单管理', exact: true })
    ).toHaveCount(0)
    await page.getByRole('link', { name: '角色管理', exact: true }).click()
    await expect(
        page.getByRole('heading', { name: '角色管理', exact: true })
    ).toBeVisible()
})
