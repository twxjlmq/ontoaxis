import { test, expect } from '@playwright/test'
import { openChart, widget } from './fixtures/workshop-chart'

const fn = { refId: 'margin', version: 4, bindings: { target: '100' } }
const aggregation = {
    operator: 'COUNT',
    measure: '',
    display: 'SCATTER',
    function: fn,
}

test('纯函数图层使用保存的版本与二维键，未绑定集合也能展示', async ({
    page,
}) => {
    const requests: unknown[] = []
    await page.route('**/api/workshop/app/sales/function', (route) => {
        requests.push(route.request().postDataJSON())
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    type: 'AGGREGATION_2D',
                    value: JSON.stringify([
                        { keys: ['北区'], value: '105.6' },
                        { keys: ['南区'], value: '2' },
                    ]),
                },
            },
        })
    })
    await openChart(
        page,
        {
            ...widget('target', '目标完成率', 'XY', [], ''),
            analysis: {
                ...aggregation,
                leftScale: 'LOGARITHMIC',
                leftTitle: '完成率（%）',
            },
        },
        () => {
            throw new Error('未配置对象层')
        }
    )
    await expect(page.getByText('函数聚合 · 2 个数据点')).toBeVisible()
    await page.getByText('查看数据').click()
    await expect(page.getByRole('cell', { name: '105.6' })).toBeVisible()
    expect(requests).toEqual([
        { widgetId: 'target', release: 1, version: 1, layer: 0, objectId: '' },
    ])
})

test('混合图表按层执行三维聚合，切换图例和数据表不重复调用函数', async ({
    page,
}, info) => {
    const requests: unknown[] = []
    const keys = [
        '2026-12-12',
        '2026-12-13',
        '2026-12-14',
        '2026-12-15',
        '2026-12-16',
        '2026-12-17',
        '2026-12-18',
    ]
    await page.route('**/api/workshop/app/sales/function', (route) => {
        requests.push(route.request().postDataJSON())
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    type: 'AGGREGATION_3D',
                    value: JSON.stringify(
                        keys.flatMap((key, i) => [
                            {
                                keys: [key, '线上'],
                                value: String(
                                    [21, 125, 88, 650, 343, 902, 810][i]
                                ),
                            },
                            {
                                keys: [key, '门店'],
                                value: String([6, 23, 14, 20, 17, 92, 64][i]),
                            },
                        ])
                    ),
                },
            },
        })
    })
    await openChart(
        page,
        {
            ...widget('combined', '每日订单与分渠道利润', 'XY', ['day']),
            analysis: {
                operator: 'COUNT',
                measure: '',
                display: 'BAR',
                leftTitle: '订单数（单）',
                rightTitle: '利润（元）',
                rightScale: 'LOGARITHMIC',
                layers: [
                    {
                        ...aggregation,
                        axis: 'RIGHT',
                        name: '利润',
                        source: '',
                        fields: [],
                    },
                ],
            },
        },
        () =>
            keys.map((key, i) => ({
                keys: [key],
                value: String(i + 10),
                count: i + 10,
            }))
    )
    const legend = page.getByRole('button', { name: /图层 2 · 线上/ })
    await expect(legend).toBeVisible()
    await page.screenshot({
        path: info.outputPath('xy-function.png'),
        animations: 'disabled',
    })
    await legend.click()
    await legend.click()
    await page.getByText('查看数据').click()
    await expect(
        page.getByRole('cell', { name: '902', exact: true })
    ).toBeVisible()
    expect(requests).toEqual([
        {
            widgetId: 'combined',
            release: 1,
            version: 1,
            layer: 1,
            objectId: '',
        },
    ])
})

test('函数图层绑定对象属性时等待选择，不执行无参数请求', async ({ page }) => {
    let calls = 0
    await page.route('**/api/workshop/app/sales/function', (route) => {
        calls++
        return route.abort()
    })
    await openChart(
        page,
        {
            ...widget('estimate', '估算', 'XY', []),
            analysis: {
                ...aggregation,
                function: { ...fn, bindings: { target: '$field.amount' } },
            },
        },
        () => []
    )
    await expect(
        page.getByText(/请先在图层 1 的参数来源中选择对象/)
    ).toBeVisible()
    expect(calls).toBe(0)
})

test('图层执行失败可重试，空结果不会伪造数据点', async ({ page }) => {
    let attempts = 0
    await page.route('**/api/workshop/app/sales/function', (route) => {
        attempts++
        if (attempts === 1)
            return route.fulfill({
                status: 422,
                json: { code: 422, msg: '不合法的参数' },
            })
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { type: 'AGGREGATION_2D', value: '[]' },
            },
        })
    })
    await openChart(
        page,
        { ...widget('price', '价格', 'XY', [], ''), analysis: aggregation },
        () => []
    )
    await page.getByRole('button', { name: '重试', exact: true }).click()
    await expect(page.getByText('函数未返回数据')).toBeVisible()
    expect(attempts).toBe(2)
})
