import { test, expect, type Page } from '@playwright/test'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const id = 'd9fe3892-67d5-42bd-b266-9557da30b637'
const path = '/aip/observability'
const api = '**/api/aip/observability'
const start = Date.now() - 10000
function span(
    seq: number,
    parent: number,
    kind: string,
    name: string,
    offset: number,
    elapsedMs: number,
    failed = false
) {
    return {
        id: '7812b650-ab26-434b-b2ab-00000000000' + seq,
        parentId: parent ? '7812b650-ab26-434b-b2ab-00000000000' + parent : '',
        kind,
        name,
        release: kind === 'MODEL' ? 0 : 2,
        resourceId: 'resource-' + seq,
        requestId: 'request-' + seq,
        startedAt: new Date(start + offset).toISOString(),
        elapsedMs,
        status: failed ? 'FAILED' : 'SUCCEEDED',
        errorCode: failed ? 'MODEL_TIMEOUT' : '',
    }
}
const root = span(1, 0, 'WORKSHOP', '交付工作台', 0, 156)
const agent = span(6, 5, 'AGENT', '客户回访助手', 240, 831)
const spans = [
    root,
    span(2, 1, 'ACTION', '标记交付风险', 10, 133),
    span(3, 2, 'AUTOMATION', '异常订单处理', 173, 1210),
    span(4, 3, 'FUNCTION', '确定处理优先级', 188, 18),
    span(5, 3, 'AI_LOGIC', '分析客户需求', 215, 917),
    agent,
    span(7, 6, 'MODEL', '客户意图识别', 269, 620, true),
    span(8, 6, 'MODEL', '备用模型', 899, 147),
    span(9, 3, 'ACTION', '更新处理建议', 1147, 185),
]
const trace = { traceId: id, spans, truncated: false }
const item = {
    traceId: id,
    startedAt: root.startedAt,
    elapsedMs: 1383,
    status: 'FAILED',
    spanCount: spans.length,
    failures: 1,
    root,
}
async function setup(page: Page) {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'aip:observability:read',
                'aip:agent:read',
                'aip:logic:read',
                'lineage:graph:read',
            ])
        )
    )
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'aip',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: 'AIP',
                        icon: 'lucide:brain',
                        sortOrder: 1,
                        enabled: true,
                    },
                    {
                        id: 'observe',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: 'AIP Observability',
                        icon: 'lucide:activity',
                        sortOrder: 1,
                        enabled: true,
                        routePath: path,
                        operations: [],
                        accessPermissionCode: 'aip:observability:read',
                    },
                ])
            )
        )
    )
    await page.route(api + '/executions?*', (r) =>
        r.fulfill(
            ok({
                items: [{ ...agent, calls: 2, reported: 1, tokens: 123 }],
                summary: {
                    bucket: 'ALL',
                    executions: 1,
                    failures: 0,
                    p95Ms: 831,
                    calls: 2,
                    reported: 1,
                    tokens: 123,
                },
                daily: [],
            })
        )
    )
    await page.route(api + '/traces?*', (r) =>
        r.fulfill(ok({ items: [item], total: 1 }))
    )
    await page.route(api + '/traces/' + id, (r) => r.fulfill(ok(trace)))
    await page.route(api + '/traces/lookup?*', (r) => r.fulfill(ok(trace)))
    await page.route('**/api/aip/agent/resource-6/runs/request-6/trace', (r) =>
        r.fulfill(ok({ ...agent, spans: [] }))
    )
}
async function screenshot(page: Page, name: string) {
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
test('从执行历史切换全链路，折叠父段、定位失败和跳转原始 Trace', async ({
    page,
}) => {
    await setup(page)
    await page.setViewportSize({ width: 1560, height: 950 })
    await page.goto(path)
    await page
        .getByRole('radiogroup', { name: '观测视图' })
        .getByText('全链路')
        .click()
    await page.getByRole('button', { name: '查看链路' }).click()
    const dialog = page.getByRole('dialog', { name: '全链路追踪' })
    const details = dialog.getByRole('complementary', { name: '执行段详情' })
    await expect(details).toContainText('MODEL_TIMEOUT')
    await screenshot(page, 'execution-waterfall')
    await dialog.getByRole('button', { name: '收起异常订单处理' }).click()
    await expect(dialog.getByRole('button', { name: /备用模型/ })).toHaveCount(
        0
    )
    await dialog.getByRole('button', { name: '定位失败' }).click()
    await expect(dialog.getByRole('button', { name: /备用模型/ })).toBeVisible()
    await dialog.getByLabel('搜索调用链').fill('备用')
    await expect(details).toContainText('备用模型')
    await dialog.getByLabel('搜索调用链').fill('')
    await dialog.getByText('仅失败').click()
    await expect(details).toContainText('MODEL_TIMEOUT')
    await details.getByRole('button', { name: '客户回访助手' }).click()
    await expect(details).toContainText('request-6')
    await details.getByRole('button', { name: '查看原始 Trace' }).click()
    await expect(page.getByRole('dialog', { name: '执行链路' })).toContainText(
        '此记录没有可用的执行链路'
    )
})
test('按请求反查聚焦原始执行段，保留执行历史，错误重试和截断提示', async ({
    page,
}) => {
    await setup(page)
    let attempts = 0
    await page.route(api + '/traces/lookup?*', (r) => {
        const query = new URL(r.request().url()).searchParams
        expect([
            query.get('kind'),
            query.get('resourceId'),
            query.get('requestId'),
        ]).toEqual(['AGENT', 'resource-6', 'request-6'])
        return r.fulfill(
            ++attempts === 1
                ? { status: 404 }
                : ok({ ...trace, truncated: true, spans: spans.slice(1) })
        )
    })
    await page.goto(path)
    await page.getByRole('button', { name: '全链路', exact: true }).click()
    await expect(page.getByRole('dialog')).toContainText('未找到可访问的链路')
    await page.getByRole('button', { name: '重试' }).click()
    await expect(page.getByRole('dialog')).toContainText('链路已截断')
    await expect(
        page.getByRole('complementary', { name: '执行段详情' })
    ).toContainText('request-6')
    await page.getByRole('button', { name: '关闭', exact: true }).last().click()
    await expect(
        page.getByRole('button', { name: '客户回访助手' })
    ).toBeVisible()
})
test('深链支持深色、窄屏、未授权与重开', async ({ page }) => {
    await setup(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.setViewportSize({ width: 420, height: 810 })
    await page.goto(path + '?traceId=' + id)
    const dialog = page.getByRole('dialog', { name: '全链路追踪' })
    await expect(dialog).toContainText('MODEL_TIMEOUT')
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect(
        dialog.getByRole('button', { name: '定位失败' })
    ).toBeInViewport()
    await screenshot(page, 'execution-compact')
    let attempts = 0
    await page.route(api + '/traces/' + id, (r) => {
        attempts++
        return r.fulfill({ status: 403 })
    })
    await dialog.getByRole('button', { name: '刷新链路' }).click()
    await expect(dialog).toHaveCount(0)
    await expect(
        page.getByRole('button', { name: '客户回访助手' })
    ).toBeVisible()
    expect(attempts).toBe(1)
})
test('全链路按执行段筛选，重置查询', async ({ page }) => {
    await setup(page)
    await page.route(api + '/traces?*', (r) => {
        const params = new URL(r.request().url()).searchParams
        const matches =
            params.get('keyword') === 'timeout' &&
            params.get('status') === 'FAILED'
        return r.fulfill(
            ok(matches ? { items: [], total: 0 } : { items: [item], total: 1 })
        )
    })
    await page.goto(path)
    await page
        .getByRole('radiogroup', { name: '观测视图' })
        .getByText('全链路')
        .click()
    await page.getByLabel('搜索全链路').fill('timeout')
    await page.locator('form').getByText('全部状态', { exact: true }).click()
    await page.getByRole('option', { name: '失败', exact: true }).click()
    await expect(page.getByText('没有匹配的调用链路')).toBeVisible()
    await page.getByRole('button', { name: '重置' }).click()
    await expect(page.getByRole('button', { name: '查看链路' })).toBeVisible()
})
