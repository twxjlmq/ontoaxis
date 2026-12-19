import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
import { openDesignerTab } from './fixtures/designer'

const variable = (id: string, name: string, kind = 'STRING', value = '') => ({
    id,
    name,
    kind,
    typeId: kind === 'OBJECT_SET' ? 'orders' : '',
    value,
})
const widget = (id: string, name: string, kind: string) => ({
    id,
    name,
    kind,
    text: '',
    bindings: {},
    source: '',
    refId: '',
    fields: [],
    version: 0,
})
const control = (variable: string) => ({
    variable,
    placeholder: '',
    multiline: false,
    options: [],
})
const audit = { creator: '小林', createTime: '2026-12-18T00:00:00Z' }

async function app(
    page: Page,
    widgets: unknown[],
    extra: ReturnType<typeof variable>[] = []
) {
    const ctx = page.context()
    await configurationWorkspace(ctx, false, true)
    const summary = {
        id: 'options',
        name: '订单筛选',
        version: 1,
        description: '',
        release: widgets.length ? 1 : 0,
        changed: !widgets.length,
        audit,
    }
    let definition = {
        name: summary.name,
        description: '',
        variables: [
            variable('start', '开始', 'STRING', '2026-12-01'),
            variable('end', '结束', 'STRING', '2026-12-31'),
            variable('status', '状态'),
            {
                ...variable('options', '可选地区', 'STRING_ARRAY'),
                values: ['华北', '华东', '西南'],
            },
            {
                ...variable('chosen', '选中地区', 'STRING_ARRAY'),
                values: ['华东'],
            },
            variable('copied', '已选副本', 'STRING_ARRAY'),
            variable('source', '候选订单', 'OBJECT_SET'),
            variable('target', '筛选订单', 'OBJECT_SET'),
            ...extra,
        ],
        pages: [
            {
                id: 'home',
                name: '首页',
                sections: [
                    { id: 'section', name: '筛选条件', columns: 2, widgets },
                ],
            },
        ],
    }
    await ctx.route('**/api/workshop/app/**', (route) => {
        const action = new URL(route.request().url()).pathname.split('/').pop()
        if (action === 'update') {
            definition = route.request().postDataJSON().definition
            summary.version++
        }
        if (action === 'publish') {
            summary.release++
            summary.version++
            summary.changed = false
        }
        const data =
            action === 'list'
                ? { items: [summary], total: 1, pageSize: 20, page: 1 }
                : { definition, summary }
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    return () => definition.pages[0].sections[0].widgets
}

async function choose(page: Page, label: string, name: string) {
    const input = page.getByRole('combobox', { name: label }).last()
    await input.press('ArrowDown')
    const id = await input.getAttribute('aria-controls')
    await page
        .locator('#' + id)
        .getByRole('option', { name, exact: true })
        .click()
}

test('设计器配置日期范围和动态复选框，发布重开后展示变量默认值', async ({
    page: list,
}) => {
    await list.setViewportSize({ width: 1560, height: 960 })
    const stored = await app(list, [])
    await list.goto('/workshop/apps')
    const page = await openDesignerTab(list, '订单筛选')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    async function add(name: string) {
        await button('添加组件').first().click()
        await page
            .getByRole('dialog', { name: '添加组件' })
            .getByRole('button', { name })
            .click()
    }
    await add('日期选择器')
    await page.getByText('日期范围', { exact: true }).click()
    await choose(page, '开始日期变量', '开始')
    await choose(page, '结束日期变量', '结束')
    await add('字符串下拉框')
    await page.getByRole('radio', { name: '变量', exact: true }).press('Space')
    await choose(page, '选项变量', '可选地区')
    await page.getByRole('radio', { name: '多选', exact: true }).press('Space')
    await page
        .getByRole('radio', { name: '复选框', exact: true })
        .press('Space')
    await button('新建字符串数组变量').click()
    await page.getByPlaceholder('输入便于识别的变量名称').fill('筛选地区')
    await page.getByPlaceholder('每行一个值').fill('华东\n华东')
    await button('确定').click()
    await expect(page.getByText('请删除重复的值')).toBeVisible()
    await page.getByPlaceholder('每行一个值').fill('华东')
    await button('确定').click()
    await expect(
        page.getByText('筛选地区', { exact: true }).first()
    ).toBeVisible()
    await button('发布').click()
    await page.getByRole('button', { name: '确认发布' }).click()
    await expect(button('运行')).toBeVisible()
    expect(stored()).toMatchObject([
        { control: { range: true, variable: 'start', endVariable: 'end' } },
        {
            control: {
                multiple: true,
                optionsVariable: 'options',
                variable: expect.any(String),
                presentation: 'INLINE',
            },
        },
    ])
    await page.reload()
    await expect(page.getByRole('checkbox', { name: '华东' })).toBeChecked()
    await page.goto('/workshop/run/options')
    await expect(page.getByPlaceholder('开始日期')).toHaveValue('2026-12-01')
    await expect(page.getByPlaceholder('结束日期')).toHaveValue('2026-12-31')
    await expect(page.getByRole('checkbox', { name: '华东' })).toBeChecked()
})

test('对象属性生成候选项、数组多选与日期范围联动，事件复制与重置数组', async ({
    page,
}, info) => {
    await page.setViewportSize({ width: 1360, height: 920 })
    await app(page, [
        {
            ...widget('date', '订单日期', 'DATE_PICKER'),
            control: {
                ...control('start'),
                range: true,
                endVariable: 'end',
                filterSource: 'target',
                filterProperty: 'date',
            },
        },
        {
            ...widget('locations', '地区', 'DROPDOWN'),
            control: {
                ...control('chosen'),
                multiple: true,
                optionsVariable: 'options',
                filterSource: 'target',
                filterProperty: 'location',
            },
            events: [
                { kind: 'SET', target: 'copied', source: 'chosen', when: '' },
            ],
        },
        {
            ...widget('copy', '抄送地区', 'DROPDOWN'),
            control: {
                ...control('copied'),
                multiple: true,
                presentation: 'INLINE',
                optionsVariable: 'options',
            },
        },
        {
            ...widget('states', '订单状态', 'DROPDOWN'),
            control: {
                ...control('status'),
                presentation: 'INLINE',
                optionsSource: 'source',
                optionsProperty: 'status',
            },
        },
        {
            ...widget('summary', '筛选条件', 'TEXT'),
            text: '{{start}} 至 {{end}} · {{status}}',
        },
        {
            ...widget('reset', '还原地区', 'BUTTON'),
            events: [{ kind: 'RESET', target: 'chosen', source: '', when: '' }],
        },
        { ...widget('count', '符合条件', 'METRIC'), source: 'target' },
        {
            ...widget('editEnd', '结束日期输入', 'TEXT_INPUT'),
            control: control('end'),
        },
    ])
    const json = await orderType(page)
    const queries: unknown[] = []
    await page.route('**/api/object/instance/orders/query', (route) => {
        const body = route.request().postDataJSON()
        if (body.filters.length) queries.push(body.filters)
        return route.fulfill(
            json({ items: [], total: 0, page: 1, pageSize: 20 })
        )
    })
    let includeLongOption = false
    await page.route('**/api/object/instance/orders/aggregate', (route) => {
        expect(route.request().postDataJSON()).toMatchObject({
            operator: 'COUNT',
            dimensions: ['status'],
        })
        return route.fulfill(
            json(
                [
                    '待发货',
                    '已发货',
                    ...(includeLongOption ? ['长'.repeat(257)] : []),
                ].map((status) => ({
                    keys: [status],
                    count: 1,
                    value: '1',
                }))
            )
        )
    })
    await page.goto('/workshop/run/options')
    await page.getByRole('radio', { name: '待发货' }).press('Space')
    await expect(
        page.getByText('2026-12-01 至 2026-12-31 · 待发货')
    ).toBeVisible()
    const input = page.getByRole('combobox', { name: '地区' })
    await input.press('ArrowDown')
    await page.getByRole('option', { name: '华北' }).click()
    await input.press('Escape')
    await expect(page.getByRole('checkbox', { name: '华北' })).toBeChecked()
    await expect(page.getByRole('checkbox', { name: '华东' })).toBeChecked()
    await expect
        .poll(() => queries.at(-1))
        .toEqual(
            expect.arrayContaining([
                expect.objectContaining({
                    operator: 'IN',
                    property: 'location',
                    values: ['华东', '华北'],
                }),
                expect.objectContaining({
                    operator: 'GTE',
                    property: 'date',
                    value: '2026-12-01',
                }),
                expect.objectContaining({
                    operator: 'LTE',
                    property: 'date',
                    value: '2026-12-31',
                }),
            ])
        )
    await page.getByPlaceholder('开始日期').click()
    await page
        .getByRole('gridcell', { name: '12', exact: true })
        .first()
        .click()
    await page
        .getByRole('gridcell', { name: '20', exact: true })
        .first()
        .click()
    await expect(
        page.getByText('2026-12-12 至 2026-12-20 · 待发货')
    ).toBeVisible()
    await page.screenshot({
        animations: 'disabled',
        path: info.outputPath('workshop-options.png'),
    })
    await page.getByRole('button', { name: '还原地区' }).click()
    await expect
        .poll(() => queries.at(-1))
        .toEqual(
            expect.arrayContaining([
                expect.objectContaining({
                    property: 'location',
                    values: ['华东'],
                }),
            ])
        )
    await expect(page.getByRole('checkbox', { name: '华北' })).toBeChecked()
    const end = page.getByRole('textbox', { name: '结束日期输入' })
    await end.fill('2026-12-06')
    await end.blur()
    await expect(
        page.getByText(/结束日期不能早于开始日期，未应用筛选/)
    ).toBeVisible()
    await expect
        .poll(() => queries.at(-1))
        .toEqual([expect.objectContaining({ property: 'location' })])
    await page.getByRole('button', { name: '清空日期' }).click()
    await expect(end).toHaveValue('')
    await expect(page.getByPlaceholder('开始日期')).toHaveValue('')
    includeLongOption = true
    await page.getByRole('button', { name: '刷新应用数据' }).click()
    await expect(page.getByText('超过 256 个字符的选项不可选择')).toBeVisible()
    await expect(page.getByRole('radio', { name: /长长/ })).toBeDisabled()
})

async function orderType(page: Page) {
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
    const properties = ['location', 'date', 'status', 'units'].map((code) => ({
        code,
        name: (
            {
                date: '下单日期',
                units: '件数',
                location: '地区',
                status: '状态',
            } as Record<string, string>
        )[code],
        type:
            code === 'date' ? 'DATE' : code === 'units' ? 'INTEGER' : 'STRING',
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
    }))
    const definition = {
        ...summary,
        pluralName: '订单',
        identity: ['location'],
        titleProperty: 'location',
        deprecationReason: '',
        deprecationDate: '',
        replacementId: '',
        datasetId: '',
        revision: 0,
        properties,
    }
    const json = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    await page
        .context()
        .route('**/api/object/instance/orders/schema*', (route) =>
            route.fulfill(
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

    return json
}

test('设计器发布多系列双轴和混合图层并保留各自联动', async ({
    page: list,
}, info) => {
    await list.setViewportSize({ width: 1560, height: 1060 })
    const stored = await app(list, [])
    const json = await orderType(list)
    await list
        .context()
        .route('**/api/object/instance/orders/query', (route) =>
            route.fulfill(json({ items: [], total: 0, page: 1, pageSize: 20 }))
        )
    await list
        .context()
        .route('**/api/object/instance/orders/aggregate', (route) =>
            route.fulfill(
                json([
                    {
                        keys: ['2026-12-10'],
                        count: 3,
                        value:
                            route.request().postDataJSON().operator === 'COUNT'
                                ? '3'
                                : '8',
                    },
                ])
            )
        )
    await list.goto('/workshop/apps')
    const page = await openDesignerTab(list, '订单筛选')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await button('添加组件').first().click()
    await page
        .getByRole('dialog', { name: '添加组件' })
        .getByRole('button', { name: /XY 图表/ })
        .click()
    await choose(page, '对象集合', '候选订单')
    await choose(page, '分组属性', '下单日期')
    await button('添加系列').click()
    await expect(page.getByText('系列 2', { exact: true })).toBeVisible()
    await expect(page.getByText('分段属性', { exact: true })).toHaveCount(0)
    await choose(page, '选择时筛选', '筛选订单')
    await expect(
        page.getByText('件数 · 求和', { exact: true }).first()
    ).toBeVisible()
    await page
        .getByRole('radio', { name: '右轴', exact: true })
        .last()
        .press('Space')
    await choose(page, '聚合方式', '最大值')
    await choose(page, '聚合方式', '求和')
    await expect(
        page.getByRole('radio', { name: '右轴', exact: true }).last()
    ).toBeChecked()
    await button('添加图层').click()
    await expect(button('删除图层')).toBeVisible()
    await button('删除图层').click()
    await expect(button('删除图层')).toHaveCount(0)
    await button('添加图层').click()
    await page.getByRole('textbox', { name: '图层名称' }).fill('件数趋势')
    await choose(page, '聚合方式', '平均值')
    await choose(page, '数值属性', '件数')
    await choose(page, '选择时筛选', '筛选订单')
    await page.getByRole('button', { name: '坐标轴设置', exact: true }).click()
    await page.getByPlaceholder('例如，订单数').fill('订单数')
    await page.getByPlaceholder('例如，销售额').fill('件数')
    await expect(
        page.getByText(/图层 2 · 件数 · 平均值.*右轴/).last()
    ).toBeVisible()
    await page.screenshot({
        path: info.outputPath('series-editor.png'),
        animations: 'disabled',
    })
    await button('发布').click()
    await page.getByRole('button', { name: '确认发布' }).click()
    await expect(button('运行')).toBeVisible()
    expect(stored()).toMatchObject([
        {
            kind: 'XY',
            fields: ['date'],
            source: 'source',
            analysis: {
                operator: 'COUNT',
                filterSource: 'target',
                series: [{ operator: 'SUM', measure: 'units', axis: 'RIGHT' }],
                leftTitle: '订单数',
                rightTitle: '件数',
                layers: [
                    {
                        name: '件数趋势',
                        source: 'source',
                        fields: ['date'],
                        axis: 'RIGHT',
                        filterSource: 'target',
                        operator: 'AVG',
                        measure: 'units',
                        display: 'LINE',
                    },
                ],
            },
        },
    ])
    await page.reload()
    await expect(
        page.getByText(/图层 2 · 件数 · 平均值.*右轴/).last()
    ).toBeVisible()
    await expect(
        page.getByText(/图层 1 · 件数 · 求和.*右轴/).last()
    ).toBeVisible()
})

test('函数聚合图层选择版本、绑定参数后发布，重开保留散点和对数刻度', async ({
    page: list,
}, info) => {
    await list.setViewportSize({ width: 1560, height: 1080 })
    const stored = await app(list, [])
    const summary = {
        id: 'margin',
        name: '按地区计算利润',
        code: 'margin',
        description: '',
        owner: 'u',
        version: 6,
        release: 4,
        changed: false,
        audit,
    }
    await list.context().route('**/api/logic/function/**', (route) => {
        const detail = new URL(route.request().url()).pathname.endsWith(
            '/detail'
        )
        const data = detail
            ? {
                  summary,
                  definition: {
                      name: summary.name,
                      code: summary.code,
                      description: '',
                      inputs: [
                          {
                              name: 'region',
                              type: 'STRING',
                              description: '地区',
                          },
                      ],
                      blocks: [],
                      outputType: 'AGGREGATION_3D',
                      tests: [],
                  },
              }
            : { items: [summary], total: 1, page: 1, pageSize: 20 }
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await list.goto('/workshop/apps')
    const page = await openDesignerTab(list, '订单筛选')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    const radio = (name: string) =>
        page.getByRole('radio', { name, exact: true })
    await button('添加组件').first().click()
    await page
        .getByRole('dialog', { name: '添加组件' })
        .getByRole('button', { name: /XY 图表/ })
        .click()
    await radio('函数聚合').press('Space')
    await expect(page.getByText('选择时筛选')).toHaveCount(0)
    await choose(page, 'Logic 函数', '按地区计算利润 · V4')
    await expect(page.getByText(/三维聚合 · 横轴/)).toBeVisible()
    await expect(
        page.getByText('按地区计算利润 · V4', { exact: true }).first()
    ).toBeVisible()
    const fixed = page.getByRole('textbox', { name: 'region 固定值' })
    await fixed.pressSequentially('north-east')
    await expect(fixed).toHaveValue('north-east')
    await expect(fixed).toBeFocused()
    await choose(page, 'region 参数来源', '变量')
    await choose(page, 'region 绑定变量', '状态')
    await radio('散点图').press('Space')
    await button('坐标轴设置').click()
    await radio('对数').first().press('Space')
    await page.getByPlaceholder('例如，订单数').fill('利润（元）')
    await page.screenshot({
        path: info.outputPath('xy-editor.png'),
        animations: 'disabled',
    })
    await button('发布').click()
    await button('确认发布').click()
    await expect(button('运行')).toBeVisible()
    expect(stored()).toMatchObject([
        {
            kind: 'XY',
            source: '',
            fields: [],
            analysis: {
                display: 'SCATTER',
                leftScale: 'LOGARITHMIC',
                function: {
                    refId: 'margin',
                    version: 4,
                    bindings: { region: '$var.status' },
                },
            },
        },
    ])
    await page.reload()
    await page.getByText('XY 图表', { exact: true }).last().click()
    await expect(radio('散点图')).toBeChecked()
    await button('坐标轴设置').click()
    await expect(radio('对数').first()).toBeChecked()
})

test('函数图层按签名绑定同类型对象集合，支持新建、保存及重开', async ({
    page: list,
}, info) => {
    await list.setViewportSize({ width: 1560, height: 1060 })
    const stored = await app(
        list,
        [],
        [
            {
                ...variable('other', '客户集合', 'OBJECT_SET'),
                typeId: 'customers',
            },
        ]
    )
    const json = await orderType(list)
    const summary = {
        id: 'group',
        name: '订单分地区统计',
        code: 'ordersByArea',
        description: '',
        owner: 'u',
        version: 3,
        release: 2,
        changed: false,
        audit,
    }
    await list.context().route('**/api/logic/function/**', (route) => {
        const detail = new URL(route.request().url()).pathname.endsWith(
            '/detail'
        )
        return route.fulfill(
            json(
                detail
                    ? {
                          summary,
                          definition: {
                              name: summary.name,
                              code: summary.code,
                              description: '',
                              inputs: [
                                  {
                                      name: 'orders',
                                      type: 'OBJECT_SET',
                                      typeId: 'orders',
                                      description: '用于统计的订单范围',
                                  },
                              ],
                              blocks: [],
                              outputType: 'AGGREGATION_2D',
                              tests: [],
                          },
                      }
                    : { items: [summary], total: 1, page: 1, pageSize: 20 }
            )
        )
    })
    await list.goto('/workshop/apps')
    const page = await openDesignerTab(list, '订单筛选')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await button('添加组件').first().click()
    await page
        .getByRole('dialog', { name: '添加组件' })
        .getByRole('button', { name: /XY 图表/ })
        .click()
    await page
        .getByRole('radio', { name: '函数聚合', exact: true })
        .press('Space')
    await choose(page, 'Logic 函数', '订单分地区统计 · V2')
    await expect(
        page.getByText('对象集合 · 订单', { exact: true })
    ).toBeVisible()
    await expect(
        page.getByRole('textbox', { name: 'orders 固定值' })
    ).toHaveCount(0)
    await button('新建对象集合').click()
    const input = page.getByRole('combobox', { name: 'orders 绑定对象集合' })
    await input.press('ArrowDown')
    await expect(
        page.getByRole('option', { name: '订单', exact: true })
    ).toBeVisible()
    await expect(page.getByRole('option', { name: '客户集合' })).toHaveCount(0)
    await page.getByRole('option', { name: '筛选订单', exact: true }).click()
    await input.press('ArrowDown')
    await expect(page.getByRole('option', { name: '候选订单' })).toBeVisible()
    await page.screenshot({
        path: info.outputPath('binding.png'),
        animations: 'disabled',
    })
    await input.press('Escape')
    await button('发布').click()
    await button('确认发布').click()
    await expect(button('运行')).toBeVisible()
    expect(stored()).toMatchObject([
        {
            kind: 'XY',
            source: '',
            analysis: {
                function: {
                    refId: 'group',
                    version: 2,
                    bindings: { orders: '$set.target' },
                },
            },
        },
    ])
    await page.reload()
    await page.getByText('XY 图表', { exact: true }).last().click()
    await expect(
        page.getByText('筛选订单', { exact: true }).filter({ visible: true })
    ).toBeVisible()
    await expect(
        page.getByText('对象集合 · 订单', { exact: true })
    ).toBeVisible()
})
