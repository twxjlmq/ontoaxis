import { test, expect, type Page } from '@playwright/test'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const now = Date.now()
const rows = Array.from({ length: 5 }, (_, i) => ({
    requestId: 'request-105' + i,
    kind: i % 2 ? 'AI_LOGIC' : 'AGENT',
    resourceId: 'resource-' + i,
    name: [
        '交付风险助手',
        '订单优先级评估',
        '工单分派助手',
        '销售预测',
        '客户服务助手',
    ][i],
    release: 3 + i,
    startedAt: new Date(
        now - [0, 0.005, 2, 4, 4.005][i] * 86400000
    ).toISOString(),
    elapsedMs: 430 + i * 110,
    status: i === 1 ? 'FAILED' : 'SUCCEEDED',
    errorCode: i === 1 ? 'MODEL_TIMEOUT' : '',
    calls: 1,
    reported: i === 1 ? 0 : 1,
    tokens: i === 1 ? 0 : 210 + i * 200,
}))
function summarize(items: typeof rows, bucket = 'ALL') {
    return {
        executions: items.length,
        failures: items.filter((item) => item.status === 'FAILED').length,
        p95Ms: Math.max(-1, ...items.map((x) => x.elapsedMs)),
        calls: items.length,
        reported: items.filter((item) => item.reported).length,
        tokens: items.reduce((total, item) => total + item.tokens, 0),
        bucket,
    }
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
                        routePath: '/aip/observability',
                        operations: [],
                        accessPermissionCode: 'aip:observability:read',
                    },
                ])
            )
        )
    )
    await page.route('**/api/aip/observability/executions?*', (r) => {
        const params = new URL(r.request().url()).searchParams
        const items = rows.filter(
            (row) =>
                (!params.has('status') ||
                    row.status === params.get('status')) &&
                (!params.has('resourceId') ||
                    row.resourceId === params.get('resourceId')) &&
                (!params.has('keyword') ||
                    row.requestId === params.get('keyword'))
        )
        return r.fulfill(
            ok({
                summary: summarize(items),
                items,
                daily: [
                    ...new Set(items.map((row) => row.startedAt.slice(0, 10))),
                ]
                    .sort()
                    .map((bucket) =>
                        summarize(
                            items.filter((item) =>
                                item.startedAt.startsWith(bucket)
                            ),
                            bucket
                        )
                    ),
            })
        )
    })
    await page.route(
        '**/api/aip/logic/resource-1/runs/request-1051/trace',
        (r) =>
            r.fulfill(
                ok({
                    ...rows[1],
                    spans: [
                        {
                            id: 1,
                            parentId: 0,
                            kind: 'AI_LOGIC',
                            name: '调用订单优先级评估',
                            startMs: 0,
                            elapsedMs: 540,
                            status: 'FAILED',
                            errorCode: 'MODEL_TIMEOUT',
                            inputs: [],
                            output: '',
                            page: 0,
                        },
                    ],
                })
            )
    )
}
test('执行历史按状态筛选，保留未知用量并回到原始 Trace', async ({ page }) => {
    await setup(page)
    await page.setViewportSize({ width: 1560, height: 950 })
    await page.goto('/aip/observability')
    await expect(page.getByText('交付风险助手', { exact: true })).toBeVisible()
    await expect(page.getByText('未上报', { exact: true })).toBeVisible()
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('observability.png'),
            animations: 'disabled',
        })
    await page.getByRole('button', { name: /P95 耗时/ }).click()
    await expect(
        page.getByRole('img', { name: 'P95 耗时分日趋势' })
    ).toBeVisible()
    await page.locator('form').getByText('全部状态', { exact: true }).click()
    await page.getByRole('option', { name: '失败', exact: true }).click()
    await expect(page.getByText('交付风险助手', { exact: true })).toHaveCount(0)
    await page.getByRole('button', { name: 'Trace', exact: true }).click()
    await expect(page.getByRole('dialog')).toContainText('调用订单优先级评估')
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.getByLabel('搜索执行记录').fill('unknown')
    await page.getByRole('button', { name: '查询', exact: true }).click()
    await expect(page.getByText('没有匹配的执行记录')).toBeVisible()
})
test('从血缘进入只查看指定节点，重置解除资源限制', async ({ page }) => {
    await setup(page)
    await page.goto('/aip/observability?kind=AI_LOGIC&resourceId=resource-1')
    await expect(page.getByText('资源 · 订单优先级评估')).toBeVisible()
    await expect(page.getByText('交付风险助手', { exact: true })).toHaveCount(0)
    await page.getByRole('button', { name: '重置', exact: true }).click()
    await expect(page.getByText('交付风险助手', { exact: true })).toBeVisible()
})

test('更多筛选校验耗时边界并保留版本零', async ({ page }) => {
    await setup(page)
    await page.goto('/aip/observability')
    await page.getByRole('button', { name: '更多筛选' }).click()
    await page.getByPlaceholder('全部，0 为草稿').fill('0')
    await page.getByPlaceholder('最小值').fill('300')
    await page.getByPlaceholder('最大值').fill('200')
    const submit = page.getByRole('button', { name: '查询', exact: true })
    await submit.click()
    await expect(page.getByText('最大耗时不能小于最小耗时')).toBeVisible()
    await page.getByPlaceholder('最大值').fill('600')
    const sent = page.waitForRequest((request) =>
        request.url().includes('/observability/executions?')
    )
    await submit.click()
    const query = new URL((await sent).url()).searchParams
    expect([
        query.get('release'),
        query.get('minMs'),
        query.get('maxMs'),
    ]).toEqual(['0', '300', '600'])
})
