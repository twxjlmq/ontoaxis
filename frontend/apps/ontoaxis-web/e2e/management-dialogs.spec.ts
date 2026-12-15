import { expect, test } from '@playwright/test'
import { expectActionIcons } from './fixtures/actions'
import { mockWorkspace } from './fixtures/workspace'

test('图标库离线加载，支持搜索预览、取消、确认、保存与重新打开', async ({
    page,
}) => {
    const state = await mockWorkspace(page)
    const external: string[] = []
    page.on('request', (request) => {
        const url = new URL(request.url())
        if (url.protocol.startsWith('http') && url.hostname !== 'localhost')
            external.push(url.origin)
    })
    await page.goto('/system/menus')
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    const editor = page.getByRole('dialog', { name: '新增菜单', exact: true })
    await expect(
        editor.getByRole('textbox', { name: '名称', exact: true })
    ).toHaveAttribute('placeholder', /请输入/)
    await editor
        .getByRole('textbox', { name: '名称', exact: true })
        .fill('图标菜单')
    const trigger = editor.getByRole('button', {
        name: '选择菜单图标',
        exact: true,
    })
    await trigger.click()
    const picker = page.getByRole('dialog', { name: '选择图标', exact: true })
    await expect(picker.locator('.ont-icon-choice')).toHaveCount(60)
    await expectActionIcons(picker, ['取消', '使用图标'])
    const firstIcon = await picker
        .locator('.ont-icon-choice')
        .first()
        .getAttribute('aria-label')
    await picker.getByRole('button', { name: '下一页', exact: true }).click()
    await expect(
        picker.locator('.ont-icon-choice').first()
    ).not.toHaveAttribute('aria-label', firstIcon || '')
    await picker
        .getByRole('textbox', { name: '搜索图标' })
        .fill('不存在的图标xyz')
    await expect(
        picker.getByText('没有匹配的图标，请尝试其他关键词')
    ).toBeVisible()
    await picker.getByRole('textbox', { name: '搜索图标' }).fill('数据')
    await picker
        .getByRole('button', { name: '选择图标 database', exact: true })
        .click()
    await picker.getByRole('button', { name: '取消', exact: true }).click()
    await expect(picker).not.toBeVisible()
    await expect(trigger).toContainText('Menu')
    await trigger.click()
    await picker.getByRole('textbox', { name: '搜索图标' }).fill('database')
    const database = picker.getByRole('button', {
        name: '选择图标 database',
        exact: true,
    })
    await expect(database.locator('svg')).toBeVisible()
    await database.click()
    await picker.getByRole('button', { name: '使用图标', exact: true }).click()
    await expect(trigger).toContainText('lucide:database')
    await editor.getByRole('button', { name: '保存菜单', exact: true }).click()
    await expect(editor).not.toBeVisible()
    expect(state.writes[0]).toMatchObject({
        name: '图标菜单',
        icon: 'lucide:database',
    })
    await page
        .getByRole('row')
        .filter({ hasText: '图标菜单' })
        .getByRole('button', { name: '编辑', exact: true })
        .click()
    const edit = page.getByRole('dialog', { name: '编辑菜单', exact: true })
    await expect(
        edit.getByRole('button', { name: '选择菜单图标' })
    ).toContainText('lucide:database')
    await edit.getByRole('button', { name: '选择菜单图标' }).click()
    await picker.getByRole('textbox', { name: '搜索图标' }).fill('database')
    await expect(
        picker.getByRole('button', { name: '选择图标 database', exact: true })
    ).toHaveAttribute('aria-pressed', 'true')
    await page.keyboard.press('Escape')
    await expect(picker).not.toBeVisible()
    await expect(edit).toBeVisible()
    expect(external).toEqual([])
})

test('新增角色与菜单使用同一弹窗排版和输入提示，窄屏内不溢出', async ({
    page,
}) => {
    await mockWorkspace(page)
    await page.goto('/system/roles')
    await page.getByRole('button', { name: '新增角色', exact: true }).click()
    const role = page.getByRole('dialog', { name: '新增角色', exact: true })
    await expect(
        role.getByRole('textbox', { name: '角色编码', exact: true })
    ).toHaveAttribute('placeholder', /留空.*自动生成/)
    await expect(
        role.getByRole('textbox', { name: '角色名称', exact: true })
    ).toHaveAttribute('placeholder', /请输入/)
    const titleStyle = await role
        .locator('.ont-dialog-title')
        .evaluate((node) => ({
            font: getComputedStyle(node).fontSize,
            weight: getComputedStyle(node).fontWeight,
        }))
    await role.getByRole('button', { name: '取消', exact: true }).click()
    await page.goto('/system/menus')
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    const menu = page.getByRole('dialog', { name: '新增菜单', exact: true })
    expect(
        await menu.locator('.ont-dialog-title').evaluate((node) => ({
            font: getComputedStyle(node).fontSize,
            weight: getComputedStyle(node).fontWeight,
        }))
    ).toEqual(titleStyle)
    await page.setViewportSize({ width: 390, height: 844 })
    const bounds = await menu.boundingBox()
    if (!bounds) throw new Error('菜单弹窗不可见')
    expect(bounds.x).toBeGreaterThanOrEqual(0)
    expect(bounds.x + bounds.width).toBeLessThanOrEqual(390)
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await menu.getByRole('button', { name: '选择菜单图标' }).click()
    const picker = page.getByRole('dialog', { name: '选择图标', exact: true })
    await expect(picker.locator('.ont-icon-choice')).toHaveCount(60)
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
})
