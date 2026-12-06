import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('账号优先姓名昵称，用户名保留提示，产品品牌独立显示', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/session/current', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    subject: 'operator',
                    username: 'ontoaxis',
                    displayName: '本枢 本体',
                    administrator: true,
                },
            },
        })
    )
    await page.goto('/')
    await page.getByRole('button', { name: '用户菜单：本枢 本体' }).click()
    await expect(page.locator('.ont-account-name')).toHaveText('本枢 本体')
    await expect(
        page.getByRole('heading', { name: '你好，本枢 本体', exact: true })
    ).toBeVisible()
    await expect(page.locator('.ont-rail-avatar')).toHaveAttribute(
        'title',
        '本枢 本体'
    )
    await expect(page.locator('.ont-account-username')).toHaveText(
        '用户名：ontoaxis'
    )
    await expect(page.locator('.ont-workspace-title')).toHaveText('OntoAxis')
})

test('设置、刷新与退出菜单保持统一操作字体，用户信息独立排版', async ({
    page,
}) => {
    await page.setViewportSize({ width: 1440, height: 960 })
    await mockWorkspace(page)
    await page.goto('/')
    await expect(
        page.getByRole('heading', { name: '工作空间', exact: true })
    ).toBeVisible()
    const typography = await page
        .locator('.ont-header-actions')
        .evaluate((root) =>
            Array.from(
                root.querySelectorAll('.ont-settings-entry, .ont-action-label')
            ).map((element) => {
                const style = getComputedStyle(element)
                return {
                    fontSize: style.fontSize,
                    fontFamily: style.fontFamily,
                    fontWeight: style.fontWeight,
                }
            })
        )
    expect(typography).toHaveLength(2)
    await page.getByRole('button', { name: '用户菜单：OntoAxis Admin' }).click()
    typography.push(
        await page
            .getByRole('menuitem', { name: '安全退出' })
            .evaluate((element) => {
                const style = getComputedStyle(element)
                return {
                    fontSize: style.fontSize,
                    fontFamily: style.fontFamily,
                    fontWeight: style.fontWeight,
                }
            })
    )
    await page.keyboard.press('Escape')
    expect(new Set(typography.map((style) => style.fontSize)).size).toBe(1)
    expect(new Set(typography.map((style) => style.fontFamily)).size).toBe(1)
    expect(new Set(typography.map((style) => style.fontWeight)).size).toBe(1)
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(
        page.getByRole('link', { name: '打开系统设置', exact: true })
    ).toBeVisible()
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
})

for (const [username, expected] of [
    ['ontoaxis', 'ontoaxis'],
    ['', '未知用户'],
]) {
    test(`空白姓名回退为${expected}，品牌保持OntoAxis`, async ({ page }) => {
        await mockWorkspace(page)
        await page.route('**/api/session/current', (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: {
                        subject: 'operator',
                        username,
                        displayName: '  ',
                        administrator: true,
                    },
                },
            })
        )
        await page.goto('/')
        await page
            .getByRole('button', { name: `用户菜单：${expected}` })
            .click()
        await expect(page.locator('.ont-account-name')).toHaveText(expected)
        await expect(page.locator('.ont-workspace-title')).toHaveText(
            'OntoAxis'
        )
    })
}
