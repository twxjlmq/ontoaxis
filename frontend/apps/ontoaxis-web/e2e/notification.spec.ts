import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('从工作台读取消息、管理未读状态和通知偏好', async ({ page }) => {
    await mockWorkspace(page)
    let entries = [
        {
            id: 'first',
            title: '已分配新角色',
            sentAt: '2026-12-15T08:00:00Z',
            read: false,
            personalToken: false,
        },
        {
            id: 'second',
            title: '已创建个人令牌',
            sentAt: '2026-12-15T09:00:00Z',
            read: false,
            personalToken: true,
        },
    ]
    let prefs = { roles: true, tokens: true, automation: true }
    await page.route('**/api/system/notification/**', async (route) => {
        const url = new URL(route.request().url())
        const path = url.pathname.split('/').at(-1)
        let data: unknown
        if (path === 'unread-count')
            data = entries.filter((item) => !item.read).length
        if (path === 'list') {
            const items = entries.filter(
                (item) =>
                    url.searchParams.get('unreadOnly') !== 'true' || !item.read
            )
            data = { items, total: items.length, page: 1, pageSize: 10 }
        }
        if (path === 'read') {
            const item = entries.find((row) =>
                url.pathname.includes('/' + row.id + '/')
            )
            if (!item) {
                await route.fulfill({
                    status: 404,
                    json: { code: 404, msg: '消息已不可见' },
                })
                return
            }
            item.read = true
            data = { ...item, content: '你已获得“项目组”角色。' }
        }
        if (path === 'read-all') for (const item of entries) item.read = true
        if (path === 'preferences') {
            if (route.request().method() === 'POST')
                prefs = route.request().postDataJSON()
            data = prefs
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.setViewportSize({ width: 390, height: 844 })
    await page.goto('/')
    await page.getByRole('button', { name: '站内消息，2 条未读' }).click()
    const drawer = page.getByRole('dialog', { name: '站内消息' })
    await drawer.getByRole('button', { name: '已分配新角色' }).click()
    await expect(drawer.getByText('你已获得“项目组”角色。')).toBeVisible()
    await drawer.getByRole('button', { name: '返回消息列表' }).click()
    await drawer.getByText('未读', { exact: true }).click()
    await expect(
        drawer.getByRole('button', { name: '已分配新角色' })
    ).toHaveCount(0)
    await drawer.getByRole('button', { name: '全部标为已读' }).click()
    await expect(drawer.getByText('没有未读消息')).toBeVisible()
    await drawer.getByRole('button', { name: '通知偏好' }).click()
    await drawer.getByText('角色变动', { exact: true }).click()
    await drawer.getByText('自动化通知', { exact: true }).click()
    await drawer.getByRole('button', { name: '保存偏好' }).click()
    await expect.poll(() => prefs.roles).toBe(false)
    await expect.poll(() => prefs.automation).toBe(false)
    await drawer.getByText('全部', { exact: true }).click()
    const revoked = drawer.getByRole('button', { name: '已分配新角色' })
    await expect(revoked).toBeVisible()
    entries = entries.filter((item) => item.id !== 'first')
    await revoked.click()
    await expect(
        drawer.getByText('消息已不可见，请刷新消息列表。')
    ).toBeVisible()
    await expect(drawer.getByText('你已获得“项目组”角色。')).toHaveCount(0)
    await drawer.getByRole('button', { name: '刷新消息' }).click()
    await expect(revoked).toHaveCount(0)
    await page.keyboard.press('Escape')
    await page.getByRole('button', { name: '站内消息', exact: true }).click()
    await drawer.getByRole('button', { name: '通知偏好' }).click()
    await expect(
        drawer.getByRole('switch', { name: '角色变动', exact: true })
    ).not.toBeChecked()
    await expect(
        drawer.getByRole('switch', { name: '自动化通知', exact: true })
    ).not.toBeChecked()
    expect(
        await page.evaluate(
            () => document.documentElement.scrollWidth <= window.innerWidth
        )
    ).toBe(true)
})
