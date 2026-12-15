import { expect, test } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
const scope = { code: 'system:dictionary:read', name: '读取启用的字典项' }
const entry = {
    id: 'a',
    name: '同步工具',
    ownerSubject: 'owner',
    ownerName: '李明',
    scopes: [scope.code],
    version: 0,
    validAfter: '2026-12-15T00:00:00Z',
}
test('个人令牌只显示一次，轮换与撤销均需确认', async ({ page }) => {
    await configurationWorkspace(page)
    await page.route('**/api/system/profile', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    issuer: 'https://example.invalid',
                    subject: 'owner',
                    timeZone: 'UTC',
                },
            },
        })
    )
    let token = '',
        revoked = false
    await page.route('**/api/access/personal-token/**', async (route) => {
        const path = new URL(route.request().url()).pathname
        let data: unknown
        if (path.endsWith('/list'))
            data = {
                items: token
                    ? [
                          {
                              ...entry,
                              expiresAt: '2099-01-01T00:00:00Z',
                              revokedAt: revoked
                                  ? '2026-12-15T05:00:00Z'
                                  : null,
                          },
                      ]
                    : [],
                total: token ? 1 : 0,
            }
        else if (path.endsWith('/scopes')) data = [scope]
        else if (path.endsWith('/create')) {
            expect(route.request().postDataJSON()).toEqual({
                name: entry.name,
                scopes: entry.scopes,
                days: 7,
            })
            token = 'mock-once'
            data = { token }
        } else {
            expect(route.request().postDataJSON()).toEqual({ version: 0 })
            if (path.endsWith('/rotate')) {
                token = 'mock-rotated'
                data = { token }
            } else revoked = true
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/profile')
    await page.getByRole('button', { name: '管理个人访问令牌' }).click()
    await page.getByRole('button', { name: '创建令牌' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByPlaceholder('如每日同步').fill(entry.name)
    await dialog.getByText(scope.name).click()
    await dialog.getByRole('button', { name: '创建令牌' }).click()
    await expect(dialog.getByRole('textbox')).toHaveValue('mock-once')
    await dialog.getByText('已保存，关闭').click()
    await expect(page.locator('textarea')).toHaveCount(0)
    await page.getByRole('button', { name: '轮换' }).click()
    await dialog.getByRole('button', { name: '轮换' }).click()
    await expect(dialog.getByRole('textbox')).toHaveValue('mock-rotated')
    await dialog.getByText('已保存，关闭').click()
    await page.getByRole('button', { name: '撤销' }).click()
    await dialog.getByRole('button', { name: '撤销' }).click()
    await expect(page.getByText('已撤销')).toBeVisible()
    await expect(page.getByRole('button', { name: '轮换' })).toHaveCount(0)
    expect(
        await page.evaluate(() =>
            JSON.stringify([localStorage, sessionStorage])
        )
    ).not.toContain('mock-')
})
test('登记机器应用时按名称选择负责人和业务角色，支持停用与启用', async ({
    page,
}) => {
    await configurationWorkspace(page)
    let created = false,
        disabled = false
    const machine = {
        ...entry,
        clientId: 'sync',
        roleId: 'reader',
        purpose: '每日同步',
    }
    await page.route('**/api/access/machine-application/**', async (route) => {
        const path = new URL(route.request().url()).pathname
        let data: unknown
        if (path.endsWith('/list'))
            data = {
                items: created
                    ? [
                          {
                              ...machine,
                              revokedAt: disabled
                                  ? '2026-12-15T05:00:00Z'
                                  : null,
                          },
                      ]
                    : [],
                total: created ? 1 : 0,
            }
        else if (path.endsWith('/roles'))
            data = [{ id: 'reader', name: '读取人员', scopes: [scope] }]
        else if (path.endsWith('/owners'))
            data = {
                items: [
                    {
                        id: 'owner',
                        displayName: '李明',
                        username: 'ming',
                        enabled: true,
                    },
                ],
                total: 1,
            }
        else if (path.endsWith('/create')) {
            expect(route.request().postDataJSON()).toEqual({
                name: entry.name,
                ownerSubject: 'owner',
                purpose: machine.purpose,
                clientId: 'sync',
                roleId: 'reader',
                scopes: entry.scopes,
            })
            created = true
        } else disabled = path.endsWith('/disable')
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/machine-applications')
    await page.getByRole('button', { name: '登记应用' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByPlaceholder('如每日同步').fill(entry.name)
    await dialog.getByPlaceholder(/Client ID/).fill(machine.clientId)
    await dialog.getByPlaceholder('说明调用场景').fill(machine.purpose)
    await dialog.getByRole('combobox', { name: /负责人/ }).click()
    await page.getByRole('option', { name: '李明（ming）' }).click()
    await dialog.getByRole('combobox', { name: /业务角色/ }).press('Enter')
    await page.getByRole('option', { name: '读取人员' }).click()
    await dialog.getByText(scope.name).click()
    await dialog.getByRole('button', { name: '保存应用' }).click()
    await expect(page.getByText('李明', { exact: true })).toBeVisible()
    for (const action of ['停用', '启用']) {
        await page.getByRole('button', { name: action, exact: true }).click()
        await dialog.getByRole('button', { name: action, exact: true }).click()
        await expect(
            page.getByText(action === '停用' ? '已停用' : '有效', {
                exact: true,
            })
        ).toBeVisible()
    }
})
test('只读用户不能登记或编辑应用', async ({ page }) => {
    await configurationWorkspace(page, true)
    await page.route('**/api/access/machine-application/list**', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items: [{ ...entry, clientId: 'sync' }], total: 1 },
            },
        })
    )
    await page.goto('/system/machine-applications')
    await expect(page.getByText(entry.name)).toBeVisible()
    await expect(
        page.getByRole('button', { name: /登记应用|编辑|停用/ })
    ).toHaveCount(0)
})
