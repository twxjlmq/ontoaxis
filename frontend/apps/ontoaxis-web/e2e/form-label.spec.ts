import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('角色名称必填，编码可留空或手填，提示支持悬停和聚焦', async ({ page }) => {
    await mockWorkspace(page)
    const writes: Record<string, unknown>[] = []
    await page.route('**/api/system/role/create', async (route) => {
        const body = route.request().postDataJSON()
        writes.push(body)
        await route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    ...body,
                    code: body.code || 'role_0123456789abcdef0123456789abcdef',
                    id: '00000000-0000-4000-8000-000000000001',
                    builtin: false,
                    version: 0,
                },
            },
        })
    })
    await page.goto('/system/roles')
    await page.getByRole('button', { name: '新增角色', exact: true }).click()
    const dialog = page.getByRole('dialog', { name: '新增角色', exact: true })
    const code = dialog.getByRole('textbox', { name: '角色编码', exact: true })
    await expect(code).toHaveAttribute('placeholder', /留空.*自动生成/)
    await expect(
        code.locator('xpath=ancestor::div[contains(@class, "el-form-item")][1]')
    ).not.toHaveClass(/is-required/)
    const help = dialog.getByRole('button', {
        name: '角色编码说明',
        exact: true,
    })
    await help.hover()
    await expect(page.getByRole('tooltip')).toContainText('创建后不可修改')
    await dialog
        .getByRole('textbox', { name: '角色名称', exact: true })
        .fill('')
    await dialog.getByRole('button', { name: '保存', exact: true }).click()
    expect(writes).toHaveLength(0)
    await dialog
        .getByRole('textbox', { name: '角色名称', exact: true })
        .fill('数据观察员')
    await dialog.getByRole('button', { name: '保存', exact: true }).click()
    await expect(dialog).not.toBeVisible()
    expect(writes[0]).toEqual({ name: '数据观察员', enabled: true })
    await page.getByRole('button', { name: '新增角色', exact: true }).click()
    await help.focus()
    await expect(page.getByRole('tooltip')).toContainText('留空')
    await code.fill('Bad.Code')
    await dialog
        .getByRole('textbox', { name: '角色名称', exact: true })
        .fill('人工编码角色')
    await dialog.getByRole('button', { name: '保存', exact: true }).click()
    expect(writes).toHaveLength(1)
    await code.fill('custom_reader')
    await dialog.getByRole('button', { name: '保存', exact: true }).click()
    await expect(dialog).not.toBeVisible()
    expect(writes[1]).toMatchObject({
        code: 'custom_reader',
        name: '人工编码角色',
    })
})

test('菜单字段复用问号提示，深色和窄屏提示不撑宽页面', async ({ page }) => {
    await mockWorkspace(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.setViewportSize({ width: 390, height: 844 })
    await page.goto('/system/menus')
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    const dialog = page.getByRole('dialog', { name: '新增菜单', exact: true })
    await dialog.getByRole('button', { name: '类型说明', exact: true }).hover()
    await expect(page.getByRole('tooltip')).toContainText('应用')
    await page.mouse.move(1, 1)
    await dialog.getByRole('button', { name: '排序说明', exact: true }).focus()
    await expect(
        page.getByRole('tooltip', { name: '数字越小越靠前。', exact: true })
    ).toBeVisible()
    await expect(dialog.locator('.ont-field-help, .ont-form-note')).toHaveCount(
        0
    )
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await dialog.getByRole('button', { name: '启用说明', exact: true }).focus()
    await expect(
        page.getByRole('tooltip', {
            name: '停用后，该菜单及其下级不显示在导航中。',
            exact: true,
        })
    ).toBeVisible()
})

test('编辑、嵌套图标弹窗及删除确认均不因遮罩点击关闭', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/system/role/list?**', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    items: [
                        {
                            id: '00000000-0000-4000-8000-000000000001',
                            code: 'reader',
                            name: '读取者',
                            enabled: true,
                            builtin: false,
                            version: 0,
                        },
                    ],
                    total: 1,
                    page: 1,
                    pageSize: 20,
                },
            },
        })
    )
    await page.goto('/system/roles')
    await page.getByRole('button', { name: '新增角色', exact: true }).click()
    const role = page.getByRole('dialog', { name: '新增角色', exact: true })
    await role
        .getByRole('textbox', { name: '角色名称', exact: true })
        .fill('未保存角色')
    await page.mouse.click(4, 4)
    await expect(role).toBeVisible()
    await expect(
        role.getByRole('textbox', { name: '角色名称', exact: true })
    ).toHaveValue('未保存角色')
    await role.getByRole('button', { name: '取消', exact: true }).click()
    await page.getByRole('button', { name: '删除', exact: true }).click()
    await page.mouse.click(4, 4)
    await expect(
        page.getByRole('button', { name: '确定', exact: true })
    ).toBeVisible()
    await page.getByRole('button', { name: '取消', exact: true }).click()
    await page.goto('/system/menus')
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    const menu = page.getByRole('dialog', { name: '新增菜单', exact: true })
    await menu
        .getByRole('button', { name: '选择菜单图标', exact: true })
        .click()
    const picker = page.getByRole('dialog', { name: '选择图标', exact: true })
    await page.mouse.click(4, 4)
    await expect(picker).toBeVisible()
    await expect(menu).toBeVisible()
    await picker.getByRole('button', { name: '取消', exact: true }).click()
    await page.mouse.click(4, 4)
    await expect(menu).toBeVisible()
    await menu.getByRole('button', { name: '取消', exact: true }).click()
    await page
        .getByRole('row')
        .filter({ hasText: '角色管理' })
        .getByRole('button', { name: '删除', exact: true })
        .click()
    await page.mouse.click(4, 4)
    await expect(
        page.getByRole('button', { name: '确定', exact: true })
    ).toBeVisible()
    await page.getByRole('button', { name: '取消', exact: true }).click()
})
