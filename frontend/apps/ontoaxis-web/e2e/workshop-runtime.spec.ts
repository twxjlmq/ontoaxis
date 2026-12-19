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

async function configure(page: Page, withSets = false) {
    await configurationWorkspace(page.context(), false, true, withSets)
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
            case '/api/object/action/available':
                return list([finishAction])
            case '/api/workshop/app/work/run':
                return reply(app)
            case '/api/object/instance/orders/schema':
                return reply({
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
            case '/api/object/action/finish/available':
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
        origin: { appId: 'work', release: 2, widgetId: 'wACTION' },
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
    await page.route('**/api/object/instance/orders/schema*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    operations: [],
                    editable: [],
                    protectedType: false,
                    searchable: [],
                    masked: [],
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

test('变量配置选择已保存集合版本，动态条件与应用查询叠加', async ({ page }) => {
    await configure(page, true)
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    const saved = {
        id: 'saved',
        name: '有效订单',
        kind: 'DYNAMIC',
        typeId: 'orders',
        version: 3,
        audit,
        description: '',
    }
    const query = {
        search: '订单',
        keyword: '复核',
        page: 1,
        pageSize: 20,
        filters: [],
        sort: '',
        descending: true,
    }
    const match = { operator: 'MATCH', search: '', filters: [] }
    const intersect = { ...match, operator: 'INTERSECT' }
    const dynamic = [
        { ...match, search: '订单' },
        { ...match, search: '复核' },
        intersect,
        match,
        intersect,
    ]
    const pages = [
        {
            id: 'ordersPage',
            name: '订单',
            sections: [
                {
                    id: 'section',
                    name: '结果',
                    columns: 1,
                    widgets: [widget('LIST', '订单列表', ['number'])],
                },
            ],
        },
    ]
    let definition = { ...app.definition, pages }
    let payload: unknown
    const expressions: unknown[] = []
    await page.route('**/api/workshop/app/work/detail?*', (r) =>
        r.fulfill(ok({ summary, definition }))
    )
    await page.route('**/api/workshop/app/work/update', (r) => {
        definition = r.request().postDataJSON().definition
        payload = definition.variables
        return r.fulfill(
            ok({ summary: { ...summary, version: 4 }, definition })
        )
    })
    await page.route('**/api/object/instance/orders/query', (r) => {
        expressions.push(r.request().postDataJSON().expression)
        return r.fulfill(ok({ items: [item('A')], total: 1 }))
    })
    await page.route('**/api/object/set/list?*', (r) =>
        r.fulfill(ok({ items: [saved], total: 1 }))
    )
    await page.route('**/api/object/set/saved/history?*', (r) =>
        r.fulfill(ok({ items: [saved, { ...saved, version: 2 }], total: 2 }))
    )
    await page.route('**/api/object/set/saved/detail?*', (r) => {
        const version = Number(
            new URL(r.request().url()).searchParams.get('version')
        )
        return r.fulfill(ok({ summary: { ...saved, version }, ids: [], query }))
    })
    await page.goto('/workshop/apps/design/work')
    await page.getByRole('button', { name: '变量', exact: true }).click()
    const variable = page.getByRole('button', { name: /订单集合/ })
    await variable.click()
    const dialog = page.getByRole('dialog', { name: '变量配置' })
    await dialog.getByText('已保存集合', { exact: true }).click()
    const choose = async (name: string, option: RegExp) => {
        await dialog
            .locator('.el-select__wrapper')
            .filter({ has: page.getByRole('combobox', { name, exact: true }) })
            .click()
        await page.getByRole('option', { name: option }).click()
    }
    await choose('选择对象集合', /有效订单/)
    await choose('集合版本', /V2/)
    await expect(dialog.getByText('正在读取集合…')).toHaveCount(0)
    await dialog.getByRole('button', { name: '确定' }).click()
    await page.getByRole('button', { name: '保存草稿' }).click()
    await expect
        .poll(() => payload)
        .toMatchObject([{ savedSetId: 'saved', savedSetVersion: 2 }])
    await expect.poll(() => expressions.at(-1)).toEqual(dynamic)
    await variable.click()
    await expect(dialog.getByText(/V2 · 有效订单/)).toBeVisible()
})
test('固定集合版本约束列表和函数，函数结果写入变量后执行事件，失效不回退', async ({
    page,
}) => {
    await configure(page, true)
    const variables = [
        {
            ...app.definition.variables[0],
            savedSetId: 'saved',
            savedSetVersion: 2,
        },
        ...['count', 'copied'].map((id) => ({
            kind: 'NUMBER',
            typeId: '',
            id,
            name: id,
            value: '0',
        })),
    ]
    const widgets = [
        widget('LIST', '集合订单', ['number']),
        {
            ...widget('FUNCTION', '统计数量'),
            source: '',
            refId: 'fn',
            version: 3,
            bindings: { orders: '$set.orders' },
            resultVariable: 'count',
            events: [
                { kind: 'SET', source: 'count', target: 'copied', when: '' },
            ],
        },
        {
            ...widget('TEXT', '统计结果'),
            source: '',
            text: '数量 {{count}}，副本 {{copied}}',
        },
    ]
    const pages = [
        {
            id: 'ordersPage',
            name: '订单',
            sections: [{ id: 'section', name: '结果', columns: 2, widgets }],
        },
    ]
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    await page.route('**/api/workshop/app/work/run', (r) =>
        r.fulfill(
            ok({ summary, definition: { ...app.definition, variables, pages } })
        )
    )
    const match = { operator: 'MATCH', search: '', filters: [] }
    const intersection = { ...match, operator: 'INTERSECT' }
    const query = {
        page: 1,
        pageSize: 20,
        sort: '',
        descending: true,
        search: '',
        filters: [],
        expression: [{ ...match, ids: ['A'] }],
    }
    const scope = [...query.expression, match, intersection]
    let unavailable = false
    await page.route('**/api/object/set/saved/detail?version=2', (r) =>
        unavailable
            ? r.fulfill({ status: 404 })
            : r.fulfill(
                  ok({
                      summary: {
                          id: 'saved',
                          typeId: 'orders',
                          name: '已选订单',
                          kind: 'STATIC',
                          version: 2,
                          description: '',
                          audit,
                      },
                      ids: ['A'],
                      query,
                  })
              )
    )
    const queries: unknown[] = [],
        calls: unknown[] = []
    await page.route('**/api/object/instance/orders/query', (r) => {
        queries.push(r.request().postDataJSON().expression)
        return r.fulfill(ok({ items: [item('A')], total: 1 }))
    })
    await page.route('**/api/workshop/app/work/function', (r) => {
        calls.push(r.request().postDataJSON().objectSets.orders.expression)
        return r.fulfill(ok({ type: 'NUMBER', value: '1' }))
    })
    await page.goto('/workshop/run/work')
    await expect.poll(() => queries.length).toBeGreaterThan(0)
    for (const expression of queries) expect(expression).toEqual(scope)
    const run = page.getByRole('button', { name: '运行函数' })
    await run.click()
    await expect.poll(() => calls).toEqual([scope])
    await expect(page.getByText('数量 1，副本 1')).toBeVisible()
    unavailable = true
    const before = queries.length
    await page.reload()
    await expect(run).toBeDisabled()
    await expect(page.getByText(/请检查对象集合的类型/).first()).toBeVisible()
    expect(queries).toHaveLength(before)
    unavailable = false
    await page
        .getByRole('button', { name: '重试', exact: true })
        .first()
        .click()
    await expect(run).toBeEnabled()
    await expect.poll(() => queries.length).toBeGreaterThan(before)
    expect(queries.at(-1)).toEqual(scope)
})
test('函数接收对象选择和派生集合，分页不重算，清空仍保留空输入', async ({
    page,
}) => {
    await configure(page)
    const base = app.definition.variables[0]
    const variables = [
        base,
        { ...base, id: 'picked', name: '选中集合' },
        {
            ...base,
            id: 'diff',
            name: '其余订单',
            transform: { kind: 'SUBTRACT', left: 'orders', right: 'picked' },
        },
    ]
    const widgets = [
        { ...widget('OBJECT_SELECTOR', '选择订单'), selection: 'picked' },
        {
            ...widget('FUNCTION', '已选数量'),
            refId: 'count',
            source: '',
            version: 3,
            bindings: { input: '$set.picked' },
        },
        {
            ...widget('XY', '其余订单的状态'),
            source: '',
            analysis: {
                display: 'BAR',
                operator: 'COUNT',
                measure: '',
                function: {
                    refId: 'calculate',
                    version: 2,
                    bindings: { orders: '$set.diff' },
                },
            },
        },
        widget('LIST', '全部订单', ['number']),
        widget('FILTER', '查询范围', []),
    ]
    const pages = [
        {
            id: 'sales',
            name: '订单',
            sections: [{ id: 'section', name: '结果', columns: 2, widgets }],
        },
    ]
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    await page.route('**/api/workshop/app/work/run', (route) =>
        route.fulfill(
            ok({ summary, definition: { ...app.definition, variables, pages } })
        )
    )
    let lastPage = 0
    await page.route('**/api/object/instance/orders/query', (route) => {
        const { page } = route.request().postDataJSON()
        lastPage = page
        return route.fulfill(
            ok({
                items: [item(page === 1 ? 'A' : 'B')],
                page,
                pageSize: 20,
                total: 21,
            })
        )
    })
    const calls: unknown[] = []
    await page.route('**/api/workshop/app/work/function', (route) => {
        const body = route.request().postDataJSON()
        calls.push(body)
        if (body.widgetId === 'wFUNCTION')
            return route.fulfill(ok({ type: 'NUMBER', value: '1' }))
        return route.fulfill(
            ok({
                type: 'AGGREGATION_2D',
                value: JSON.stringify([{ keys: ['待处理'], value: '20' }]),
            })
        )
    })
    await page.goto('/workshop/run/work')
    const query = {
        page: 1,
        pageSize: 20,
        sort: '',
        descending: false,
        filters: [],
        search: '',
    }
    const match = { operator: 'MATCH', filters: [], search: '' }
    const selected = (ids: string[]) => ({ ...match, ids })
    const expected = (ids: string[], search = '') => ({
        release: 2,
        version: 3,
        widgetId: 'wXY',
        objectId: '',
        layer: 0,
        objectSets: {
            diff: {
                ...query,
                expression: [
                    { ...match, search },
                    selected(ids),
                    { ...match, operator: 'SUBTRACT' },
                ],
            },
        },
    })
    await expect(page.getByText('查看数据')).toBeVisible()
    expect(calls).toEqual([expected([])])
    await page.getByRole('button', { name: '选择订单', exact: true }).click()
    await page.getByRole('checkbox', { name: '选择 订单A' }).click()
    await expect.poll(() => calls[1]).toEqual(expected(['A']))
    await page.getByRole('button', { name: '完成', exact: true }).click()
    await page.getByRole('button', { name: '运行函数' }).click()
    await expect(page.locator('output')).toHaveText('1')
    expect(calls[2]).toEqual({
        release: 2,
        version: 3,
        widgetId: 'wFUNCTION',
        objectId: '',
        objectSets: { picked: { ...query, expression: [selected(['A'])] } },
    })
    await page
        .getByRole('region', { name: '结果' })
        .getByRole('button', { name: '下一页' })
        .click()
    await expect.poll(() => lastPage).toBe(2)
    await expect(
        page.getByRole('button', { name: '选择 订单B', exact: true })
    ).toBeVisible()
    expect(calls).toHaveLength(3)
    await page.getByRole('button', { name: '选择订单', exact: true }).click()
    await page.getByRole('button', { name: '清空', exact: true }).click()
    await expect.poll(() => calls[3]).toEqual(expected([]))
    await expect(page.locator('output')).toHaveCount(0)
    await page.getByRole('button', { name: '完成', exact: true }).click()
    await page.getByRole('textbox', { name: '搜索对象', exact: true }).fill('B')
    await page.getByRole('button', { name: '应用筛选' }).click()
    await expect.poll(() => calls.at(-1)).toEqual(expected([], 'B'))
})

test('助手接收应用变量，固定发布版本，写回文本和集合并在清空后恢复空集合', async ({
    page,
}) => {
    await configure(page)
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    const variables = ['客户', '结论'].map((name, index) => ({
        id: 'text' + index,
        name,
        kind: 'STRING',
        typeId: '',
        value: index ? '' : '甲公司',
    }))
    variables.push(...app.definition.variables)
    const widgets = [
        {
            ...widget('AGENT', '客户助手'),
            source: '',
            refId: 'help',
            version: 2,
            bindings: { customer: '$var.text0', matches: '$output.orders' },
            resultVariable: 'text1',
        },
        { ...widget('TEXT', '输出'), source: '', text: '摘要 {{text1}}' },
        widget('LIST', '订单列表', ['number']),
    ]
    const pages = [
        {
            id: 'main',
            name: '工作台',
            sections: [
                { id: 'agentBlock', name: '客户咨询', columns: 1, widgets },
            ],
        },
    ]
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'workshop:app:read',
                'workshop:app:run',
                'object:type:read',
                'object:instance:read',
                'object:set:read',
                'aip:agent:read',
                'wiki:article:read',
                'aip:agent:execute',
                'system:llm-provider:execute',
            ])
        )
    )
    await page.route('**/api/workshop/app/work/run', (r) =>
        r.fulfill(
            ok({ summary, definition: { ...app.definition, pages, variables } })
        )
    )
    const references = [{ id: 'rule', release: 3 }]
    await page.route('**/api/wiki/article/rule/detail?*', (r) =>
        r.fulfill(ok({ summary: { title: '订单规则' } }))
    )
    const definition = {
        name: '客户助手',
        description: '',
        avatar: '',
        instructions: '测试',
        placeholder: '输入咨询',
        temperature: 0,
        model: 'assistant',
        providerId: 'p',
        providerVersion: 0,
        starters: ['查订单'],
        references,
        tools: [
            {
                name: 'orders',
                kind: 'OBJECT',
                description: '查询',
                refId: 'orders',
                version: 0,
            },
        ],
        variables: [
            {
                name: 'matches',
                kind: 'OBJECT_SET',
                description: '集合',
                visible: true,
                objectTypeId: 'orders',
                setId: 'set',
                setVersion: 1,
                value: '',
                outputFrom: 'orders',
            },
            {
                name: 'customer',
                kind: 'STRING',
                description: '',
                visible: true,
                objectTypeId: '',
                setId: '',
                setVersion: 0,
                value: '',
            },
        ],
    }
    await page.route('**/api/aip/agent/help/detail*', (r) =>
        r.fulfill(
            ok({
                summary: {
                    ...summary,
                    id: 'help',
                    name: definition.name,
                    note: '',
                    avatar: '',
                    version: 2,
                    release: 2,
                    changed: false,
                },
                definition,
            })
        )
    )
    const selections: string[][] = []
    await page.route('**/api/object/instance/orders/query', (route) => {
        const query = route.request().postDataJSON()
        const ids: string[] = query.expression?.[0]?.ids ?? ['全部']
        selections.push(ids)
        return route.fulfill(
            ok({
                items: ids.map((id) => item(id)),
                total: ids.length,
                page: 1,
                pageSize: 20,
            })
        )
    })
    let request: unknown
    await page.route('**/api/aip/agent/help/run', (r) => {
        const body = r.request().postDataJSON()
        request = body
        return r.fulfill(
            ok({
                requestId: body.requestId,
                answer: '有三笔订单',
                objectSets: { matches: ['A', 'B', 'C'] },
                objectCitations: [],
                references,
                steps: [
                    { kind: 'WIKI', name: '订单规则', elapsedMs: 3, page: 7 },
                ],
                variables: { customer: '甲公司' },
                actionId: '',
                actionVersion: 0,
                parameters: {},
            })
        )
    })
    await page.goto('/workshop/run/work')
    await expect.poll(() => selections.at(-1)).toEqual([])
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    async function send() {
        await page.getByPlaceholder('输入咨询').fill('查订单')
        await button('发送').click()
        await button('确认发送').click()
        await expect(page.getByText('摘要 有三笔订单')).toBeVisible()
        await expect.poll(() => selections.at(-1)).toEqual(['A', 'B', 'C'])
    }
    for (const action of ['设为空集合', '恢复初始集合', '清空对话']) {
        await send()
        if (action === '清空对话') await button(action).click()
        else {
            await button('运行设置').click()
            await button(action).click()
            await button('完成').click()
        }
        await expect.poll(() => selections.at(-1)).toEqual([])
    }
    await send()
    await page.getByRole('button', { name: /PDF 第 7 页/ }).click()
    await expect(page).toHaveURL(/wiki\/articles\?id=rule&release=3&pdfPage=7/)
    expect(request).toMatchObject({
        release: 2,
        variables: { customer: '甲公司' },
        origin: { appId: 'work', release: 2, widgetId: 'wAGENT' },
    })
})

test('受保护的 Workshop 动作只回填允许明文检索的属性', async ({ page }) => {
    const { writes } = await configure(page)
    await page.route('**/api/object/instance/orders/schema*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    summary: type,
                    definition: { ...definition, identity: [] },
                    protectedType: true,
                    operations: ['EDIT'],
                    editable: ['state'],
                    searchable: ['state'],
                    masked: ['number'],
                },
            },
        })
    )
    await page.goto('/workshop/run/work')
    await page.getByRole('button', { name: '选择 订单B' }).click()
    await page.getByRole('button', { name: '完结订单' }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('待处理', { exact: true })).toBeVisible()
    await dialog.getByRole('button', { name: '预览变更' }).click()
    await expect(dialog.getByText('变更预览')).toBeVisible()
    expect(writes[0]).toMatchObject({
        objectId: 'B',
        values: { state: '待处理' },
    })
})
