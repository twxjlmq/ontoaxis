import { test, expect, type Page } from '@playwright/test'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const traceId = '959b8d5c-a6ca-4f34-b874-761ebed52424'
const routePath = '/aip/observability'
const api = '**/api/aip/observability'
const span = {
    id: '31711712-c54e-466b-bc91-af7b41acad2b',
    parentId: '',
    kind: 'AGENT',
    name: '发货追踪助手',
    resourceId: 'delivery',
    release: 4,
    requestId: 'request-12',
    startedAt: '2026-12-18T00:41:03.001Z',
    elapsedMs: 290,
    status: 'SUCCEEDED',
    errorCode: '',
}
const model = {
    ...span,
    id: '6ad4c1de-6489-427e-b4f1-e747c50ad8b8',
    parentId: span.id,
    kind: 'MODEL',
    name: '通用模型',
    release: 0,
    startedAt: '2026-12-18T00:41:03.011Z',
    elapsedMs: 180,
    status: 'FAILED',
    errorCode: 'MODEL_TIMEOUT',
}
const items = [
    {
        traceId,
        at: '2026-12-18T00:41:03.291Z',
        level: 'INFO',
        event: 'SUCCEEDED',
        span,
    },
    {
        traceId,
        at: '2026-12-18T00:41:03.191Z',
        level: 'ERROR',
        event: 'FAILED',
        span: model,
    },
    {
        traceId,
        at: model.startedAt,
        level: 'INFO',
        event: 'STARTED',
        span: model,
    },
    { traceId, at: span.startedAt, level: 'INFO', event: 'STARTED', span },
]
const errors = [
    {
        kind: 'MODEL',
        code: model.errorCode,
        count: 2,
        lastAt: items[1].at,
        traceId,
    },
]
const models = [
    {
        model: '通用模型',
        calls: 5,
        reported: 4,
        inputTokens: 1200,
        outputTokens: 500,
    },
    {
        model: '推理模型',
        calls: 3,
        reported: 3,
        inputTokens: 40,
        outputTokens: 8,
    },
    {
        model: '外部服务',
        calls: 2,
        reported: 0,
        inputTokens: 0,
        outputTokens: 0,
    },
]
async function setup(page: Page) {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(ok(['aip:observability:read', 'aip:agent:read']))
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
                        id: 'logs',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: 'AIP Observability',
                        icon: 'lucide:activity',
                        sortOrder: 1,
                        enabled: true,
                        routePath,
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
                items: [],
                summary: {
                    bucket: 'ALL',
                    executions: 0,
                    failures: 0,
                    p95Ms: -1,
                    calls: 0,
                    reported: 0,
                    tokens: 0,
                },
                daily: [],
            })
        )
    )
    await page.route(api + '/logs?*', (r) => {
        const params = new URL(r.request().url()).searchParams
        const rows = items.filter(
            (v) =>
                (!params.get('level') || v.level === params.get('level')) &&
                (!params.get('kind') || v.span.kind === params.get('kind'))
        )
        return r.fulfill(
            ok({ items: rows, errors, models, total: rows.length })
        )
    })
    await page.route(api + '/traces/' + traceId, (r) =>
        r.fulfill(ok({ traceId, spans: [span, model], truncated: false }))
    )
    await page.setViewportSize({ width: 1560, height: 930 })
    await page.goto(routePath)
}
async function shot(page: Page, name: string) {
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
test('服务日志分级并可定位具体执行段', async ({ page }) => {
    await setup(page)
    await page.getByRole('radiogroup').getByText('服务日志').click()
    await expect(
        page.getByRole('button', { name: '开始 · 发货追踪助手' })
    ).toBeVisible()
    await expect(page.getByText('MODEL_TIMEOUT')).toHaveCount(1)
    await shot(page, 'execution-logs')
    await page.getByRole('button', { name: '完成 · 发货追踪助手' }).click()
    const dialog = page.getByRole('dialog', { name: '全链路追踪' })
    await expect(
        dialog.getByRole('complementary', { name: '执行段详情' })
    ).toContainText('发货追踪助手')
    await dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.locator('form').getByText('全部级别').click()
    await page.getByRole('option', { name: 'ERROR' }).click()
    await expect(
        page.getByRole('button', { name: '开始 · 发货追踪助手' })
    ).toHaveCount(0)
    await expect(
        page.getByRole('button', { name: '失败 · 通用模型' })
    ).toBeVisible()
})
test('成本区分未上报、部分上报和明确零单价，从异常分组跳到日志', async ({
    page,
}) => {
    await setup(page)
    await page.getByRole('radiogroup').getByText('性能分析').click()
    const input = page.getByLabel('通用模型 输入单价')
    const output = page.getByLabel('通用模型 输出单价')
    await expect(page.getByText('未填写单价')).toHaveCount(2)
    await expect(page.getByText('未上报', { exact: true })).toBeVisible()
    await input.fill('0')
    await output.fill('0')
    await expect(page.getByText('0（部分）', { exact: true })).toBeVisible()
    await input.fill('-1')
    await expect(page.getByText('单价格式无效')).toBeVisible()
    await input.fill('2.4')
    await output.fill('8')
    await expect(
        page.getByText('0.00688（部分）', { exact: true })
    ).toBeVisible()
    await page.getByLabel('推理模型 输入单价').fill('0.000001')
    await page.getByLabel('推理模型 输出单价').fill('0')
    await expect(page.getByText('0.00000000004', { exact: true })).toBeVisible()
    await shot(page, 'execution-performance')
    const request = page.waitForRequest((r) =>
        r.url().includes('/observability/logs?')
    )
    await page.getByRole('button', { name: '筛选日志' }).click()
    const q = new URL((await request).url()).searchParams
    expect([q.get('kind'), q.get('keyword'), q.get('level')]).toEqual([
        'MODEL',
        'MODEL_TIMEOUT',
        'ERROR',
    ])
    await expect(
        page.getByRole('button', { name: '失败 · 通用模型' })
    ).toBeVisible()
    await page.getByRole('radiogroup').getByText('性能分析').click()
    await expect(input).toHaveValue('2.4')
})
