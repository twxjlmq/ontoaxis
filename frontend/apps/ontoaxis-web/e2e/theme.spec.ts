import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('默认跟随系统，系统变化时立即更新主题', async ({ page }) => {
    await mockWorkspace(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.goto('/')
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect(
        page.getByRole('button', { name: '切换外观主题，当前跟随系统' })
    ).toBeVisible()
    await page.emulateMedia({ colorScheme: 'light' })
    await expect(page.locator('html')).not.toHaveClass(/dark/)
})

test('手动选择覆盖系统设置并在刷新后保留，可重新跟随系统', async ({ page }) => {
    await mockWorkspace(page)
    await page.emulateMedia({ colorScheme: 'light' })
    await page.goto('/')
    await page.getByRole('button', { name: /切换外观主题/ }).click()
    await page.getByRole('menuitem', { name: '深色模式', exact: true }).click()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.reload()
    await expect(
        page.getByRole('button', { name: '切换外观主题，当前深色模式' })
    ).toBeVisible()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.emulateMedia({ colorScheme: 'light' })
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.getByRole('button', { name: /切换外观主题/ }).click()
    await page.getByRole('menuitem', { name: '浅色模式', exact: true }).click()
    await expect(page.locator('html')).not.toHaveClass(/dark/)
    await page.getByRole('button', { name: /切换外观主题/ }).click()
    await page.getByRole('menuitem', { name: '跟随系统', exact: true }).click()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.emulateMedia({ colorScheme: 'light' })
    await expect(page.locator('html')).not.toHaveClass(/dark/)
})

test('多个标签同步主题，清除或非法配置时回到跟随系统', async ({
    page,
    context,
}) => {
    await mockWorkspace(page)
    await page.goto('/')
    const other = await context.newPage()
    await mockWorkspace(other)
    await other.emulateMedia({ colorScheme: 'light' })
    await other.goto('/')
    await page.getByRole('button', { name: /切换外观主题/ }).click()
    await page.getByRole('menuitem', { name: '深色模式', exact: true }).click()
    await expect(other.locator('html')).toHaveClass(/dark/)
    await page.evaluate(() => localStorage.setItem('ontoaxis.theme', 'invalid'))
    await expect(other.locator('html')).not.toHaveClass(/dark/)
    await other.reload()
    await expect(
        other.getByRole('button', { name: '切换外观主题，当前跟随系统' })
    ).toBeVisible()
    await page.evaluate(() => localStorage.setItem('ontoaxis.theme', 'dark'))
    await expect(other.locator('html')).toHaveClass(/dark/)
    await page.evaluate(() => localStorage.clear())
    await expect(other.locator('html')).not.toHaveClass(/dark/)
})

test('主题偏好无法读写时仍可切换，登录页也提供主题入口', async ({ page }) => {
    await page.addInitScript(() => {
        const getItem = Storage.prototype.getItem
        const setItem = Storage.prototype.setItem
        Storage.prototype.getItem = function (key: string) {
            if (key === 'ontoaxis.theme')
                throw new DOMException('blocked', 'SecurityError')
            return getItem.call(this, key)
        }
        Storage.prototype.setItem = function (key: string, value: string) {
            if (key === 'ontoaxis.theme')
                throw new DOMException('blocked', 'QuotaExceededError')
            return setItem.call(this, key, value)
        }
    })
    await page.route('**/api/session/current', (route) =>
        route.fulfill({ status: 401, json: { code: 401, msg: '未登录' } })
    )
    await page.emulateMedia({ colorScheme: 'light' })
    await page.goto('/')
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis', exact: true })
    ).toBeVisible()
    const trigger = page.getByRole('button', { name: /切换外观主题/ })
    await trigger.focus()
    await page.keyboard.press('Enter')
    await page.getByRole('menuitem', { name: '深色模式', exact: true }).click()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect(page.locator('.ont-login-card')).toHaveCSS(
        'background-color',
        'rgb(20, 20, 20)'
    )
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(trigger).toBeVisible()
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
})

test('深色主题覆盖工作台、列表和传送到body的弹窗与菜单', async ({ page }) => {
    await mockWorkspace(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.goto('/system/roles')
    await expect(page.locator('.ont-workspace-header')).toHaveCSS(
        'background-color',
        'rgb(20, 20, 20)'
    )
    await expect(page.locator('.ont-list-card')).toHaveCSS(
        'background-color',
        'rgb(20, 20, 20)'
    )
    await page.getByRole('button', { name: '新增角色', exact: true }).click()
    const dialog = page.getByRole('dialog', { name: '新增角色', exact: true })
    await expect(dialog.locator('.el-dialog')).toHaveCSS(
        'background-color',
        'rgb(20, 20, 20)'
    )
    await dialog.getByRole('button', { name: '取消', exact: true }).click()
    await page.getByRole('button', { name: '用户菜单：OntoAxis Admin' }).click()
    await expect(page.locator('.ont-account-summary')).toHaveCSS(
        'background-color',
        'rgb(38, 39, 39)'
    )
    await page.keyboard.press('Escape')
    await page.goto('/system/menus')
    await page.getByRole('button', { name: '新增菜单', exact: true }).click()
    const menuEditor = page.getByRole('dialog', {
        name: '新增菜单',
        exact: true,
    })
    await expect(menuEditor.locator('.el-dialog')).toHaveCSS(
        'background-color',
        'rgb(20, 20, 20)'
    )
    await menuEditor
        .getByRole('button', { name: '选择菜单图标', exact: true })
        .click()
    const iconPicker = page.getByRole('dialog', {
        name: '选择图标',
        exact: true,
    })
    await expect(iconPicker.locator('.el-dialog')).toHaveCSS(
        'background-color',
        'rgb(20, 20, 20)'
    )
    await page.keyboard.press('Escape')
    await expect(iconPicker).not.toBeVisible()
    await menuEditor.getByRole('button', { name: '取消', exact: true }).click()
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(
        page.getByRole('button', { name: /切换外观主题/ })
    ).toBeVisible()
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
})
