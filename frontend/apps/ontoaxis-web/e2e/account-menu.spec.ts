import { expect, test } from '@playwright/test'
import type { Page } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

async function mockLogout(page: Page) {
    await mockWorkspace(page)
    const state = {
        loggedOut: false,
        csrfFails: false,
        csrfQueries: 0,
        logoutRequests: 0,
    }
    await page.route('**/api/session/current', (route) =>
        route.fulfill(
            state.loggedOut
                ? { status: 401, json: { code: 401, msg: '请登录' } }
                : {
                      json: {
                          code: 200,
                          msg: '成功',
                          data: {
                              subject: 'operator',
                              username: 'ontoaxis',
                              displayName: '测试姓名',
                              administrator: true,
                          },
                      },
                  }
        )
    )
    await page.route('**/api/session/csrf', (route) => {
        state.csrfQueries++
        return route.fulfill(
            state.csrfFails
                ? { status: 500, json: { code: 500, msg: 'unavailable' } }
                : {
                      json: {
                          code: 200,
                          msg: '成功',
                          data: {
                              token: 'fresh-csrf',
                              headerName: 'X-CSRF-TOKEN',
                              parameterName: '_csrf',
                          },
                      },
                  }
        )
    })
    await page.route('**/logout', async (route) => {
        expect(route.request().method()).toBe('POST')
        expect(
            new URLSearchParams(route.request().postData() || '').get('_csrf')
        ).toBe('fresh-csrf')
        state.logoutRequests++
        state.loggedOut = true
        await route.fulfill({ status: 302, headers: { Location: '/' } })
    })
    return state
}

test('独立大头像点击展开用户信息，支持Escape/键盘，选择安全退出才提交CSRF表单', async ({
    page,
}) => {
    const state = await mockLogout(page)
    await page.goto('/')
    const trigger = page.getByRole('button', {
        name: '用户菜单：测试姓名',
        exact: true,
    })
    await expect(trigger.locator('.ont-account-avatar')).toBeVisible()
    await expect(trigger.locator('.ont-account-name')).toHaveCount(0)
    await expect(trigger.locator('svg')).toHaveCount(0)
    expect(
        (await trigger.locator('.ont-account-avatar').boundingBox())?.width
    ).toBe(40)
    await expect(
        page.getByRole('menuitem', { name: '安全退出' })
    ).not.toBeVisible()
    await trigger.click()
    await expect(
        page.getByRole('region', { name: '当前用户信息' })
    ).toBeVisible()
    await expect(page.locator('.ont-account-name')).toHaveText('测试姓名')
    await expect(page.locator('.ont-account-username')).toHaveText(
        '用户名：ontoaxis'
    )
    await expect(page.getByRole('menuitem', { name: '安全退出' })).toBeVisible()
    expect(state.csrfQueries).toBe(0)
    expect(state.logoutRequests).toBe(0)
    await page.keyboard.press('Escape')
    await expect(
        page.getByRole('menuitem', { name: '安全退出' })
    ).not.toBeVisible()
    await trigger.focus()
    await page.keyboard.press('Enter')
    await expect(page.getByRole('menuitem', { name: '安全退出' })).toBeVisible()
    await page.getByRole('menuitem', { name: '安全退出' }).click()
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis', exact: true })
    ).toBeVisible()
    expect(state.csrfQueries).toBe(1)
    expect(state.logoutRequests).toBe(1)
})

test('CSRF获取失败不退出，账号菜单恢复可操作后可重新安全退出', async ({
    page,
}) => {
    const state = await mockLogout(page)
    state.csrfFails = true
    await page.goto('/')
    const trigger = page.getByRole('button', {
        name: '用户菜单：测试姓名',
        exact: true,
    })
    await trigger.click()
    await page.getByRole('menuitem', { name: '安全退出' }).click()
    await expect(page.getByRole('alert')).toBeVisible()
    await expect(trigger).toBeEnabled()
    expect(state.logoutRequests).toBe(0)
    state.csrfFails = false
    await trigger.click()
    await page.getByRole('menuitem', { name: '安全退出' }).click()
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis', exact: true })
    ).toBeVisible()
    expect(state.csrfQueries).toBe(2)
    expect(state.logoutRequests).toBe(1)
})

test('系统设置图标和文字使用相同行盒且垂直居中，窄屏账号入口无溢出', async ({
    page,
}) => {
    await mockLogout(page)
    await page.goto('/')
    const settings = page.getByRole('link', {
        name: '打开系统设置',
        exact: true,
    })
    for (const width of [1440, 390]) {
        await page.setViewportSize({ width, height: 960 })
        const bounds = await settings.evaluate((element) => {
            const icon = element.querySelector('svg'),
                label = element.querySelector('span')
            if (!icon || !label) throw new Error('设置入口缺少图标或文字')
            const a = icon.getBoundingClientRect(),
                b = label.getBoundingClientRect()
            return {
                iconHeight: a.height,
                labelHeight: b.height,
                centerDelta: Math.abs(a.y + a.height / 2 - b.y - b.height / 2),
                height: element.getBoundingClientRect().height,
                defaultHeight: parseFloat(
                    getComputedStyle(element).getPropertyValue(
                        '--el-component-size'
                    )
                ),
            }
        })
        expect(
            Math.abs(bounds.iconHeight - bounds.labelHeight)
        ).toBeLessThanOrEqual(0.5)
        expect(bounds.centerDelta).toBeLessThanOrEqual(0.5)
        expect(bounds.height).toBe(bounds.defaultHeight)
        await expect(
            page.getByRole('button', {
                name: '用户菜单：测试姓名',
                exact: true,
            })
        ).toBeVisible()
        await page
            .getByRole('button', { name: '用户菜单：测试姓名', exact: true })
            .click()
        const panel = page.getByRole('region', { name: '当前用户信息' })
        await expect(panel).toBeVisible()
        const panelBounds = await panel.boundingBox()
        if (!panelBounds) throw new Error('账号面板没有可见布局')
        expect(panelBounds.x).toBeGreaterThanOrEqual(0)
        expect(panelBounds.x + panelBounds.width).toBeLessThanOrEqual(width)
        // 窄屏面板会覆盖页标题，点击应用栏中部空白验证外部关闭。
        await page.mouse.click(20, 500)
        await expect(panel).not.toBeVisible()
        await expect(page.locator('body')).toHaveJSProperty(
            'scrollWidth',
            width
        )
    }
})
