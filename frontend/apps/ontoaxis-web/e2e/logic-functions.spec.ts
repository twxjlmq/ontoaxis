import { openDesignerTab } from './fixtures/designer'
import { test, expect, type Page } from './fixtures/browser'
import { configurationWorkspace } from './fixtures/configuration'

async function capture(page: Page, file: string) {
    if (process.env.ONTOAXIS_LOGIC_SCREENSHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(file + '.png'),
            animations: 'disabled',
        })
}

async function workspace(page: Page, readOnly = false, releases = 0) {
    await configurationWorkspace(page.context(), readOnly)
    const audit = { creator: '小林', createTime: '2026-12-18T02:00:00Z' }
    const summary = {
        id: 'f',
        name: '计算金额',
        code: 'total',
        description: '示例',
        owner: 'u',
        version: 1,
        release: releases,
        changed: true,
        audit,
    }
    let definition: unknown = {
        name: summary.name,
        code: summary.code,
        description: '示例',
        inputs: [{ name: 'count', type: 'NUMBER', description: '数量' }],
        blocks: [
            {
                name: 'amount',
                operator: 'MULTIPLY',
                arguments: [
                    { kind: 'REF', value: 'count' },
                    { kind: 'NUMBER', value: '5' },
                ],
            },
        ],
        outputType: 'NUMBER',
        tests: [],
    }
    const run = {
        id: 'r',
        functionId: 'f',
        version: 1,
        release: 0,
        mode: 'PREVIEW',
        status: 'SUCCEEDED',
        caller: 'u',
        message: '',
        elapsedUs: 75,
        audit,
    }
    const writes = new Map<string, unknown>()
    let deleted = false
    await page.context().route('**/api/logic/function/**', (route) => {
        const request = route.request()
        const action = new URL(request.url()).pathname.split('/').pop() ?? ''
        const reply = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        if (request.method() === 'POST')
            writes.set(action, request.postDataJSON())
        switch (action) {
            case 'list':
                return reply({
                    items: deleted ? [] : [summary],
                    total: deleted ? 0 : 1,
                })
            case 'create':
            case 'update':
                definition = request.postDataJSON().definition
                summary.name = request.postDataJSON().definition.name
                if (action === 'update') summary.version++
                return reply({ summary, definition })
            case 'publish':
                summary.version++
                summary.release = 1
                summary.changed = false
                return reply({ summary, definition })
            case 'delete':
                deleted = true
                return reply(null)
            case 'detail': {
                const release = Number(
                    new URL(request.url()).searchParams.get('release')
                )
                return reply({
                    summary: {
                        ...summary,
                        release: release || summary.release,
                    },
                    definition,
                })
            }
            case 'runs':
                return reply({ items: [run], total: 1 })
            case 'preview':
            case 'execute':
            case 'test': {
                const passed =
                    action !== 'test' ||
                    request.postDataJSON().definition.tests[0].expected === '15'
                return reply({
                    run: {
                        ...run,
                        mode: action.toUpperCase(),
                        status: passed ? 'SUCCEEDED' : 'FAILED',
                    },
                    value: '15',
                    steps:
                        action === 'preview'
                            ? [
                                  {
                                      name: 'amount',
                                      type: 'NUMBER',
                                      value: '15',
                                      elapsedUs: 20,
                                  },
                              ]
                            : [],
                    assertions:
                        action === 'test'
                            ? [
                                  {
                                      name: '测试 1',
                                      passed,
                                      actual: '15',
                                      message: passed
                                          ? '通过'
                                          : '结果与预期不一致',
                                  },
                              ]
                            : [],
                })
            }
            default:
                return route.fulfill({ status: 404 })
        }
    })
    await page.goto('/logic/functions')
    return writes
}
test('独立设计页保留原列表查询，刷新后仍打开同一函数', async ({ page }) => {
    await workspace(page)
    const search = page.getByRole('textbox', { name: '搜索函数' })
    await search.fill('金额')
    await search.press('Enter')
    const designer = await openDesignerTab(page, '计算金额')
    await expect(designer).toHaveURL('/logic/functions/design/f')
    await expect(designer.getByLabel('输入名称')).toHaveValue('count')
    await designer.reload()
    await expect(designer.getByLabel('输入名称')).toHaveValue('count')
    await designer.getByRole('button', { name: '返回函数' }).click()
    await expect.poll(() => designer.isClosed()).toBe(true)
    await expect(search).toHaveValue('金额')
})

test('只读用户直接访问新建设计页时不可创建', async ({ page }) => {
    await workspace(page, true)
    await page.goto('/logic/functions/design')
    await expect(page.getByText('没有新建权限')).toBeVisible()
    await page.getByRole('button', { name: '返回列表' }).click()
    await expect(page).toHaveURL('/logic/functions')
    await expect(page.getByRole('button', { name: '计算金额' })).toBeVisible()
})

test('试算、单元测试、发布、指定版本执行与历史', async ({ page }) => {
    const writes = await workspace(page)
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    page = await openDesignerTab(page, '计算金额')
    await page.getByLabel('运行输入 count').fill('3')
    await button('试算草稿').click()
    await expect(page.getByText('数字 · 20 μs')).toBeVisible()
    await capture(page, 'designer')
    expect(writes.get('preview')).toMatchObject({
        version: 1,
        inputs: { count: '3' },
    })
    await button('将结果保存为单元测试').click()
    await expect(page.getByLabel('期望输出')).toHaveValue('15')
    await button('运行全部').click()
    await expect(page.getByText('通过 1 / 1')).toBeVisible()
    await page.getByLabel('输入名称').fill('units')
    await page.getByLabel('输入名称').blur()
    await button('保存草稿').click()
    await button('发布').click()
    await button('确认发布').click()
    await page.getByRole('combobox', { name: '查看版本' }).press('Enter')
    await page.getByRole('option', { name: '已发布 V1' }).click()
    await page.getByLabel('运行输入 units').fill('3')
    await button('执行 V1').click()
    await expect(page.getByText('75 μs')).toBeVisible()
    expect(writes.get('update')).toMatchObject({
        definition: {
            tests: [{ inputs: { units: '3' }, expected: '15' }],
            blocks: [
                {
                    arguments: [
                        { kind: 'REF', value: 'units' },
                        { kind: 'NUMBER', value: '5' },
                    ],
                },
            ],
        },
    })
    expect(writes.get('execute')).toEqual({
        release: 1,
        inputs: { units: '3' },
    })
    await button('运行历史').click()
    await expect(page.getByText('草稿试算')).toBeVisible()
    await capture(page, 'history')
})
test('创建函数，常量和步骤引用，未发布可删除', async ({ page }) => {
    const writes = await workspace(page)
    const list = page
    page = await openDesignerTab(list, '新建函数')
    await page.getByLabel('函数名称').fill('商品金额')
    await page.getByLabel('API 名称', { exact: true }).fill('price')
    await page.getByRole('button', { name: '创建', exact: true }).click()
    await expect(page).toHaveURL('/logic/functions/design/f')
    await expect(list.getByRole('button', { name: '商品金额' })).toBeVisible()
    await page.getByText('添加输入').click()
    await page.getByRole('button', { name: '添加步骤' }).click()
    await page.getByRole('combobox', { name: '选择运算' }).click()
    await page.getByRole('option', { name: '乘 · MULTIPLY' }).click()
    await page.getByRole('combobox', { name: '选择引用' }).first().click()
    await page.getByRole('option', { name: 'input1 · 数字' }).click()
    await page.getByRole('combobox', { name: '参数来源' }).last().press('Enter')
    await page.getByRole('option', { name: '数字', exact: true }).click()
    await page.getByLabel('右值常量').fill('5')
    await page.getByRole('button', { name: '保存草稿' }).click()
    await expect(page.getByRole('button', { name: '保存草稿' })).toBeDisabled()
    await page.getByRole('button', { name: '返回函数' }).click()
    await expect.poll(() => page.isClosed()).toBe(true)
    page = list
    expect(writes.get('update')).toMatchObject({
        definition: {
            code: 'price',
            blocks: [
                {
                    operator: 'MULTIPLY',
                    arguments: [
                        { kind: 'REF', value: 'input1' },
                        { kind: 'NUMBER', value: '5' },
                    ],
                },
            ],
        },
    })
    await page.getByRole('button', { name: '删除', exact: true }).click()
    await page.getByRole('button', { name: '确认删除' }).click()
    await expect(page.getByText('暂无匹配的函数')).toBeVisible()
})
test('图表聚合仅作输出，三维聚合可引用上一步的数值列表并保存重开', async ({
    page,
}) => {
    const writes = await workspace(page)
    page = await openDesignerTab(page, '计算金额')
    const add = async (op: string) => {
        await page.getByRole('button', { name: '添加步骤' }).click()
        await page.getByRole('combobox', { name: '选择运算' }).last().click()
        await page.getByRole('option', { name: op }).click()
    }
    await add('追加数字 · APPEND_NUMBER')
    await page.getByRole('combobox', { name: '选择引用' }).last().click()
    await page.getByRole('option', { name: 'amount · 步骤' }).click()
    await add('二维聚合 · AGGREGATE_2D')
    await expect(page.getByLabel('分段键 · 文本列表常量')).toHaveCount(0)
    await page.getByRole('combobox', { name: '选择运算' }).last().click()
    await page.getByRole('option', { name: '三维聚合 · AGGREGATE_3D' }).click()
    await page.getByLabel('横轴键 · 文本列表常量').fill('["一月"]')
    await page.getByLabel('分段键 · 文本列表常量').fill('["华东"]')
    await page.getByRole('combobox', { name: '参数来源' }).last().press('Enter')
    await expect(
        page.getByRole('option', { name: '三维聚合', exact: true })
    ).toHaveCount(0)
    await page.getByRole('option', { name: '引用', exact: true }).click()
    await page.getByRole('combobox', { name: '选择引用' }).last().click()
    await page.getByRole('option', { name: 'step1 · 步骤' }).click()
    const save = page.getByRole('button', { name: '保存草稿' })
    await save.click()
    await expect(save).toBeDisabled()
    expect(writes.get('update')).toMatchObject({
        definition: {
            outputType: 'AGGREGATION_3D',
            blocks: [
                { operator: 'MULTIPLY' },
                { operator: 'APPEND_NUMBER' },
                {
                    operator: 'AGGREGATE_3D',
                    arguments: [
                        { kind: 'STRING_LIST', value: '["一月"]' },
                        { kind: 'STRING_LIST', value: '["华东"]' },
                        { kind: 'REF', value: 'step1' },
                    ],
                },
            ],
        },
    })
    await page.reload()
    await expect(page.getByLabel('分段键 · 文本列表常量')).toHaveValue(
        '["华东"]'
    )
})

test('只读权限与暗色布局', async ({ page }) => {
    await workspace(page, true)
    await expect(page.getByRole('button', { name: '新建函数' })).toHaveCount(0)
    page = await openDesignerTab(page, '计算金额')
    await page.emulateMedia({ colorScheme: 'dark' })
    await expect(page.getByLabel('输入名称')).toBeDisabled()
    await expect(page.getByText('没有执行函数权限')).toBeVisible()
    await capture(page, 'readonly')
    await page.setViewportSize({ width: 820, height: 720 })
    await expect(page.getByText('调试器')).toBeVisible()
    await capture(page, 'narrow')
})
test('历史版本之间可直接切换，离开有更改的草稿需确认', async ({ page }) => {
    await workspace(page, false, 2)
    page = await openDesignerTab(page, '计算金额')
    const versions = page.getByRole('combobox', { name: '查看版本' })
    for (const name of ['已发布 V1', '已发布 V2', '当前草稿']) {
        await versions.press('Enter')
        await page.getByRole('option', { name }).click()
        if (name !== '当前草稿') {
            await expect(
                page.getByRole('button', { name: '执行 ' + name.slice(-2) })
            ).toBeVisible()
            await expect(page.getByLabel('输入名称')).toBeDisabled()
        }
    }
    await page.getByLabel('输入说明').fill('尚未保存')
    await page.getByRole('button', { name: '返回函数' }).click()
    await page.getByRole('button', { name: '取消' }).click()
    await expect(page.getByLabel('输入说明')).toHaveValue('尚未保存')
    await page.getByRole('button', { name: '返回函数' }).click()
    await page.getByRole('button', { name: '放弃更改' }).click()
    await expect.poll(() => page.isClosed()).toBe(true)
})
test('失败时清理旧结果，隐藏原始异常并显示未通过测试的实际值', async ({
    page,
}) => {
    await workspace(page)
    page = await openDesignerTab(page, '计算金额')
    await page.getByLabel('运行输入 count').fill('3')
    const preview = page.getByRole('button', { name: '试算草稿' })
    await preview.click()
    await expect(page.getByText('数字 · 20 μs')).toBeVisible()
    await page
        .context()
        .route(
            '**/api/logic/function/f/preview',
            (route) =>
                route.fulfill({ status: 422, json: { msg: '原始错误信息' } }),
            { times: 1 }
        )
    await preview.click()
    await expect(
        page.getByRole('button', { name: '查看运行历史' })
    ).toBeVisible()
    await expect(page.getByText('原始错误信息')).toHaveCount(0)
    await expect(page.getByText('数字 · 20 μs')).toHaveCount(0)
    await preview.click()
    await page.getByRole('button', { name: '将结果保存为单元测试' }).click()
    await page.getByLabel('期望输出').fill('16')
    await page.getByRole('button', { name: '运行全部' }).click()
    await expect(page.getByText('通过 0 / 1')).toBeVisible()
    await expect(page.getByText('结果与预期不一致')).toBeVisible()
    await expect(page.getByText('实际输出 "15"')).toBeVisible()
})

test('对象集合绑定已发布类型，试算搜索词并按分组、分段及数值属性聚合', async ({
    page: list,
}, info) => {
    const writes = await workspace(list)
    const summary = {
        name: '订单',
        id: 'orders',
        code: 'Order',
        description: '',
        owner: 'u',
        version: 1,
        publishedVersion: 1,
        status: 'ACTIVE',
        visibility: 'NORMAL',
        icon: 'lucide:box',
        color: '#2367CE',
        audit: { creator: '小林', createTime: '2026-12-18T02:00:00Z' },
    }
    const property = (
        code: string,
        name: string,
        type: string,
        display = 'TEXT'
    ) => ({
        code,
        name,
        type,
        display,
        description: '',
        source: 'ACTION',
        field: '',
        referenceTypeId: '',
        required: true,
        indexed: true,
        options: [],
        defaultValue: '',
        unit: '',
        precision: 0,
        scale: 0,
    })
    const definition = {
        ...summary,
        pluralName: '订单',
        identity: ['region'],
        titleProperty: 'region',
        deprecationReason: '',
        deprecationDate: '',
        replacementId: '',
        datasetId: '',
        revision: 0,
        properties: [
            property('region', '地区', 'STRING'),
            property('month', '月份', 'STRING'),
            property('total', '金额', 'DECIMAL'),
            property('cost', '成本', 'DECIMAL', 'HIDDEN'),
        ],
    }
    const response = (data: unknown) => ({
        json: { code: 200, msg: '成功', data },
    })
    await list.context().route('**/api/object/instance/types*', (route) =>
        route.fulfill(
            response({
                items: [
                    summary,
                    {
                        ...summary,
                        id: 'second',
                        name: '出库单',
                        code: 'Delivery',
                    },
                ],
                total: 2,
            })
        )
    )
    let calls = 0
    await list.context().route('**/api/object/instance/*/schema*', (route) => {
        if (!calls++)
            return route.fulfill({
                status: 500,
                json: { code: 500, msg: '加载失败' },
            })
        const selected = route.request().url().includes('/second/')
        return route.fulfill(
            response({
                operations: [],
                editable: [],
                protectedType: false,
                searchable: [],
                masked: [],
                summary,
                release: 1,
                references: [],
                versions: [],
                definition: selected
                    ? { ...definition, name: '出库单' }
                    : definition,
            })
        )
    })
    const page = await openDesignerTab(list, '计算金额')
    await page.setViewportSize({ width: 1560, height: 1120 })
    async function choose(label: string, name: string) {
        const input = page.getByRole('combobox', { name: label })
        await input.press('ArrowDown')
        const id = await input.getAttribute('aria-controls')
        await page
            .locator('#' + id)
            .getByRole('option', { name, exact: true })
            .click()
    }
    await page.getByLabel('输入名称').fill('orders')
    await page.getByLabel('输入说明').fill('要统计的订单')
    await choose('输入类型', '对象集合')
    await choose('对象类型', '订单 · Order')
    await page.getByRole('button', { name: '重新加载属性' }).click()
    await choose('选择运算', '集合计数 · SET_COUNT')
    const run = page.getByRole('button', { name: '试算草稿' })
    await run.click()
    await expect
        .poll(() => writes.get('preview'))
        .toMatchObject({ inputs: { orders: '' } })
    await page.getByLabel('运行输入 orders').fill('华东')
    await run.click()
    await expect
        .poll(() => writes.get('preview'))
        .toMatchObject({ inputs: { orders: '华东' } })
    await choose('选择运算', '集合二维聚合 · SET_AGGREGATE_2D')
    await choose('分组属性', '月份')
    await expect(page.getByRole('combobox', { name: '数值属性' })).toHaveCount(
        0
    )
    await choose('聚合方式', '求和')
    await page.getByRole('combobox', { name: '数值属性' }).click()
    await expect(page.getByRole('option', { name: '成本' })).toHaveCount(0)
    await expect(page.getByRole('option', { name: '地区' })).toHaveCount(0)
    await page.getByRole('option', { name: '金额', exact: true }).click()
    await choose('选择运算', '集合三维聚合 · SET_AGGREGATE_3D')
    await choose('分段属性', '地区')
    const save = page.getByRole('button', { name: '保存草稿' })
    await save.click()
    await expect(save).toBeDisabled()
    expect(writes.get('update')).toMatchObject({
        definition: {
            inputs: [{ type: 'OBJECT_SET', name: 'orders', typeId: 'orders' }],
            outputType: 'AGGREGATION_3D',
            blocks: [
                {
                    operator: 'SET_AGGREGATE_3D',
                    arguments: [
                        { kind: 'REF', value: 'orders' },
                        ...['month', 'region', 'SUM', 'total'].map((value) => ({
                            kind: 'STRING',
                            value,
                        })),
                    ],
                },
            ],
        },
    })
    await page.reload()
    await expect(page.getByText('金额', { exact: true }).first()).toBeVisible()
    await page.screenshot({
        path: info.outputPath('logic-set.png'),
        animations: 'disabled',
    })
    await page.getByLabel('运行输入 orders').fill('华东')
    await choose('对象类型', '出库单 · Delivery')
    await expect(page.getByLabel('运行输入 orders')).toHaveValue('')
    await expect(page.getByRole('combobox', { name: '数值属性' })).toHaveCount(
        0
    )
})
