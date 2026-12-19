import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
import { openDesignerTab } from './fixtures/designer'

const audit = { creator: '吴', createTime: '2026-12-18T00:00:00Z' }
const json = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const variable = (id: string, value: string) => ({
    id,
    name: id,
    kind: 'STRING',
    typeId: '',
    value,
})
const widget = (id: string, name: string, kind: string) => ({
    id,
    name,
    kind,
    text: '',
    source: '',
    fields: [],
    refId: '',
    version: 0,
    bindings: {},
})
async function prepare(page: Page, widgets: unknown[], start = '', end = '') {
    const ctx = page.context()
    await configurationWorkspace(ctx, false, true)
    const summary = {
        id: 'clock',
        name: '订单时间',
        description: '',
        version: 1,
        release: widgets.length ? 1 : 0,
        changed: false,
        audit,
    }
    let definition = {
        name: summary.name,
        description: '',
        variables: [
            variable('start', start),
            variable('end', end),
            { ...variable('orders', ''), kind: 'OBJECT_SET', typeId: 'orders' },
        ],
        pages: [
            {
                id: 'home',
                name: '首页',
                sections: [
                    { id: 'section', name: '条件', columns: 2, widgets },
                ],
            },
        ],
    }
    await ctx.route('**/api/workshop/app/**', (r) => {
        const action = new URL(r.request().url()).pathname.split('/').pop()
        if (action === 'update') {
            definition = r.request().postDataJSON().definition
            summary.version++
        }
        if (action === 'publish') {
            summary.release++
            summary.version++
        }
        return r.fulfill(
            json(
                action === 'list'
                    ? { items: [summary], page: 1, pageSize: 20, total: 1 }
                    : { summary, definition }
            )
        )
    })
    return () => definition.pages[0].sections[0].widgets
}
const picker = {
    ...widget('period', '下单时间', 'DATE_PICKER'),
    control: {
        variable: 'start',
        placeholder: '',
        options: [],
        multiline: false,
        range: true,
        endVariable: 'end',
        dateTime: {
            zone: 'Asia/Shanghai',
            editable: true,
            precision: 'MILLISECOND',
            hour12: false,
        },
    },
}
async function fill(page: Page, label: string, value: string) {
    const item = page.getByLabel(label, { exact: true })
    await item.fill(value)
    await item.press('Tab')
}
async function chooseZone(page: Page, zone: string) {
    const input = page.getByRole('combobox', { name: '下单时间时区' })
    await input.fill(zone)
    await page.getByRole('option', { name: zone, exact: true }).click()
}
test('日期时间区间按瞬间排序，切换时区保持变量不变，毫秒变更与清空同步回写', async ({
    page,
}, info) => {
    await page.setViewportSize({ width: 1460, height: 920 })
    await prepare(
        page,
        [
            {
                ...picker,
                control: {
                    ...picker.control,
                    filterSource: 'orders',
                    filterProperty: 'orderedAt',
                },
            },
            {
                ...widget('echo', '已选范围', 'TEXT'),
                text: '{{start}} 至 {{end}}',
            },
            { ...widget('total', '区间内订单', 'METRIC'), source: 'orders' },
        ],
        '2026-07-01T09:15:10.125+08:00',
        '2026-07-01T02:30:45.500Z'
    )
    const summary = {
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
    const definition = {
        ...summary,
        identity: ['orderedAt'],
        titleProperty: 'orderedAt',
        pluralName: '订单',
        deprecationReason: '',
        deprecationDate: '',
        replacementId: '',
        datasetId: '',
        revision: 0,
        properties: [
            {
                code: 'orderedAt',
                name: '下单时间',
                type: 'DATETIME',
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
            },
        ],
    }
    await page.route('**/api/object/instance/orders/schema*', (r) =>
        r.fulfill(
            json({
                operations: [],
                editable: [],
                protectedType: false,
                searchable: [],
                masked: [],
                summary,
                definition,
                release: 1,
                references: [],
                versions: [],
            })
        )
    )
    const queries: unknown[] = []
    await page.route('**/api/object/instance/orders/query', (r) => {
        const { filters } = r.request().postDataJSON()
        queries.push(filters)
        return r.fulfill(
            json({
                items: [],
                total: filters.length ? 12 : 60,
                page: 1,
                pageSize: 20,
            })
        )
    })
    await page.goto('/workshop/run/clock')
    const start = page.getByLabel('开始时间', { exact: true })
    await expect(start).toHaveValue('09:15:10')
    await expect(page.getByLabel('结束时间', { exact: true })).toHaveValue(
        '10:30:45'
    )
    await chooseZone(page, 'UTC')
    await expect(start).toHaveValue('01:15:10')
    await expect(page.getByText(/T09:15:10.125\+08:00 至/)).toBeVisible()
    await fill(page, '结束毫秒', '678')
    await page.getByRole('button', { name: '应用', exact: true }).click()
    await expect(page.getByText(/T02:30:45.678Z/)).toBeVisible()
    await expect
        .poll(() => queries.at(-1))
        .toEqual([
            {
                property: 'orderedAt',
                operator: 'GTE',
                value: '2026-07-01T01:15:10.125Z',
            },
            {
                property: 'orderedAt',
                operator: 'LTE',
                value: '2026-07-01T02:30:45.678Z',
            },
        ])
    const group = page.getByRole('region', { name: '条件' })
    await expect(group.getByText('12', { exact: true })).toBeVisible()
    await page.screenshot({
        path: info.outputPath('datetime.png'),
        animations: 'disabled',
    })
    await page.getByRole('button', { name: '清空', exact: true }).click()
    await expect(page.getByLabel('开始日期', { exact: true })).toHaveValue('')
    await expect(page.getByLabel('结束日期', { exact: true })).toHaveValue('')
    await expect.poll(() => queries.at(-1)).toEqual([])
})
test('用户输入纽约夏令时缺口或重复时刻时阻止回写', async ({ page }) => {
    await prepare(
        page,
        [
            {
                ...picker,
                control: {
                    ...picker.control,
                    range: false,
                    endVariable: undefined,
                    dateTime: {
                        ...picker.control.dateTime,
                        zone: 'America/New_York',
                    },
                },
            },
            { ...widget('echo', '已选时刻', 'TEXT'), text: '{{start}}' },
        ],
        '2026-03-07T07:30:00.000Z'
    )
    await page.goto('/workshop/run/clock')
    const date = page.getByLabel('选择日期', { exact: true })
    await expect(date).toHaveValue('2026-03-07')
    async function enter(day: string) {
        await date.fill(day)
        await date.press('Enter')
        await page.getByRole('button', { name: '应用', exact: true }).click()
    }
    await enter('2026-03-08')
    await expect(page.getByText(/在此时区不存在/)).toBeVisible()
    await fill(page, '选择时间', '01:30:00')
    await enter('2026-11-01')
    await expect(page.getByText(/对应两个时刻/)).toBeVisible()
    await expect(page.getByText('2026-03-07T07:30:00.000Z')).toBeVisible()
})
test('编辑区间结束时间不会截短开始时间或丢失夏令时回拨偏移', async ({
    page,
}) => {
    await prepare(
        page,
        [
            {
                ...picker,
                control: {
                    ...picker.control,
                    dateTime: {
                        ...picker.control.dateTime,
                        zone: 'America/New_York',
                        precision: 'MINUTE',
                    },
                },
            },
            {
                ...widget('echo', '已选时刻', 'TEXT'),
                text: '{{start}} 至 {{end}}',
            },
        ],
        '2026-11-01T01:30:25.430-04:00',
        '2026-11-01T07:00:00.000Z'
    )
    await page.goto('/workshop/run/clock')
    await expect(page.getByLabel('开始时间', { exact: true })).toHaveValue(
        '01:30'
    )
    await fill(page, '结束时间', '02:10')
    await page.getByRole('button', { name: '应用', exact: true }).click()
    await expect(
        page.getByText('2026-11-01T05:30:25.430Z 至 2026-11-01T07:10:00.000Z')
    ).toBeVisible()
})
test('设计器设置日期时间区间、精度和时区后可发布重开', async ({
    page: list,
}) => {
    await list.setViewportSize({ width: 1560, height: 1080 })
    const stored = await prepare(
        list,
        [],
        '2026-12-17T06:00Z',
        '2026-12-17T18:00Z'
    )
    await list.goto('/workshop/apps')
    const page = await openDesignerTab(list, '订单时间')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await button('添加组件').first().click()
    await page
        .getByRole('dialog', { name: '添加组件' })
        .getByRole('button', { name: /日期选择器/ })
        .click()
    for (const name of ['日期和时间', '日期范围', '分钟', '12 小时'])
        await page.getByRole('radio', { name, exact: true }).press('Space')
    await page.getByText('允许运行时切换时区', { exact: true }).click()
    await page.getByRole('combobox', { name: '默认时区' }).fill('UTC')
    await page.getByRole('option', { name: 'UTC', exact: true }).click()
    for (const [label, name] of [
        ['开始日期变量', 'start'],
        ['结束日期变量', 'end'],
    ]) {
        const input = page.getByRole('combobox', { name: label })
        await input.press('ArrowDown')
        const id = await input.getAttribute('aria-controls')
        await page
            .locator('#' + id)
            .getByRole('option', { name, exact: true })
            .click()
    }
    await button('发布').click()
    await page.getByRole('button', { name: '确认发布' }).click()
    await expect(button('运行')).toBeVisible()
    expect(stored()).toMatchObject([
        {
            control: {
                range: true,
                variable: 'start',
                endVariable: 'end',
                dateTime: {
                    zone: 'UTC',
                    precision: 'MINUTE',
                    hour12: true,
                    editable: true,
                },
            },
        },
    ])
    await page.goto('/workshop/run/clock')
    await expect(page.getByLabel('开始时间', { exact: true })).toHaveValue(
        '06:00 AM'
    )
    await expect(page.getByLabel('结束时间', { exact: true })).toHaveValue(
        '06:00 PM'
    )
})
