import { expect, test } from '@playwright/test'
import type { Locator } from '@playwright/test'
import { openChart, widget } from './fixtures/workshop-chart'

const chart = {
    ...widget('scatter', '净收入与退货量', 'XY', ['returned']),
    analysis: {
        display: 'SCATTER',
        operator: 'SUM',
        measure: 'amount',
        axis: 'LEFT',
        leftTitle: '净收入（元）',
        leftScale: 'LOGARITHMIC',
        filterSource: 'filtered',
    },
}

async function position(point: Locator) {
    return point
        .locator('circle')
        .last()
        .evaluate((dot) => ({
            x: Number(dot.getAttribute('cx')),
            y: Number(dot.getAttribute('cy')),
        }))
}

test('散点图按数值定位，正数按倍数等距，原始点可联动并保留非正数明细', async ({
    page,
}, info) => {
    const mixed = {
        ...chart,
        analysis: {
            ...chart.analysis,
            rightTitle: '订单数（单）',
            rightScale: 'LINEAR',
            layers: [
                {
                    name: '订单数量',
                    source: 'orders',
                    fields: ['returned'],
                    operator: 'COUNT',
                    measure: '',
                    display: 'BAR',
                    axis: 'RIGHT',
                },
            ],
        },
    }
    const latest = await openChart(page, mixed, ({ measure }) => {
        const values = measure
            ? [1, 10, 0, -1, 100, 1000]
            : [2, 4, 8, 12, 10, 6]
        return [0, 1, 2, 3, 5, 7].map((key, i) => ({
            keys: [String(key)],
            value: String(values[i]),
            count: 1,
        }))
    })
    const graph = page.getByRole('group', { name: chart.name })
    await expect(page.getByText(/对数轴已略过 2 个/)).toBeVisible()
    await expect(graph.locator('path')).toHaveCount(0)
    await expect(graph.locator('rect')).toHaveCount(6)
    const points = graph.getByRole('button')
    await expect(points).toHaveCount(4)
    const [a, b, c] = await Promise.all(
        [0, 1, 2].map((i) => position(points.nth(i)))
    )
    expect(b.x).toBeGreaterThan(a.x)
    expect((c.x - a.x) / (b.x - a.x)).toBeCloseTo(5)
    expect(a.y - b.y).toBeGreaterThan(0)
    expect(a.y - b.y).toBeCloseTo(b.y - c.y)
    await page.screenshot({ path: info.outputPath('scatter.png') })
    await points.nth(1).press('Enter')
    await expect
        .poll(() => latest.get('orders'))
        .toEqual([{ property: 'returned', operator: 'EQ', value: '1' }])
    await points.nth(1).click()
    await expect.poll(() => latest.get('orders')).toEqual([])
    await page.getByRole('button', { name: '查看数据' }).click()
    await expect(
        page.getByRole('cell', { name: '-1', exact: true })
    ).toBeVisible()
})

test('对数轴全为非正数时解释原因，不绘制伪造点', async ({ page }) => {
    await openChart(page, chart, () => [
        { keys: ['1'], value: '0', count: 1 },
        { keys: ['2'], value: '-3', count: 1 },
        { keys: ['0x10'], value: '7', count: 1 },
    ])
    await expect(page.getByText(/对数轴已略过 2 个/)).toBeVisible()
    await expect(page.getByText(/略过 1 个横轴/)).toBeVisible()
    await expect(page.getByRole('group', { name: chart.name })).toHaveCount(0)
    await page.getByRole('button', { name: '查看数据' }).click()
    await expect(
        page.getByRole('cell', { name: '0', exact: true })
    ).toBeVisible()
})

test('右轴散点按日期间隔定位，单个正数及空横轴有明确处理', async ({ page }) => {
    const daily = {
        ...chart,
        fields: ['day'],
        analysis: {
            ...chart.analysis,
            axis: 'RIGHT',
            rightScale: 'LOGARITHMIC',
            leftScale: 'LINEAR',
        },
    }
    await openChart(page, daily, () => [
        { keys: ['2026-12-01'], value: '0', count: 1 },
        { keys: ['2026-12-02'], value: '0.01', count: 1 },
        { keys: ['2026-12-05'], value: '-1', count: 1 },
        { keys: [''], value: '1', count: 1 },
        { keys: ['2026-02-30'], value: '1', count: 1 },
        { keys: ['1'], value: '1', count: 1 },
    ])
    await page.setViewportSize({ width: 720, height: 820 })
    const graph = page.getByRole('group', { name: chart.name })
    await expect(page.getByText(/略过 3 个横轴/)).toBeVisible()
    await expect(graph.getByRole('button')).toHaveCount(1)
    const dot = await position(graph.getByRole('button'))
    const labels = await graph
        .locator('text[y="240"]')
        .evaluateAll((nodes) => nodes.map((n) => Number(n.getAttribute('x'))))
    expect(
        (dot.x - labels[0]) / (labels[labels.length - 1] - labels[0])
    ).toBeCloseTo(0.25)
    expect(dot.y).toBeGreaterThanOrEqual(20)
    expect(dot.y).toBeLessThan(216)
})
