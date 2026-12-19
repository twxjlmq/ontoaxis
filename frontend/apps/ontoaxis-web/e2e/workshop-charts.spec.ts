import { test, expect } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const audit = { creator: '小林', createTime: '2026-12-18T03:00:00Z' }
const summary = {
    id: 'sales',
    name: '销售分析',
    description: '',
    version: 1,
    release: 1,
    changed: false,
    audit,
}
const type = {
    id: 'orders',
    name: '订单',
    code: 'Order',
    description: '',
    version: 1,
    publishedVersion: 1,
    owner: '小林',
    status: 'ACTIVE',
    visibility: 'NORMAL',
    icon: 'lucide:box',
    color: '#2367CE',
    audit,
}
const field = (code: string, name: string, type = 'STRING') => ({
    name,
    code,
    type,
    description: '',
    required: true,
    source: 'ACTION',
    field: '',
    display: 'TEXT',
    indexed: true,
    options: [],
    defaultValue: '',
    unit: '',
    precision: 0,
    scale: 0,
    referenceTypeId: '',
})
const definition = {
    ...type,
    pluralName: '订单',
    identity: ['number'],
    titleProperty: 'number',
    deprecationReason: '',
    deprecationDate: '',
    replacementId: '',
    datasetId: '',
    revision: 0,
    properties: [
        field('number', '单号'),
        field('day', '下单日期', 'DATE'),
        field('state', '状态'),
        field('units', '件数', 'INTEGER'),
    ],
}
const widget = (
    id: string,
    name: string,
    kind: string,
    fields: string[],
    source = 'orders'
) => ({
    id,
    name,
    kind,
    source,
    fields,
    text: '',
    refId: '',
    version: 0,
    bindings: {},
})
const chart = (
    id: string,
    name: string,
    display: string,
    fields: string[]
) => ({
    ...widget(id, name, display === 'PIE' ? 'PIE' : 'XY', fields),
    analysis: {
        operator: 'COUNT',
        measure: '',
        display,
        filterSource: 'result',
    },
})
const sales = chart('amount', '订单与件数', 'BAR', ['day'])
const widgets = [
    {
        ...sales,
        analysis: {
            ...sales.analysis,
            series: [{ operator: 'SUM', measure: 'units' }],
        },
    },
    chart('trend', '分状态趋势', 'AREA', ['day', 'state']),
    chart('distribution', '状态分布', 'PIE', ['state']),
    widget('count', '符合条件的订单', 'METRIC', [], 'result'),
]
const app = {
    summary,
    definition: {
        name: summary.name,
        description: '',
        variables: ['orders', 'result'].map((id) => ({
            id,
            name: id,
            kind: 'OBJECT_SET',
            typeId: 'orders',
            value: '',
        })),
        pages: [
            {
                id: 'home',
                name: '订单分析',
                sections: [
                    { id: 'analysis', name: '订单明细', columns: 2, widgets },
                    {
                        id: 'all',
                        name: '明细',
                        columns: 1,
                        widgets: [
                            widget('list', '全部订单', 'TABLE', ['number']),
                        ],
                    },
                ],
            },
        ],
    },
}
const bucket = (count: number, ...keys: string[]) => ({
    keys,
    value: String(count),
    count,
})

test('多度量共用横轴，分段选择同时筛选两维，图例和数据切换不改变查询', async ({
    page,
}, info) => {
    await configurationWorkspace(page.context(), false, true)
    await page.setViewportSize({ width: 1520, height: 1130 })
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    await page.route('**/api/workshop/app/sales/run', (r) => r.fulfill(ok(app)))
    await page.route('**/api/object/instance/orders/schema*', (r) =>
        r.fulfill(
            ok({
                operations: [],
                editable: [],
                protectedType: false,
                searchable: [],
                masked: [],
                summary: type,
                definition,
                release: 1,
                references: [],
                versions: [],
            })
        )
    )
    const first = '2026-12-16',
        second = '2026-12-17',
        third = '2026-12-18'
    const requests: string[][] = []
    await page.route('**/api/object/instance/orders/query', (r) => {
        const { filters, page } = r.request().postDataJSON()
        requests.push(filters.map((f: { value: string }) => f.value))
        const total = filters.length === 2 ? 3 : filters.length ? 5 : 21
        const items = Array.from(
            { length: page === 2 ? 1 : Math.min(total, 20) },
            (_, i) => {
                const id = String(i + 1 + (page - 1) * 20)
                return {
                    id,
                    businessKey: id,
                    title: '订单' + id,
                    properties: { number: id },
                    release: 1,
                    version: 1,
                    runId: '',
                    deletionCandidate: false,
                    audit,
                }
            }
        )
        return r.fulfill(ok({ items, total, page, pageSize: 20 }))
    })
    let calls = 0
    await page.route('**/api/object/instance/orders/aggregate', (r) => {
        calls++
        const { dimensions, operator } = r.request().postDataJSON()
        if (dimensions.length === 2)
            return r.fulfill(
                ok([
                    bucket(3, first, '已完成'),
                    bucket(2, first, '待处理'),
                    bucket(11, second, '待处理'),
                    bucket(2, third, '已完成'),
                    bucket(3, third, '待处理'),
                ])
            )
        if (dimensions[0] === 'state')
            return r.fulfill(ok([bucket(5, '已完成'), bucket(16, '待处理')]))
        const rows = [bucket(5, first), bucket(11, second), bucket(5, third)]
        return r.fulfill(
            ok(
                operator === 'COUNT'
                    ? rows
                    : rows.map((row, i) => ({
                          ...row,
                          value: ['10', '12', '7'][i],
                      }))
            )
        )
    })
    await page.goto('/workshop/run/sales')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    const units = button(first + ' · 件数 · 求和 · 10')
    await expect(units).toBeVisible()
    await expect(button(first + ' · 已完成 · 3')).toBeVisible()
    await expect(page.getByRole('img', { name: '状态分布' })).toBeVisible()
    await page.screenshot({
        path: info.outputPath('series.png'),
        animations: 'disabled',
    })
    await button('件数 · 求和').click()
    await expect(units).toHaveCount(0)
    await button('下一页').click()
    await expect(button('选择 订单21')).toBeVisible()
    await expect(button('件数 · 求和')).toHaveAttribute('aria-pressed', 'false')
    expect(calls).toBe(4)
    await button('件数 · 求和').click()
    await units.press('Enter')
    await expect.poll(() => requests.at(-1)).toEqual([first])
    await units.click()
    await expect.poll(() => requests.at(-1)).toEqual([])
    const done = button(first + ' · 已完成 · 3')
    await done.press('Space')
    await expect.poll(() => requests.at(-1)).toEqual([first, '已完成'])
    await expect(done).toHaveAttribute('aria-pressed', 'true')
    await button('清除选择').click()
    await expect.poll(() => requests.at(-1)).toEqual([])
    await page.getByRole('button', { name: /已完成 5 23.8%/ }).click()
    await expect.poll(() => requests.at(-1)).toEqual(['已完成'])
    await button('查看数据').nth(1).click()
    const table = page.getByRole('table', { name: '分状态趋势' })
    await expect(
        table.getByRole('row').filter({ hasText: second })
    ).toContainText('—')
    await button('查看数据').first().click()
    await expect(page.getByRole('table', { name: '订单与件数' })).toContainText(
        '件数 · 求和'
    )
    expect(calls).toBe(4)
})
