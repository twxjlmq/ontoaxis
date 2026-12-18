import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const now = '2026-12-17T00:00:00Z'
const source = {
    id: 'sales',
    name: '订单服务',
    catalog: '',
    dynamic: false,
    connector: 'rest-api',
    address: 'https://api.example/v1',
    authType: 'BEARER',
    parameters: {},
    documentId: '',
    owner: '李明',
    purpose: '订单汇总',
    enabled: true,
    audit: { creator: '李明', createTime: now },
    version: 3,
}
const orders = {
    id: 'orders',
    name: '订单列表',
    method: 'GET',
    path: 'orders',
    enabled: true,
    version: 7,
    updater: '李明',
    updatedAt: now,
    recordCount: 0,
    rules: {
        query: { limit: '20' },
        body: '',
        recordsPath: '/data',
        fields: { 编号: '/id' },
    },
}
const search = {
    ...orders,
    id: 'search',
    method: 'POST',
    name: '按条件查询',
    path: 'search',
    rules: { ...orders.rules, body: '{"active":true}' },
}
const responseJson =
    '{"data":[{"id":42,"text":"<img src=x onerror=alert(1)>"}]}'
const recordsJson = '[{"编号":42}]'

async function openApi(page: Page, readOnly = false) {
    await configurationWorkspace(page, readOnly)
    const calls: string[] = []
    let current = orders
    let syncedAt = ''
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const { pathname, searchParams } = new URL(req.url())
        const path = pathname.replace('/api/dataconnection/data-source/', '')
        let data: unknown
        if (path === 'list') data = { items: [source], total: 1 }
        else if (path === 'types')
            data = [
                {
                    connector: source.connector,
                    name: 'API 接口',
                    category: '接口',
                    defaultPort: 0,
                    databaseLabel: '',
                    parameters: [],
                },
            ]
        else if (path === 'sales/detail') data = source
        else if (path === 'sales/history') data = { items: [], total: 0 }
        else if (path === 'sales/endpoints/list') {
            expect(searchParams.get('pageSize')).toBe('20')
            data = {
                items: [
                    current,
                    { ...search, syncedAt, recordCount: syncedAt ? 1 : 0 },
                ],
                total: 2,
            }
        } else if (path === 'sales/endpoints/orders/update') {
            const body = req.postDataJSON()
            expect(body).toEqual({
                sourceVersion: 3,
                version: 7,
                name: '最新订单',
                method: 'GET',
                path: 'orders',
                enabled: true,
                rules: { ...orders.rules, query: { limit: '50' } },
            })
            current = {
                ...orders,
                name: body.name,
                rules: body.rules,
                version: 8,
            }
            calls.push('edit')
            data = current
        } else if (path === 'sales/sync-plan') {
            const enabled = req.method() === 'POST'
            if (enabled) {
                expect(req.postDataJSON()).toEqual({
                    sourceVersion: 3,
                    endpointId: 'orders',
                    endpointVersion: 8,
                    enabled: true,
                    intervalMinutes: 30,
                    version: 0,
                })
                calls.push('schedule')
            } else {
                expect(searchParams.get('endpointId')).toBe('orders')
                expect(searchParams.get('endpointVersion')).toBe('8')
            }
            data = {
                enabled,
                available: true,
                intervalMinutes: 30,
                version: enabled ? 1 : 0,
                nextRun: '',
                lastRun: '',
                outcome: '未运行',
            }
        } else if (path === 'sales/endpoints/search/snapshot') {
            expect(req.method()).toBe('GET')
            calls.push('snapshot')
            data = { recordCount: 1, recordsJson, syncedAt, responseJson: '' }
        } else if (
            /^sales\/endpoints\/(orders|search)\/(preview|sync)$/.test(path)
        ) {
            const post = path.includes('/search/')
            const sync = path.endsWith('/sync')
            expect(req.method()).toBe('POST')
            expect(req.postDataJSON()).toEqual({
                sourceVersion: 3,
                version: post ? 7 : current.version,
                confirmPost: post,
            })
            if (sync) syncedAt = now
            calls.push(path)
            data = {
                recordCount: 1,
                recordsJson,
                responseJson: sync ? '' : responseJson,
                syncedAt,
            }
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: source.name, exact: true }).click()
    const detail = page.locator('.ont-source-detail')
    await expect(detail.getByRole('tab', { name: '已添加的表' })).toHaveCount(0)
    await detail.getByRole('tab', { name: '接口管理' }).click()
    await expect(detail.getByText('订单列表', { exact: true })).toBeVisible()
    return { detail, calls }
}

test('GET 接口编辑回写，预览不保存，按最新版本保存定时计划', async ({
    page,
}) => {
    const { detail, calls } = await openApi(page)
    await detail
        .getByRole('row')
        .filter({ hasText: '订单列表' })
        .getByRole('button', { name: '编辑' })
        .click()
    const editor = page.getByRole('dialog', { name: '编辑接口' })
    await expect(editor.getByLabel('相对路径')).toHaveValue('orders')
    await expect(editor.getByLabel('字段路径')).toHaveValue('/id')
    await editor.getByLabel('接口名称').fill('最新订单')
    await editor.getByLabel('参数值').fill('50')
    await editor.getByRole('button', { name: '保存' }).click()
    const row = detail.getByRole('row').filter({ hasText: '最新订单' })
    await row.getByRole('button', { name: '预览' }).click()
    const preview = page.getByRole('dialog', { name: '预览接口 · 最新订单' })
    await expect(preview.locator('pre')).toContainText('<img src=x')
    await expect(preview.locator('img')).toHaveCount(0)
    await preview.getByText(/提取记录/).click()
    await expect(preview.locator('pre')).toContainText('编号')
    await preview.getByRole('button', { name: '关闭', exact: true }).click()
    await row.getByRole('button', { name: '定时同步' }).click()
    const plan = page.getByRole('dialog', { name: '定时同步' })
    await plan.locator('.el-switch').click()
    await plan.getByRole('button', { name: '保存' }).click()
    await expect(plan).toHaveCount(0)
    expect(calls).toEqual([
        'edit',
        'sales/endpoints/orders/preview',
        'schedule',
    ])
})

test('POST 仅在明确确认后执行，取消预览不发请求，同步后可回看记录', async ({
    page,
}) => {
    const { detail, calls } = await openApi(page)
    const row = detail.getByRole('row').filter({ hasText: '按条件查询' })
    await expect(row.getByRole('button', { name: '定时同步' })).toHaveCount(0)
    const preview = row.getByRole('button', { name: '预览' })
    await preview.click()
    await expect(page.getByText(/可能修改远端数据/)).toBeVisible()
    await page.getByRole('button', { name: '取消', exact: true }).click()
    expect(calls).toEqual([])
    await preview.click()
    await page.getByRole('button', { name: '确认预览' }).click()
    await page
        .getByRole('dialog', { name: '预览接口 · 按条件查询' })
        .getByRole('button', { name: '关闭', exact: true })
        .click()
    await row.getByRole('button', { name: '同步', exact: true }).click()
    await expect(page.getByText(/可能修改远端数据/)).toBeVisible()
    expect(calls).toEqual(['sales/endpoints/search/preview'])
    await page.getByRole('button', { name: '确认同步' }).click()
    await page
        .getByRole('dialog', { name: '同步成功 · 按条件查询' })
        .getByRole('button', { name: '关闭', exact: true })
        .click()
    await row.getByRole('button', { name: '查看 1 条记录' }).click()
    await expect(
        page
            .getByRole('dialog', { name: '同步结果 · 按条件查询' })
            .locator('pre')
    ).toContainText('编号')
    expect(calls).toEqual([
        'sales/endpoints/search/preview',
        'sales/endpoints/search/sync',
        'snapshot',
    ])
})

test('只读权限可列出接口且无执行、修改和删除入口', async ({ page }) => {
    const { detail, calls } = await openApi(page, true)
    await expect(
        detail.getByRole('button', {
            name: /^(新增接口|编辑|预览|同步|定时同步|删除|停用)$/,
        })
    ).toHaveCount(0)
    expect(calls).toEqual([])
})
