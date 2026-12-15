import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

const darkSurface = 'rgb(28, 28, 30)'

function luminance(rgb: string) {
    const [r, g, b] = (rgb.match(/\d+/g) ?? []).map((component) => {
        const value = Number(component) / 255
        return value <= 0.04045
            ? value / 12.92
            : ((value + 0.055) / 1.055) ** 2.4
    })
    return 0.2126 * r + 0.7152 * g + 0.0722 * b
}

test('浅色和深色下的主按钮、导航选中项与说明文字均清晰可读', async ({
    page,
}) => {
    await mockWorkspace(page)
    await page.goto('/system/roles?application=system')
    const create = page.getByRole('button', { name: '新增角色' })
    await expect(create).toBeEnabled()
    for (const colorScheme of ['light', 'dark'] as const) {
        await page.emulateMedia({ colorScheme })
        await expect(page.locator('html')).toHaveCSS(
            'color-scheme',
            colorScheme
        )
        for (const selector of [
            '.ont-list-toolbar-actions button',
            '.ont-navigation-tree .is-selected',
            '.ont-list-heading p',
        ]) {
            const contrast = async () => {
                const [fg, bg] = await page
                    .locator(selector)
                    .first()
                    .evaluate((el) => {
                        let parent = el
                        while (
                            parent.parentElement &&
                            getComputedStyle(parent).backgroundColor ===
                                'rgba(0, 0, 0, 0)'
                        ) {
                            parent = parent.parentElement
                        }
                        return [
                            getComputedStyle(el).color,
                            getComputedStyle(parent).backgroundColor,
                        ]
                    })
                const values = [luminance(fg), luminance(bg)]
                return (
                    (Math.max(...values) + 0.05) / (Math.min(...values) + 0.05)
                )
            }
            await expect
                .poll(contrast, { message: selector })
                .toBeGreaterThanOrEqual(4.5)
        }
    }
})

test('导航、管理列表与账号浮层共用卡片主题，窄屏同步调整间距', async ({
    page,
}) => {
    await mockWorkspace(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    const appearance = (selector: string) =>
        page
            .locator(selector)
            .first()
            .evaluate((card) => {
                const style = getComputedStyle(card)
                return {
                    background: style.backgroundColor,
                    border: style.border,
                    radius: style.borderRadius,
                    padding: style.getPropertyValue('--el-card-padding').trim(),
                }
            })
    await page.goto('/')
    const home = await appearance('.ont-navigation-card')
    await page.screenshot({
        path: '../.local/appearance-home-dark.png',
        animations: 'disabled',
    })
    expect(home.padding).toBe('20px')
    await page.goto('/settings')
    expect(await appearance('.ont-navigation-card')).toEqual(home)
    await page.goto('/system/roles')
    const list = page.locator('.ont-list-card')
    await expect(list).toHaveCSS('box-shadow', 'none')
    expect(await appearance('.ont-list-card')).toEqual(home)
    await page.getByRole('button', { name: '用户菜单：OntoAxis Admin' }).click()
    await expect(page.locator('.ont-account-summary')).toBeVisible()
    expect(await appearance('.ont-account-summary')).toEqual(home)
    await page.setViewportSize({ width: 390, height: 844 })
    expect((await appearance('.ont-list-card')).padding).toBe('14px')
    expect((await appearance('.ont-account-summary')).padding).toBe('14px')
})

test('默认跟随系统，系统变化时立即更新主题', async ({ page }) => {
    await mockWorkspace(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.goto('/')
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect(page.locator('html')).toHaveCSS('color-scheme', 'dark')
    await expect(
        page.getByRole('button', { name: '切换外观主题，当前跟随系统' })
    ).toBeVisible()
    await page.emulateMedia({ colorScheme: 'light' })
    await expect(page.locator('html')).not.toHaveClass(/dark/)
    await expect(page.locator('.ont-application-grid')).toBeVisible()
    await page.screenshot({
        path: '../.local/appearance-home.png',
        animations: 'disabled',
    })
    await page.goto('/settings')
    await expect(page.getByRole('heading', { name: '系统设置' })).toBeVisible()
    await page.screenshot({
        path: '../.local/appearance-settings.png',
        animations: 'disabled',
    })
    await page.setViewportSize({ width: 390, height: 844 })
    await page.goto('/')
    const shortcut = page
        .locator('.ont-home-tools')
        .getByRole('link', { name: '角色管理' })
    await expect(shortcut).toBeVisible()
    await page.screenshot({
        path: '../.local/appearance-home-mobile.png',
        animations: 'disabled',
    })
    await shortcut.click()
    await expect(page.getByRole('heading', { name: '角色管理' })).toBeVisible()
    await page.screenshot({
        path: '../.local/appearance-roles-mobile.png',
        animations: 'disabled',
    })
    await expect(page.locator('html')).toHaveCSS('color-scheme', 'light')
})

test('手选与系统同色也固定偏好，恢复跟随后兼容原有存储值', async ({ page }) => {
    await mockWorkspace(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.goto('/')
    const trigger = page.getByRole('button', { name: /切换外观主题/ })
    await trigger.click()
    await page.getByRole('menuitem', { name: '深色模式', exact: true }).click()
    await page.emulateMedia({ colorScheme: 'light' })
    await page.reload()
    await expect(trigger).toHaveAccessibleName('切换外观主题，当前深色模式')
    await expect(page.locator('html')).toHaveCSS('color-scheme', 'dark')
    await trigger.click()
    await page.getByRole('menuitem', { name: '跟随系统', exact: true }).click()
    await expect(page.locator('html')).toHaveCSS('color-scheme', 'light')
    expect(
        await page.evaluate(() => localStorage.getItem('ontoaxis.theme'))
    ).toBe('system')
    expect(
        await page.evaluate(() => localStorage.getItem('vueuse-color-scheme'))
    ).toBeNull()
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
    await page.screenshot({
        path: '../.local/appearance-login.png',
        animations: 'disabled',
    })
    await trigger.focus()
    await page.keyboard.press('Enter')
    await page.getByRole('menuitem', { name: '深色模式', exact: true }).click()
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect(page.locator('.ont-login-card')).toHaveCSS(
        'background-color',
        darkSurface
    )
    await page.screenshot({
        path: '../.local/appearance-login-dark.png',
        animations: 'disabled',
    })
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
        darkSurface
    )
    await expect(page.locator('.ont-list-card')).toHaveCSS(
        'background-color',
        darkSurface
    )
    await page.getByRole('button', { name: '新增角色', exact: true }).click()
    const dialog = page.getByRole('dialog', { name: '新增角色', exact: true })
    await expect(dialog.locator('.el-dialog')).toHaveCSS(
        'background-color',
        darkSurface
    )
    await dialog.getByRole('button', { name: '取消', exact: true }).click()
    await page.getByRole('button', { name: '用户菜单：OntoAxis Admin' }).click()
    await expect(page.locator('.ont-account-summary')).toHaveCSS(
        'background-color',
        darkSurface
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
        darkSurface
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
        darkSurface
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
