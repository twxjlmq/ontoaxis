import { test, expect, type Page } from './fixtures/browser'
import { configurationWorkspace } from './fixtures/configuration'
import { holdPreviews, pipelineButton } from './fixtures/pipeline'

const now = '2026-12-18T01:30:00+08:00'
const source = {
    id: 'orders',
    kind: 'SOURCE',
    label: '订单',
    tableId: 'orders',
    sourceId: 'db',
    x: 30,
    y: 10,
    inputs: [],
}
const field = { name: 'customer', type: 'varchar', origin: 'orders' }
const output = { name: 'customer_code', type: 'varchar', origin: 'orders' }
const reusable = {
    id: 'normalize',
    label: '规范客户编码',
    kind: 'TRANSFORM',
    inputs: ['orders'],
    x: 350,
    y: 10,
    steps: [
        {
            kind: 'DERIVE',
            target: 'customer_code',
            expression: {
                op: 'TRIM',
                args: [{ op: 'COLUMN', value: 'customer' }],
            },
        },
    ],
}
const flow = {
    id: 'orders',
    name: '订单清洗',
    description: '',
    nodes: [source],
    publishedVersion: 0,
    version: 1,
}

async function openBoard(page: Page, action = '转换', includeReusable = false) {
    await configurationWorkspace(page)
    let saved = {
        ...flow,
        nodes: includeReusable ? [source, reusable] : [source],
    }
    const calls: string[] = []
    await page.route(
        '**/api/dataconnection/data-source/db/raw-tables/orders/fields',
        (route) =>
            route.fulfill({ json: { code: 200, msg: '成功', data: [field] } })
    )
    await page.route('**/api/pipeline/flow/**', async (route) => {
        const request = route.request()
        const path = new URL(request.url()).pathname.split('/flow/')[1]
        let data: unknown
        if (path === 'list') data = { items: [saved], total: 1 }
        else if (path === 'orders/detail') data = saved
        else if (path === 'orders/update') {
            saved = { ...saved, ...request.postDataJSON(), version: 2 }
            data = saved
        } else if (path === 'compile' || path === 'preview') {
            const { nodeId } = request.postDataJSON()
            if (path === 'preview') calls.push(nodeId)
            data = {
                fields:
                    nodeId === source.id || action === '拆分'
                        ? [field]
                        : [field, output],
                rows: path === 'preview' ? [[' abc ', 'ABC']] : [],
                beforeFields: [],
                beforeRows: [],
                hits: 1,
                issues: [],
                sql: 'SELECT "customer" FROM "orders"',
                truncated: false,
                readAt: now,
            }
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/pipeline/flows/design/orders')
    await page.locator('.ont-step[data-kind="SOURCE"] button').click()
    await page
        .getByRole('button', { name: '执行' + action, exact: true })
        .click()
    return calls
}

async function select(page: Page, label: string, value: string) {
    await page.getByRole('combobox', { name: label, exact: true }).click()
    await page.getByRole('option', { name: value, exact: true }).click()
}
test('搜索表达式、嵌套函数、预览并应用，保存后可继续编辑', async ({ page }) => {
    await page.setViewportSize({ width: 1450, height: 1050 })
    await openBoard(page)
    await page.getByPlaceholder('搜索转换或函数').fill('upper')
    await page.getByRole('button', { name: /转大写/ }).click()
    await page.getByPlaceholder('输入列名').fill('customer_code')
    await select(page, '文本运算', '去除首尾空格 · TRIM')
    await select(page, '文本取值', 'customer')
    await page.getByRole('textbox', { name: '节点名称' }).fill('规范客户编码')
    await page.getByRole('button', { name: '运行预览' }).click()
    await expect(page.getByText('ABC', { exact: true })).toBeVisible()
    const header = page
        .getByRole('tabpanel', { name: '预览节点' })
        .getByRole('columnheader', { name: 'customer', exact: true })
    await expect(
        header.locator('.ont-field-type-icon[title="varchar"]')
    ).toBeVisible()
    await page.getByPlaceholder('搜索转换或函数').clear()
    await expect(page.getByText('分组聚合', { exact: false })).toBeVisible()
    await expect(
        page.getByRole('option', { name: 'customer', exact: true })
    ).toHaveCount(0)
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/pipeline-transforms.png',
        })
    await page.getByRole('button', { name: '伪代码' }).click()
    await expect(
        page.getByRole('list', { name: '转换路径伪代码' })
    ).toContainText('customer_code')
    await page.getByRole('button', { name: '伪代码' }).click()
    await page.getByRole('button', { name: '应用', exact: true }).click()
    await expect(page.locator('.ont-step[data-kind="TRANSFORM"]')).toHaveCount(
        1
    )
    const pending = page.waitForRequest('**/orders/update')
    await page.getByRole('button', { name: '保存', exact: true }).click()
    const body = (await pending).postDataJSON()
    expect(body.nodes[1].steps).toEqual([
        {
            kind: 'DERIVE',
            target: 'customer_code',
            expression: {
                op: 'UPPER',
                args: [
                    { op: 'TRIM', args: [{ op: 'COLUMN', value: 'customer' }] },
                ],
            },
        },
    ])
    await page.locator('.ont-step[data-kind="TRANSFORM"] button').click()
    await page.getByRole('button', { name: '编辑转换', exact: true }).click()
    await expect(page.getByPlaceholder('输入列名')).toHaveValue('customer_code')
    await page.getByRole('button', { name: '复制步骤' }).click()
    await expect(page.getByRole('button', { name: '2 · 转大写' })).toBeVisible()
    await page.getByRole('button', { name: '取消', exact: true }).click()
    await expect(page.getByRole('button', { name: '已保存' })).toBeVisible()
})
test('转换页预览显示等待状态，复用结构，停止刷新后保留样例', async ({
    page,
}) => {
    const calls = await openBoard(page)
    const button = pipelineButton(page)
    const panel = page.getByRole('tabpanel', { name: '预览节点' })
    await page.getByRole('button', { name: /重命名列/ }).click()
    await select(page, '*原列', 'customer')
    await page.getByPlaceholder('输入列名').fill('customer_code')
    const pending = await holdPreviews(page)
    await button('运行预览').click()
    await expect(panel).toHaveAttribute('aria-busy', 'true')
    await expect(button('正在读取样例…')).toBeDisabled()
    await expect.poll(() => pending.length).toBe(1)
    await pending[0].fallback()
    await expect(panel.getByText('ABC', { exact: true })).toBeVisible()
    await page.getByRole('tab', { name: '查看结构' }).click()
    await expect(page.getByText('查询语句')).toBeVisible()
    await page.getByRole('tab', { name: '预览节点' }).click()
    await button('刷新样例').click()
    await expect.poll(() => pending.length).toBe(2)
    await button('停止等待').click()
    await pending[1].abort()
    await expect(panel.getByText('ABC', { exact: true })).toBeVisible()
    expect(calls).toHaveLength(1)
    await page.getByPlaceholder('输入列名').fill('code')
    await expect(panel.getByText('ABC', { exact: true })).toHaveCount(0)
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(button('运行预览')).toBeInViewport({ ratio: 1 })
    for (const name of ['参数 0', '取消', '应用', '运行预览']) {
        await expect(button(name).locator('svg')).toBeVisible()
    }
})

test('拆分按端口预览，参数引用后切换分支，取消不会新增节点', async ({
    page,
}) => {
    const calls = await openBoard(page, '拆分')
    await page.getByRole('button', { name: '参数 0' }).click()
    await page.getByRole('button', { name: '添加参数' }).click()
    await page.getByPlaceholder('参数名称').fill('客户')
    await page.getByPlaceholder('参数值').fill('abc')
    await page.getByRole('button', { name: '参数 1' }).click()
    await select(page, '左值取值', 'customer')
    await select(page, '右值运算', '参数 · PARAMETER')
    await select(page, '右值取值', '客户 · STRING')
    await page.getByRole('button', { name: '运行预览' }).click()
    await expect.poll(() => calls.length).toBe(1)
    expect(calls[0]).toMatch(/:true$/)
    await select(page, '拆分结果', 'False · 其余行')
    await page.getByRole('button', { name: '运行预览' }).click()
    await expect.poll(() => calls.length).toBe(2)
    expect(calls[1]).toMatch(/:false$/)
    await page.getByRole('button', { name: '取消', exact: true }).click()
    await expect(page.locator('.ont-step[data-kind="SOURCE"]')).toHaveCount(1)
    await expect(page.locator('.ont-step[data-kind="SPLIT"]')).toHaveCount(0)
})

test('转换配置校验失败不写入画布，修正后可以重试', async ({ page }) => {
    await openBoard(page)
    await page.getByRole('button', { name: /重命名列/ }).click()
    await select(page, '*原列', 'customer')
    await page.getByPlaceholder('输入列名').fill('customer')
    await page.route(
        '**/api/pipeline/flow/compile',
        (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: {
                        fields: [],
                        rows: [],
                        beforeFields: [],
                        beforeRows: [],
                        issues: ['字段名重复'],
                        hits: 0,
                        truncated: false,
                        sql: '',
                        readAt: now,
                    },
                },
            }),
        { times: 1 }
    )
    await page.getByRole('button', { name: '应用', exact: true }).click()
    await expect(page.getByText('字段名重复')).toBeVisible()
    await page.getByPlaceholder('输入列名').fill('customer_code')
    await page.getByRole('button', { name: '应用', exact: true }).click()
    await expect(page.locator('.ont-step[data-kind="TRANSFORM"]')).toHaveCount(
        1
    )
})

test('引用其他节点的转换路径与计算列，追加窗口计算后保留引用', async ({
    page,
}) => {
    await openBoard(page, '转换', true)
    await page.getByRole('button', { name: /引用转换路径/ }).click()
    await select(page, '*引用转换路径', '2 · 规范客户编码')
    await page.getByRole('button', { name: /引用表达式/ }).click()
    await select(page, '表达式取值', '2 · 规范客户编码 / customer_code')
    await page.getByPlaceholder('输入列名').fill('code_copy')
    await page.getByRole('button', { name: /窗口计算/ }).click()
    await select(page, '*排序列（升序）', 'customer')
    await page.getByPlaceholder('输入列名').fill('rank')
    await page.getByRole('button', { name: '伪代码' }).click()
    const code = page.getByRole('list', { name: '转换路径伪代码' })
    await expect(code).toContainText('规范客户编码')
    await expect(code).not.toContainText('normalize')
    const call = page.waitForRequest('**/api/pipeline/flow/compile')
    await page.getByRole('button', { name: '应用', exact: true }).click()
    expect((await call).postDataJSON().nodes[2].steps).toMatchObject([
        { kind: 'REUSE', field: 'normalize' },
        {
            kind: 'DERIVE',
            target: 'code_copy',
            expression: { op: 'REUSE', value: 'normalize:customer_code' },
        },
        {
            kind: 'WINDOW',
            operator: 'ROW_NUMBER',
            field: 'customer',
            target: 'rank',
        },
    ])
    await expect(page.locator('.ont-step[data-kind="TRANSFORM"]')).toHaveCount(
        2
    )
})

test('多条件分支保留默认值并能按英文检索数组函数', async ({ page }) => {
    await openBoard(page)
    const search = page.getByPlaceholder('搜索转换或函数')
    await search.fill('case')
    await page.getByRole('button', { name: /多条件分支/ }).click()
    await page.getByRole('button', { name: '添加条件分支' }).click()
    await expect(page.getByText('结果 2', { exact: true })).toBeVisible()
    await expect(page.getByText('其他情况', { exact: true })).toHaveCount(1)
    await page.getByRole('button', { name: '移除最后一个分支' }).click()
    await expect(page.getByText('结果 2', { exact: true })).toHaveCount(0)
    await search.fill('array_concat')
    await page.getByRole('button', { name: /合并数组/ }).click()
    await expect(page.getByText('第二个数组', { exact: true })).toBeVisible()
})

test('字段选项和分组标签显示类型图标，不拼接类型文本', async ({ page }) => {
    await page.setViewportSize({ width: 1450, height: 1050 })
    await openBoard(page)
    await page.getByPlaceholder('搜索转换或函数').fill('aggregate')
    await page.getByRole('button', { name: /分组聚合/ }).click()
    await page
        .locator('.el-select')
        .filter({
            has: page.getByRole('combobox', {
                name: '分组列',
                exact: true,
            }),
        })
        .click()
    const option = page.getByRole('option', {
        name: 'customer',
        exact: true,
    })
    await expect(
        option.locator('.ont-field-type-icon[title="varchar"]')
    ).toBeVisible()
    await option.click()
    await page.keyboard.press('Escape')
    const tag = page
        .locator('.ont-step-form .el-select__selected-item')
        .filter({ hasText: 'customer' })
    await expect(
        tag.locator('.ont-field-type-icon[title="varchar"]')
    ).toBeVisible()
    await expect(tag).not.toContainText('varchar')
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path:
                process.env.ONT_PREVIEW_DIR + '/pipeline-transform-fields.png',
        })
})
