import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
const uuid = 'dd27bb03-c0ac-4631-9af3-56c4f53de1aa'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
async function application(page: Page, readOnly = false) {
    await configurationWorkspace(page, readOnly)
    let saved = false
    const record = {
        id: 'a',
        name: '销售助手',
        clientId: 'sales-agent',
        ownerSubject: 'owner',
        ownerName: '李明',
        scopes: ['object:instance:read', 'object:type:read'],
        version: 1,
        validAfter: '2026-12-15T00:00:00Z',
    }
    await page.route('**/api/access/machine-application/**', (route) => {
        const path = new URL(route.request().url()).pathname
        if (path.endsWith('/list'))
            return route.fulfill(
                ok({ items: [{ ...record, version: saved ? 2 : 1 }], total: 1 })
            )
        if (path.endsWith('/a/mcp'))
            return route.fulfill(
                ok({
                    version: 1,
                    tools: [],
                    resources: [],
                    availableTools: ['query_objects', 'list_object_types'],
                    calls: [
                        {
                            tool: 'get_object',
                            status: 'DENIED',
                            durationMs: 52,
                            createdAt: '2026-12-15T00:01:00Z',
                        },
                    ],
                })
            )
        expect(path.endsWith('/a/mcp/save')).toBe(true)
        expect(route.request().postDataJSON()).toEqual({
            version: 1,
            tools: ['query_objects'],
            resources: ['OBJECT:' + uuid, 'FUNCTION:' + uuid + ':3'],
        })
        saved = true
        return route.fulfill(ok(undefined))
    })
    await page.route('**/api/object/instance/types?*', (route) =>
        route.fulfill(
            ok({
                items: [
                    {
                        id: uuid,
                        name: '客户',
                        code: 'Customer',
                        owner: '张三',
                        icon: 'lucide:users',
                        color: '#1378CE',
                        description: '客户档案',
                        status: 'ACTIVE',
                        visibility: 'PROMINENT',
                        publishedVersion: 1,
                        version: 1,
                        audit: {},
                    },
                ],
                total: 1,
            })
        )
    )
    await page.goto('/system/machine-applications')
    await button(page, 'MCP').click()
    await expect(page.getByText('查询对象', { exact: false })).toBeVisible()
    return () => saved
}
test('机器应用授权只展示当前范围，按目录和发布版本绑定资源，核对调用记录', async ({
    page,
}) => {
    const saved = await application(page)
    await expect(button(page, '保存授权')).toBeDisabled()
    await page.getByText('查询对象', { exact: false }).click()
    await page.getByRole('combobox', { name: '选择资源' }).press('ArrowDown')
    await page.getByRole('option', { name: '客户 · Customer' }).click()
    await button(page, '添加资源').click()
    await page.getByText('按标识添加').click()
    await page.getByRole('combobox', { name: '资源类型' }).press('ArrowDown')
    await page.getByRole('option', { name: 'Logic 函数' }).click()
    await page.getByRole('textbox', { name: '资源标识' }).fill(uuid)
    await page.getByRole('spinbutton', { name: '发布版本' }).fill('3')
    await page.getByRole('spinbutton', { name: '发布版本' }).blur()
    await button(page, '添加资源').click()
    if (process.env.ONTOAXIS_SECURITY_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('mcp.png'),
            animations: 'disabled',
        })
    await page.getByRole('tab', { name: '调用记录' }).click()
    await expect(page.getByText('DENIED')).toBeVisible()
    await page.getByRole('tab', { name: '工具授权' }).click()
    expect(saved()).toBe(false)
    await button(page, '保存授权').click()
    await expect(page.getByText('MCP 授权已保存')).toBeVisible()
    expect(saved()).toBe(true)
})
test('应用只读权限可看记录，不可修改授权', async ({ page }) => {
    await application(page, true)
    await expect(button(page, '保存授权')).toHaveCount(0)
    await expect(button(page, '添加资源')).toHaveCount(0)
    await page.getByRole('tab', { name: '调用记录' }).click()
    await expect(page.getByText('DENIED')).toBeVisible()
})
const scopes = [
    'mcp:action:execute',
    'object:type:read',
    'object:instance:read',
    'object:link:read',
    'object:action:read',
    'object:action:execute',
]
test('个人令牌申请 MCP 动作时必须明确选择所需权限', async ({ page }) => {
    await configurationWorkspace(page)
    await page.route('**/api/access/personal-token/list**', (route) =>
        route.fulfill(ok({ items: [], total: 0 }))
    )
    await page.route('**/api/access/personal-token/scopes', (route) =>
        route.fulfill(ok(scopes.map((code) => ({ code, name: code }))))
    )
    await page.goto('/profile/tokens')
    await button(page, '创建令牌').click()
    const dialog = page.getByRole('dialog')
    await dialog.getByPlaceholder('如每日同步').fill('个人助手')
    await dialog.getByText(scopes[0], { exact: true }).click()
    await expect(dialog.getByText(/发起动作还需授权/)).toBeVisible()
    const save = dialog.getByRole('button', { name: '创建令牌' })
    await expect(save).toBeDisabled()
    for (const scope of scopes.slice(1))
        await dialog.getByText(scope, { exact: true }).click()
    await expect(save).toBeEnabled()
})
async function confirmation(page: Page, approvalRequired: boolean) {
    await configurationWorkspace(page)
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill(ok(scopes))
    )
    let outcome = ''
    const row = {
        id: uuid,
        name: '修改订单',
        version: 2,
        effect: 'EDIT',
        actionId: 'action',
        approvalRequired,
        credentialId: 'token-id',
        createdAt: new Date().toISOString(),
        expiresAt: new Date(Date.now() + 600000).toISOString(),
    }
    await page.route('**/api/aip/mcp/confirmations**', (route) => {
        const path = new URL(route.request().url()).pathname
        if (path.endsWith('/confirmations'))
            return route.fulfill(
                ok({ items: outcome ? [] : [row], total: outcome ? 0 : 1 })
            )
        if (path.endsWith('/' + uuid))
            return route.fulfill(
                ok({
                    confirmation: row,
                    request: {
                        version: 2,
                        requestId: 'request',
                        objectId: 'o',
                        objectVersion: 1,
                        targetId: '',
                        targetVersion: 0,
                        linkId: '',
                        linkVersion: 0,
                        values: { status: '发货' },
                    },
                    preview: {
                        before: { status: '备货' },
                        after: { status: '发货' },
                        objectId: 'o',
                        objectVersion: 1,
                        linkId: '',
                    },
                })
            )
        expect(route.request().method()).toBe('POST')
        expect(route.request().postDataJSON()).toEqual({})
        outcome = path.endsWith('/reject') ? 'REJECTED' : 'PENDING'
        return route.fulfill(ok({ id: uuid, status: outcome }))
    })
    return () => outcome
}
test('个人动作深链只打开预检，本人确认后提交审批', async ({ page }) => {
    const outcome = await confirmation(page, true)
    await page.goto('/profile/mcp-confirmations?id=' + uuid)
    await expect(page.getByText('备货')).toBeVisible()
    await expect(button(page, '确认执行')).toHaveCount(0)
    expect(outcome()).toBe('')
    if (process.env.ONTOAXIS_SECURITY_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('approval.png'),
            animations: 'disabled',
        })
    await button(page, '确认并提交审批').click()
    await expect(page.getByText('已提交审批')).toBeVisible()
    expect(outcome()).toBe('PENDING')
})
test('本人可拒绝第三方请求，列表刷新无待确认项', async ({ page }) => {
    const outcome = await confirmation(page, false)
    await page.goto('/profile/mcp-confirmations')
    await button(page, '核对变更').click()
    await expect(button(page, '确认执行')).toBeVisible()
    await button(page, '拒绝请求').click()
    await expect(page.getByText('没有待确认的动作')).toBeVisible()
    expect(outcome()).toBe('REJECTED')
})

test('窄屏预检失败不展示执行入口，可拒绝失效请求', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    const outcome = await confirmation(page, false)
    await page.route('**/api/aip/mcp/confirmations/' + uuid, (route) =>
        route.fulfill({ status: 409, json: { code: 409, msg: '令牌失效' } })
    )
    await page.goto('/profile/mcp-confirmations?id=' + uuid)
    await expect(page.getByText(/暂时无法预检此动作/)).toBeVisible()
    await expect(button(page, '确认执行')).toHaveCount(0)
    await button(page, '拒绝请求').click()
    await expect(page.getByText('没有待确认的动作')).toBeVisible()
    expect(outcome()).toBe('REJECTED')
})
test('缺少本人确认权限时深链不读取动作内容', async ({ page }) => {
    await configurationWorkspace(page, true)
    let count = 0
    await page.route('**/api/aip/mcp/confirmations**', (route) => {
        count++
        return route.abort()
    })
    await page.goto('/profile/mcp-confirmations?id=' + uuid)
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
    expect(count).toBe(0)
})
