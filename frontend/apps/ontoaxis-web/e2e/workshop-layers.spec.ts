import { test, expect } from '@playwright/test'
import { openChart, widget } from './fixtures/workshop-chart'

const chart = {
    ...widget('daily', '每日订单与净收入', 'XY', ['day']),
    analysis: {
        display: 'BAR',
        operator: 'COUNT',
        measure: '',
        axis: 'LEFT',
        leftTitle: '订单数（单）',
        rightTitle: '净收入（元）',
        filterSource: 'filtered',
        layers: [
            {
                name: '每日净收入',
                source: 'ledger',
                fields: ['settled'],
                operator: 'SUM',
                measure: 'amount',
                display: 'LINE',
                axis: 'RIGHT',
                filterSource: 'detail',
            },
            {
                name: '退货趋势',
                source: 'orders',
                fields: ['day'],
                operator: 'SUM',
                measure: 'returned',
                display: 'AREA',
                axis: 'LEFT',
            },
        ],
    },
}
test('双轴混合图按层独立缩放、切换图例及联动对应的日期属性', async ({
    page,
}, info) => {
    let calls = 0
    const latest = await openChart(
        page,
        chart,
        ({ id, measure, dimensions }) => {
            calls++
            expect(dimensions).toEqual([id === 'income' ? 'settled' : 'day'])
            const values =
                id === 'income'
                    ? [8000, 10000, -4000, 7000, 12000, 5200, 8200]
                    : measure
                      ? [3, 4, null, 1, 2, 3, 2]
                      : [5, 6, 4, 8, 7, 5, 7]
            const groups = values.flatMap((value, i) =>
                value == null
                    ? []
                    : [
                          {
                              keys: ['2026-12-' + (12 + i)],
                              value: String(value),
                              count: 1,
                          },
                      ]
            )
            return groups
        }
    )
    const graph = page.getByRole('group', { name: chart.name })
    const left = graph.getByRole('button', { name: /2026-12-14 · 图层 1/ })
    const right = graph.getByRole('button', { name: /2026-12-14 · 图层 2/ })
    await expect(right).toBeVisible()
    await expect(page.getByText('订单数（单）')).toBeVisible()
    await expect(page.getByText('净收入（元）')).toBeVisible()
    await expect(graph.getByText('-4000', { exact: true })).toBeVisible()
    await expect(graph.locator('rect')).toHaveCount(7)
    await expect(graph.locator('path[opacity]')).toHaveAttribute(
        'd',
        /M .+ Z M /
    )
    const high = graph.getByRole('button', { name: /2026-12-15 · 图层 1/ })
    expect(
        Number(await high.locator('rect').getAttribute('height'))
    ).toBeGreaterThan(170)
    await page.screenshot({
        path: info.outputPath('layers.png'),
        animations: 'disabled',
    })
    await right.press('Enter')
    await expect
        .poll(() => latest.get('income'))
        .toEqual([{ property: 'settled', operator: 'EQ', value: '2026-12-14' }])
    await expect(right).toHaveAttribute('aria-pressed', 'true')
    await expect(left).toHaveAttribute('aria-pressed', 'false')
    await left.click()
    await expect
        .poll(() => latest.get('orders'))
        .toEqual([{ property: 'day', operator: 'EQ', value: '2026-12-14' }])
    await expect.poll(() => latest.get('income')).toEqual([])
    await expect(right).toHaveAttribute('aria-pressed', 'false')
    const legend = page.getByRole('button', {
        name: /图层 2 · 净收入 · 求和 右轴/,
    })
    await legend.click()
    await expect(right).toHaveCount(0)
    await expect(page.getByText('净收入（元）')).not.toBeVisible()
    await legend.click()
    await expect(right).toBeVisible()
    expect(calls).toBe(3)
})
