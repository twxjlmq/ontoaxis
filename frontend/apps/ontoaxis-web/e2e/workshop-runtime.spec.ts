import { openDesignerTab } from './fixtures/designer'
import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const audit = { creator: '小林', createTime: '2026-12-18T03:00:00Z' }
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
const field = {
    name: '单号',
    code: 'number',
    type: 'STRING',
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
}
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
        field,
        {
            ...field,
            name: '状态',
            code: 'state',
            type: 'ENUM',
            options: ['待处理', '已完成'],
        },
        { ...field, name: '内部备注', code: 'memo', display: 'HIDDEN' },
    ],
}
const item = (id: string, state = '待处理') => ({
    id,
    businessKey: id,
    title: '订单' + id,
    properties: { number: id, state },
    release: 1,
    version: 3,
    runId: '',
    deletionCandidate: false,
    audit,
})
const widget = (kind: string, name: string, fields: string[] = []) => ({
    kind,
    name,
    id: 'w' + kind,
    source: 'orders',
    fields,
    text: '',
    refId: '',
    version: 0,
    bindings: {},
})
const summary = {
    name: '订单工作台',
    description: '订单查询与处理',
    version: 3,
    release: 2,
    audit,
    id: 'work',
    changed: true,
}
const app = {
    summary,
    definition: {
        name: summary.name,
        description: summary.description,
        variables: [
            {
                id: 'orders',
                name: '订单集合',
                kind: 'OBJECT_SET',
                typeId: type.id,
                value: '',
            },
        ],
        pages: [
            {
                id: 'ordersPage',
                name: '订单总览',
                sections: [
                    {
                        id: 'filters',
                        name: '筛选订单',
                        columns: 2,
                        widgets: [
                            widget('FILTER', '条件', ['state']),
                            widget('METRIC', '订单数量'),
                        ],
                    },
                    {
                        id: 'cases',
                        name: '列表与详情',
                        columns: 2,
                        widgets: [
                            widget('TABLE', '订单列表', ['number', 'state']),
                            widget('DETAIL', '当前订单'),
                            widget('CHART', '状态分布', ['state']),
                            {
                                ...widget('FUNCTION', '风险等级'),
                                refId: 'fn',
                                version: 1,
                                bindings: { number: '$field.number' },
                            },
                            {
                                ...widget('ACTION', '完结订单'),
                                refId: 'finish',
                                version: 2,
                            },
                        ],
                    },
                ],
            },
            {
                id: 'related',
                name: '关联分析',
                sections: [
                    {
                        id: 'links',
                        name: '关联信息',
                        columns: 1,
                        widgets: [widget('GRAPH', '关系图')],
                    },
                ],
            },
        ],
    },
}

const finishAction = {
    id: 'finish',
    typeName: type.name,
    version: 2,
    audit,
    definition: {
        effect: 'EDIT',
        name: '完结订单',
        code: 'finish',
        description: '',
        status: 'ACTIVE',
        typeId: type.id,
        linkTypeId: '',
        parameters: ['state'],
        required: ['state'],
        defaults: {},
        conditionField: '',
        conditionValue: '',
        reviewer: '',
    },
}

async function configure(page: Page) {
    await configurationWorkspace(page.context(), false, true)
    const queries: unknown[] = [],
        calls: unknown[] = [],
        writes: unknown[] = [],
        linked: string[] = []
    let status = '待处理'
    await page.context().route('**/api/{object,workshop}/**', async (route) => {
        const request = route.request()
        const url = new URL(request.url())
        const reply = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        const list = (items: unknown[]) =>
            reply({ items, total: items.length, page: 1, pageSize: 20 })
        const diff = {
            objectId: 'B',
            objectVersion: 4,
            linkId: '',
            before: { state: '待处理' },
            after: { state: '已完成' },
        }
        switch (url.pathname) {
            case '/api/workshop/app/list':
                return list([])
            case '/api/object/instance/types':
                return list([type])
            case '/api/object/action/list':
                return list([finishAction])
            case '/api/workshop/app/work/run':
                return reply(app)
            case '/api/object/type/orders/detail':
                return reply({
                    summary: type,
                    definition,
                    release: 1,
                    references: [],
                    versions: [],
                })
            case '/api/object/instance/orders/query': {
                const query = request.postDataJSON()
                queries.push(query)
                return list(
                    [item('A'), item('B', status)].filter((row) =>
                        row.title.includes(query.search)
                    )
                )
            }
            case '/api/workshop/app/work/function':
                calls.push(request.postDataJSON())
                return reply({ value: '低风险', type: 'STRING' })
            case '/api/object/link/instances': {
                const id = url.searchParams.get('objectId') ?? ''
                linked.push(id)
                return list([
                    {
                        id: 'relation',
                        version: 1,
                        sourceId: id,
                        targetId: 'C',
                        sourceTypeId: type.id,
                        targetTypeId: type.id,
                        sourceTitle: item(id).title,
                        targetTitle: item('C').title,
                        typeId: 'related',
                        forwardName: '相关订单',
                        reverseName: '相关订单',
                        release: 1,
                        runId: '',
                        properties: {},
                        validFrom: audit.createTime,
                        audit,
                    },
                ])
            }
            case '/api/object/action/finish/detail':
                return reply(finishAction)
            case '/api/object/action/finish/preview':
                writes.push(request.postDataJSON())
                return reply(diff)
            case '/api/object/action/finish/execute':
                writes.push(request.postDataJSON())
                status = '已完成'
                return reply({
                    id: 'r1',
                    actionId: 'finish',
                    name: '完结订单',
                    version: 2,
                    status: 'SUCCEEDED',
                    message: '已确认处理',
                    result: diff,
                    audit,
                })
            default:
                return route.abort()
        }
    })
    return { queries, calls, writes, linked }
}

async function open(page: Page) {
    const { queries, calls, writes, linked } = await configure(page)
    await page.goto('/workshop/run/work')
    const detail = page
        .getByRole('article')
        .filter({ has: page.getByRole('heading', { name: '当前订单' }) })
    await expect(detail).toContainText('订单A')
    return { queries, calls, writes, linked, detail }
}

test('选择对象联动详情、函数与跨页关系图，筛选使用同一集合', async ({
    page,
}) => {
    const { queries, calls, writes, linked, detail } = await open(page)
    await expect(page.getByText('内部备注')).toHaveCount(0)
    await expect(page.getByText(/本页 2 个对象/)).toBeVisible()
    await page.getByRole('button', { name: '选择 订单B' }).click()
    await expect(detail).toContainText('订单B')
    expect(calls).toHaveLength(0)
    await page.getByRole('button', { name: '运行函数' }).click()
    await expect(page.getByText('低风险')).toBeVisible()
    expect(calls).toEqual([
        { release: 2, version: 3, widgetId: 'wFUNCTION', objectId: 'B' },
    ])
    await page.getByRole('button', { name: '关联分析' }).click()
    await expect(page.getByRole('button', { name: '订单C' })).toBeVisible()
    expect(linked).toEqual(['B'])
    await page.getByRole('button', { name: '订单总览' }).click()
    await expect(detail).toContainText('订单B')
    expect(queries).toHaveLength(1)
    await page.getByRole('textbox', { name: '搜索对象' }).fill('A')
    await page.getByRole('button', { name: '应用筛选' }).click()
    await expect(detail).toContainText('订单A')
    await expect(page.getByText(/本页 1 个对象/)).toBeVisible()
    expect(queries).toHaveLength(2)
    expect(queries[1]).toMatchObject({ page: 1, search: 'A' })
    expect(writes).toHaveLength(0)
})

test('运行页按选中对象版本预览和执行动作，完成后重新查询', async ({ page }) => {
    const { queries, writes, detail } = await open(page)
    await page.getByRole('button', { name: '选择 订单B' }).click()
    await page.getByRole('button', { name: '完结订单' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByText('待处理', { exact: true }).click()
    await page.getByRole('option', { name: '已完成' }).click()
    await dialog.getByRole('button', { name: '预览变更' }).click()
    await expect(dialog.getByText('变更预览')).toBeVisible()
    expect(writes).toHaveLength(1)
    expect(writes[0]).toMatchObject({
        objectId: 'B',
        objectVersion: 3,
        version: 2,
        values: { state: '已完成' },
    })
    await dialog.getByRole('button', { name: '确认执行' }).click()
    await expect(dialog.getByText('已确认处理')).toBeVisible()
    await dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await expect(detail).toContainText('已完成')
    expect(writes).toHaveLength(2)
    expect(writes[0]).toEqual(writes[1])
    expect(queries).toHaveLength(2)
})

test('选行设置变量并打开抽屉，直接赋值立即可见，派生条件下一次触发时生效', async ({
    page,
}) => {
    const { writes } = await configure(page)
    const variable = (id: string, value: string) => ({
        id,
        name: id,
        kind: 'BOOLEAN',
        typeId: '',
        value,
    })
    const step = (kind: string, target: string, source = '', when = '') => ({
        kind,
        target,
        source,
        when,
    })
    const layout = {
        mode: 'DRAWER',
        parent: '',
        width: 480,
        height: 0,
        side: 'RIGHT',
        visibleWhen: '',
        stateVariable: '',
        collapsible: false,
        collapsed: false,
    }
    const table = {
        ...widget('TABLE', '订单'),
        events: [
            step('SET', 'flag', 'yes'),
            step('OPEN', 'drawer', '', 'flag'),
            step('NAVIGATE', 'next', '', 'inverse'),
        ],
    }
    const pages = [
        {
            id: 'home',
            name: '首页',
            sections: [
                { id: 'list', name: '订单列表', columns: 1, widgets: [table] },
                {
                    id: 'drawer',
                    name: '处理订单',
                    layout,
                    columns: 1,
                    widgets: [
                        widget('DETAIL', '订单明细'),
                        {
                            ...widget('BUTTON', '返回列表'),
                            source: '',
                            events: [
                                step('CLOSE', 'drawer'),
                                step('NAVIGATE', 'home'),
                            ],
                        },
                    ],
                },
            ],
        },
        {
            id: 'next',
            name: '跟进',
            sections: [
                {
                    id: 'status',
                    name: '状态',
                    columns: 1,
                    widgets: [
                        {
                            ...widget('TEXT', '值'),
                            text: '更新后 {{inverse}}',
                            source: '',
                        },
                    ],
                },
            ],
        },
    ]
    const variables = [
        ...app.definition.variables,
        variable('flag', 'false'),
        variable('yes', 'true'),
        {
            ...variable('inverse', ''),
            transform: { kind: 'NOT', left: 'flag', right: '' },
        },
    ]
    await page.route('**/api/workshop/app/work/run', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    summary,
                    definition: { ...app.definition, pages, variables },
                },
            },
        })
    )
    await page.goto('/workshop/run/work')
    await page.getByRole('button', { name: '选择 订单B' }).click()
    const drawer = page.getByRole('dialog', { name: '处理订单' })
    await expect(drawer).toContainText('订单B')
    await drawer.getByRole('button', { name: '返回列表' }).click()
    await expect(drawer).toBeHidden()
    await expect(page.getByRole('button', { name: '首页' })).toHaveAttribute(
        'aria-current',
        'page'
    )
    await page.getByRole('button', { name: '跟进' }).click()
    await expect(page.getByText('更新后 false')).toBeVisible()
    expect(writes).toHaveLength(0)
})

test('跨页修改筛选时保留派生集合依赖，分页前提交差集表达式', async ({
    page,
}) => {
    const { queries } = await configure(page)
    const base = app.definition.variables[0]
    const variables = [
        base,
        { ...base, id: 'other', name: '已处理' },
        {
            ...base,
            id: 'diff',
            name: '待办',
            transform: { kind: 'SUBTRACT', left: 'orders', right: 'other' },
        },
    ]
    const pages = [
        {
            id: 'result',
            name: '待办集合',
            sections: [
                {
                    id: 'results',
                    name: '待处理',
                    columns: 1,
                    widgets: [{ ...widget('METRIC', '数量'), source: 'diff' }],
                },
            ],
        },
        {
            id: 'filter',
            name: '调整范围',
            sections: [
                {
                    id: 'input',
                    name: '原始范围',
                    columns: 1,
                    widgets: [widget('FILTER', '筛选')],
                },
            ],
        },
    ]
    await page.route('**/api/workshop/app/work/run', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    summary,
                    definition: { ...app.definition, pages, variables },
                },
            },
        })
    )
    await page.goto('/workshop/run/work')
    await expect.poll(() => queries.length).toBe(1)
    await page.getByRole('button', { name: '调整范围' }).click()
    await page.getByRole('textbox', { name: '搜索对象' }).fill('A')
    await page.getByRole('button', { name: '应用筛选' }).click()
    await expect
        .poll(() => queries)
        .toContainEqual(
            expect.objectContaining({
                page: 1,
                expression: [
                    { operator: 'MATCH', filters: [], search: 'A' },
                    { operator: 'MATCH', filters: [], search: '' },
                    { operator: 'SUBTRACT', filters: [], search: '' },
                ],
            })
        )
    await page.getByRole('button', { name: '待办集合' }).click()
    await expect(page.getByRole('heading', { name: '数量' })).toBeVisible()
})

for (const scenario of ['待办工作台', '对象分析']) {
    test(scenario + '模板绑定对象并生成可编辑布局', async ({ page }, info) => {
        await page.setViewportSize({ width: 1500, height: 920 })
        const { queries, writes } = await configure(page)
        await page.goto('/workshop/apps')
        page = await openDesignerTab(page, '新建应用')
        const picker = page.getByRole('dialog', { name: '新建应用' })
        await picker.getByRole('button', { name: scenario }).click()
        await picker.getByRole('combobox', { name: '对象类型' }).click()
        await page.getByRole('option', { name: /订单 · Order/ }).click()
        if (scenario === '待办工作台') {
            await picker.getByRole('combobox', { name: '处理动作' }).click()
            await page.getByRole('option', { name: /完结订单/ }).click()
        } else {
            await picker.getByRole('combobox', { name: '分组属性' }).click()
            await page.getByRole('option', { name: '状态' }).click()
        }
        await picker.getByRole('button', { name: '开始搭建' }).click()
        await expect(
            page.getByRole('button', { name: '选择 订单A' })
        ).toBeVisible()
        expect(queries).toHaveLength(1)
        if (scenario === '待办工作台') {
            await expect(
                page
                    .getByRole('button', { name: '完结订单', exact: true })
                    .last()
            ).toBeDisabled()
        } else {
            await expect(page.getByText(/本页 2 个对象/)).toBeVisible()
        }
        await page.screenshot({
            animations: 'disabled',
            path: info.outputPath(
                'template-' +
                    (scenario === '待办工作台' ? 'inbox' : 'analysis') +
                    '.png'
            ),
        })
        await page.getByRole('button', { name: '预览', exact: true }).click()
        await expect(
            page.getByRole('button', { name: '选择 订单B' })
        ).toBeVisible()
        expect(writes).toEqual([])
    })
}

test('透视表与图表使用整个筛选集合，交换行列和明细翻页不重复统计', async ({
    page,
}, info) => {
    await page.setViewportSize({ width: 1560, height: 1020 })
    await configure(page)
    await page.route('**/api/object/type/orders/detail*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    summary: type,
                    definition: {
                        ...definition,
                        properties: [
                            ...definition.properties,
                            {
                                ...field,
                                name: '下单日期',
                                code: 'day',
                                type: 'DATE',
                            },
                        ],
                    },
                    release: 1,
                    references: [],
                    versions: [],
                },
            },
        })
    )
    const chart = (
        kind: string,
        name: string,
        display: string,
        fields = ['state']
    ) => ({
        ...widget(kind, name, fields),
        analysis: { operator: 'COUNT', measure: '', display },
    })
    const pages = [
        {
            id: 'stats',
            name: '履约情况',
            sections: [
                {
                    id: 'analysis',
                    name: '订单分析',
                    columns: 2,
                    widgets: [
                        chart('PIVOT', '每日订单量', 'TABLE', ['day', 'state']),
                        chart('PIE', '订单状态分布', 'DONUT'),
                        chart('XY', '订单量趋势', 'LINE', ['day']),
                        widget('TABLE', '订单明细', ['number', 'day', 'state']),
                    ],
                },
            ],
        },
    ]
    await page.route('**/api/workshop/app/work/run', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { summary, definition: { ...app.definition, pages } },
            },
        })
    )
    await page.route('**/api/object/instance/orders/query', (route) => {
        const { page: current } = route.request().postDataJSON()
        const rows = Array.from({ length: current === 1 ? 20 : 10 }, (_, i) => {
            const n = i + 1 + (current - 1) * 20
            const day =
                n <= 12 ? '2026-12-16' : n <= 21 ? '2026-12-17' : '2026-12-18'
            const record = item(
                'SO-' + n,
                n <= 7 || (n > 12 && n <= 15) || (n > 21 && n <= 23)
                    ? '待处理'
                    : '已完成'
            )
            return { ...record, properties: { ...record.properties, day } }
        })
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items: rows, total: 30, page: current, pageSize: 20 },
            },
        })
    })
    const requests: string[][] = []
    await page.route('**/api/object/instance/orders/aggregate', (route) => {
        const { dimensions } = route.request().postDataJSON()
        requests.push(dimensions)
        const groups =
            dimensions.length === 2
                ? [
                      ['2026-12-16', '待处理', 7],
                      ['2026-12-16', '已完成', 5],
                      ['2026-12-17', '待处理', 3],
                      ['2026-12-17', '已完成', 6],
                      ['2026-12-18', '待处理', 2],
                      ['2026-12-18', '已完成', 7],
                  ]
                : dimensions[0] === 'state'
                  ? [
                        ['待处理', 12],
                        ['已完成', 18],
                    ]
                  : [
                        ['2026-12-16', 12],
                        ['2026-12-17', 9],
                        ['2026-12-18', 9],
                    ]
        const data = groups.map((row) => ({
            keys: row.slice(0, -1),
            value: String(row.at(-1)),
            count: row.at(-1),
        }))
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/workshop/run/work')
    const pivot = page.getByRole('table', { name: '每日订单量' })
    await expect(
        pivot.getByRole('rowheader', { name: '2026-12-16' })
    ).toBeVisible()
    await expect(page.getByText('对象数 · 全部 30 个对象')).toHaveCount(3)
    await expect(page.getByRole('img', { name: '订单状态分布' })).toBeVisible()
    await expect(page.getByRole('img', { name: '订单量趋势' })).toBeVisible()
    await page.screenshot({
        path: info.outputPath('analysis.png'),
        animations: 'disabled',
    })
    await page.getByRole('button', { name: '交换行列' }).click()
    await expect(
        pivot.getByRole('columnheader', { name: '2026-12-16' })
    ).toBeVisible()
    await page.getByRole('button', { name: '下一页' }).click()
    await expect(
        page.getByRole('button', { name: '选择 订单SO-21', exact: true })
    ).toBeVisible()
    await expect(
        pivot.getByRole('columnheader', { name: '2026-12-16' })
    ).toBeVisible()
    expect(requests).toHaveLength(3)
    await page.getByRole('button', { name: '查看数据' }).first().click()
    await expect(
        page.getByRole('table', { name: '订单状态分布' })
    ).toContainText('18')
    await page.getByRole('button', { name: '刷新应用数据' }).click()
    await expect.poll(() => requests.length).toBe(6)
})
