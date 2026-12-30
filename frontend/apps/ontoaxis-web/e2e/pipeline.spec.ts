import { openDesignerTab } from './fixtures/designer'
import { expect, test, type Page } from './fixtures/browser'
import { expectFlowAttribution } from './fixtures/flow-attribution'
import { configurationWorkspace } from './fixtures/configuration'
import { holdPreviews, pipelineButton } from './fixtures/pipeline'

const now = '2026-12-18T01:30:00+08:00'
const field = { name: 'amount', type: 'bigint', origin: 'public.orders' }
const source = {
    id: 'n1',
    kind: 'SOURCE',
    sourceId: 'db',
    tableId: 'raw',
    label: '订单库 / public.orders',
    inputs: [],
    x: 20,
    y: 20,
}
const output = { id: 'n2', kind: 'OUTPUT', inputs: ['n1'], x: 300, y: 20 }
const flow = {
    id: 'orders',
    name: '订单清洗',
    description: '订单金额',
    version: 0,
    publishedVersion: 1,
    audit: {
        creatorId: 'p1',
        creator: '管道创建者',
        createTime: '2026-12-16T12:34:56Z',
        updaterId: 'p2',
        updater: '管道修改者',
        updateTime: now,
    },
    nodes: [source, output],
}

async function workspace(page: Page, readOnly = false, noSourceRead = false) {
    await configurationWorkspace(page.context(), readOnly)
    if (noSourceRead)
        await page
            .context()
            .route('**/api/access/current-permission/list', (route) =>
                route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: [
                            'pipeline:flow:read',
                            'pipeline:flow:execute',
                            'pipeline:flow:publish',
                            'dataconnection:data-source:execute',
                        ],
                    },
                })
            )
    await page
        .context()
        .route('**/api/dataconnection/raw-table/list?*', (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: {
                        items: [
                            {
                                id: 'raw',
                                tableName: 'orders',
                                schemaName: 'public',
                                sourceId: 'db',
                                sourceName: '订单库',
                                sourceEnabled: true,
                            },
                        ],
                        total: 1,
                    },
                },
            })
        )
    await page
        .context()
        .route(
            '**/api/dataconnection/data-source/db/raw-tables/raw/fields',
            (route) =>
                route.fulfill({
                    json: { code: 200, msg: '成功', data: [field] },
                })
        )
    const dataset = { id: 'sales', name: '销售清单', currentVersion: 1 }
    let saved: typeof flow = flow
    await page.context().route('**/api/dataset/definition/deploy', (route) => {
        expect(route.request().postDataJSON()).toEqual({
            flowId: flow.id,
            version: 0,
        })
        saved = { ...saved, version: 1, publishedVersion: 1 }
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [{ ...dataset, outputId: output.id }],
            },
        })
    })
    await page
        .context()
        .route('**/api/dataset/definition/outputs?*', (route) => {
            expect(
                new URL(route.request().url()).searchParams.get('flowId')
            ).toBe(flow.id)
            return route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: [{ ...dataset, outputId: output.id }],
                },
            })
        })
    await page.context().route('**/api/pipeline/flow/**', async (route) => {
        const req = route.request()
        const path = new URL(req.url()).pathname.split('/flow/')[1]
        let data: unknown
        if (path === 'list') data = { items: [flow], total: 1 }
        else if (path === 'orders/detail') {
            data = new URL(req.url()).searchParams.has('release')
                ? {
                      ...saved,
                      audit: { creator: '历史部署者', createTime: now },
                  }
                : saved
        } else if (path === 'create') {
            const body = req.postDataJSON()
            expect(
                body.nodes.map((node: { kind: string }) => node.kind)
            ).toEqual(['SOURCE', 'FILTER', 'OUTPUT'])
            expect(body.nodes[0]).toMatchObject({
                sourceId: 'db',
                tableId: 'raw',
                tableLabel: '订单库 / public.orders',
            })
            expect(body.nodes[0].label).toBeUndefined()
            expect(body.nodes[1]).toMatchObject({
                field: 'amount',
                operator: 'EQ',
                value: '120',
                inputs: [body.nodes[0].id],
            })
            expect(body.nodes[2].inputs).toEqual([body.nodes[1].id])
            expect(body.nodes[2].label).toBe('销售清单')
            saved = { ...flow, ...body, publishedVersion: 0 }
            data = saved
        } else if (path === 'orders/validate-deployment') {
            expect(req.postDataJSON()).toEqual({ version: 0 })
            data = [{ nodeId: output.id, name: dataset.name, fields: [field] }]
        } else if (
            path === 'compile' ||
            path === 'preview' ||
            path === 'orders/preview'
        ) {
            if (path === 'orders/preview') {
                const params = new URL(req.url()).searchParams
                expect(params.get('release')).toEqual('1')
                expect(params.get('outputId')).toBeTruthy()
            }
            const sample = path.endsWith('preview')
            data = {
                fields: [field],
                beforeFields: sample ? [field] : [],
                rows: sample ? [['120']] : [],
                beforeRows: sample ? [['120'], ['345'], [null], ['NULL']] : [],
                issues: [],
                sql: 'SELECT "amount" FROM "orders" WHERE "amount" = ?',
                hits: 1,
                truncated: false,
                readAt: now,
            }
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/pipeline/flows')
}
test('旧管道链接进入独立画布，加载失败可重试', async ({ page }) => {
    await workspace(page)
    await page.route(
        '**/api/pipeline/flow/orders/detail',
        (route) =>
            route.fulfill({ status: 500, json: { code: 500, msg: 'error' } }),
        { times: 1 }
    )
    await page.goto('/pipeline/flows?flowId=orders')
    await expect(page).toHaveURL('/pipeline/flows/design/orders')
    await expect(page.getByText('管道读取失败')).toBeVisible()
    await page.getByRole('button', { name: '重新加载' }).click()
    await expect(page.locator('.ont-step')).toHaveCount(2)
})

test('没有来源查看权限时仅显示规则，阻止加载来源及执行', async ({ page }) => {
    let calls = 0
    page.context().on('request', (req) => {
        if (
            req.url().includes('/api/dataconnection/') ||
            req.url().endsWith('/compile')
        )
            calls++
    })
    await workspace(page, false, true)
    page = await openDesignerTab(page, '打开画布')
    await page.locator('.ont-step[data-kind="SOURCE"] button').click()
    await expect(page.getByText(/缺少来源查看权限/)).toBeVisible()
    await expect(
        page.getByRole('button', { name: /检查管道|运行预览|部署|查看结构/ })
    ).toHaveCount(0)
    await expect(page.getByRole('tablist', { name: '预览视图' })).toHaveCount(0)
    expect(calls).toEqual(0)
})
test('Vue Flow 画布连接清洗节点，查看同次样例并保存和部署', async ({
    page,
}) => {
    await workspace(page)
    page = await openDesignerTab(page, '新建管道')
    const button = pipelineButton(page)
    const description = page.getByPlaceholder('添加管道说明')
    await expect(description).toBeInViewport()
    await description.fill('筛选指定金额的订单')
    await page.getByRole('textbox', { name: '管道名称' }).fill('订单清洗')
    await button('添加输入').click()
    await expect(description).toHaveCount(0)
    await page.getByRole('combobox', { name: '原始表' }).click()
    await page.getByRole('option', { name: /订单库/ }).click()
    await expect(page.locator('.ont-step')).toHaveCount(1)
    await button('变换').click()
    await page.getByRole('menuitem', { name: '过滤' }).click()
    await page.getByRole('combobox', { name: '处理字段' }).click()
    await page.getByRole('option', { name: /amount/ }).click()
    await page.getByRole('textbox', { name: '比较值' }).fill('120')

    await page.getByRole('tab', { name: '预览节点' }).click()
    await expect(page.getByRole('cell', { name: '120' })).toBeVisible()

    await page.getByText('处理前 4').click()
    await expect(page.getByRole('cell', { name: '345' })).toBeVisible()
    await expect(page.getByRole('cell', { name: '空值' })).toBeVisible()
    await expect(page.getByRole('cell', { name: 'NULL' })).toBeVisible()
    await page.getByRole('tab', { name: '查看结构' }).click()
    await page.getByText('查询语句', { exact: true }).click()
    await expect(page.getByText(/WHERE "amount" =/)).toBeVisible()
    await button('添加输出').click()
    await page.getByRole('textbox', { name: '数据集名称' }).fill('销售清单')
    await expect(page.locator('.ont-step')).toHaveCount(3)
    await expect(page.locator('.vue-flow__edge')).toHaveCount(2)
    await expect(button('部署')).toBeDisabled()
    const create = page.waitForRequest('**/api/pipeline/flow/create')
    await button('保存').click()
    expect((await create).postDataJSON().description).toBe('筛选指定金额的订单')
    await expect(page).toHaveURL('/pipeline/flows/design/orders')
    await button('部署').click()
    await expect(
        page.getByRole('dialog').getByText('部署检查通过')
    ).toBeVisible()
    await button('确认部署').click()
    await expect(page.getByText('销售清单 · v1')).toBeVisible()
    await button('历史').click()
    await expect(page.getByText('部署历史')).toBeVisible()
    await button('查看更改').click()
    await expect(
        page.getByRole('dialog').locator('.ont-flow-canvas')
    ).toHaveCount(2)
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.getByRole('tab', { name: '运行预览' }).click()
    await expect(page.getByRole('cell', { name: '120' })).toBeVisible()
    await expect(button('保存')).toHaveCount(0)
})

test('只读用户在窄屏画布中查看已有管道，不显示编辑和运行预览操作', async ({
    page,
}) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await workspace(page, true)
    await expect(page.getByRole('button', { name: '新建管道' })).toHaveCount(0)
    page = await openDesignerTab(page, '打开画布')
    await page.emulateMedia({ colorScheme: 'dark' })
    await expect(page.locator('.ont-step')).toHaveCount(2)
    expect(
        await page.evaluate(() => document.body.scrollWidth)
    ).toBeLessThanOrEqual(390)
    await expect(
        page.getByRole('button', { name: /运行预览|保存|部署|移除节点/ })
    ).toHaveCount(0)
    await expect(page.getByRole('tab', { name: '运行预览' })).toHaveCount(0)
    await page.getByRole('button', { name: '检查管道' }).click()
    await expect(page.getByRole('cell', { name: 'amount' })).toBeVisible()
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path:
                process.env.ONT_PREVIEW_DIR + '/pipeline-structure-mobile.png',
        })
})

test('节点字段加载失败可重试，重试成功后清除旧错误', async ({ page }) => {
    const button = await openGraph(page, [source])
    await page.context().route(
        '**/api/dataconnection/data-source/db/raw-tables/raw/fields',
        (route) =>
            route.fulfill({
                status: 500,
                json: { code: 500, msg: 'error' },
            }),
        { times: 1 }
    )
    await page.locator('.ont-step[data-kind="SOURCE"]').click()
    const sidebar = page.locator('.ont-workbench aside')
    await expect(sidebar.getByText(/暂时无法连接服务或数据源/)).toBeVisible()
    await button('重试').click()
    await expect(sidebar.getByRole('alert')).toHaveCount(0)
    await sidebar.getByText('默认使用已登记字段').click()
    await expect(page.getByRole('option', { name: /amount/ })).toBeVisible()
})

test('节点显示名称可编辑，默认展示原始表完整标识', async ({ page }) => {
    const button = await openGraph(page, [source])
    const node = page.locator('.ont-step[data-kind="SOURCE"]')
    const sidebar = page.locator('.ont-workbench aside')
    await expect(node.locator('b')).toHaveText('订单库 / public.orders')
    await expect(node.locator('button')).toHaveAttribute(
        'title',
        /订单库 \/ public\.orders/
    )
    await node.click()
    const tableSelect = sidebar
        .locator('.el-form-item')
        .filter({ has: page.getByRole('combobox', { name: '原始表' }) })
    const selectedTable = tableSelect.locator('.el-select__placeholder')
    await expect(selectedTable).toHaveText('订单库 / public.orders')
    await expect(tableSelect.locator('.el-select__caret')).toBeVisible()
    await expect(
        sidebar.getByRole('textbox', { name: '显示名称' })
    ).toHaveValue('')
    await sidebar.getByRole('textbox', { name: '显示名称' }).fill('订单主表')
    await expect(node.locator('b')).toHaveText('订单主表')
    await expect(selectedTable).toHaveText('订单库 / public.orders')
    await page.getByRole('combobox', { name: '原始表' }).click()
    await page.getByRole('option', { name: /订单库/ }).click()
    await expect(
        sidebar.getByRole('textbox', { name: '显示名称' })
    ).toHaveValue('订单主表')
    await expect(node.locator('b')).toHaveText('订单主表')
    await expect(selectedTable).toHaveText('订单库 / public.orders')
    const req = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    const body = (await req).postDataJSON()
    expect(body.nodes[0].label).toBe('订单主表')
    expect(body.nodes[0].tableLabel).toBe('订单库 / public.orders')
})

test('添加数据在当前可视区域出现且不改变画布位置', async ({ page }) => {
    const button = await openGraph(page, [source])
    const canvas = page.locator('.ont-flow-canvas')
    const viewport = page.locator('.vue-flow__viewport')
    const bounds = await canvas.boundingBox()
    if (!bounds) throw new Error('未找到画布')
    const transform = () => viewport.evaluate((el) => el.style.transform)
    const before = await transform()
    await page.mouse.move(bounds.x + bounds.width - 120, bounds.y + 100)
    await page.mouse.down()
    await page.mouse.move(bounds.x + 200, bounds.y + 160, { steps: 10 })
    await page.mouse.up()
    await expect.poll(transform).not.toBe(before)
    const panned = await transform()
    await button('添加数据').click()
    const added = page.locator('.ont-step.active[data-kind="SOURCE"]')
    await expect(added).toBeVisible()
    expect(await transform()).toBe(panned)
    const nodeBox = await added.boundingBox()
    const canvasBox = await canvas.boundingBox()
    if (!nodeBox || !canvasBox) throw new Error('未找到新增节点')
    expect(nodeBox.x).toBeGreaterThanOrEqual(canvasBox.x)
    expect(nodeBox.x + nodeBox.width).toBeLessThanOrEqual(
        canvasBox.x + canvasBox.width
    )
    expect(nodeBox.y).toBeGreaterThanOrEqual(canvasBox.y)
    expect(nodeBox.y + nodeBox.height).toBeLessThanOrEqual(
        canvasBox.y + canvasBox.height
    )
})

test('已有四个来源和输出时仍可继续添加关联表', async ({ page }) => {
    const button = await openGraph(page, [
        source,
        secondSource,
        thirdSource,
        fourthSource,
        output,
    ])
    const add = button('添加数据')
    await expect(add).toBeEnabled()
    await add.click()
    await expect(page.locator('.ont-step')).toHaveCount(6)
    await page.getByRole('combobox', { name: '原始表' }).click()
    await page.getByRole('option', { name: /订单库/ }).click()
    await expect(page.locator('.ont-step[data-kind="SOURCE"]')).toHaveCount(5)
})

test('结构校验能定位失效节点，再次校验清除旧错误', async ({ page }) => {
    await workspace(page)
    await page.context().route(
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
                        hits: 0,
                        sql: '',
                        readAt: now,
                        truncated: false,
                        issues: ['节点 n1 · 输入字段已失效，列 n10 不存在'],
                    },
                },
            }),
        { times: 1 }
    )
    page = await openDesignerTab(page, '打开画布')
    const validate = page.getByRole('button', { name: '检查管道' })
    await validate.click()
    const issue = page.getByText(/原始表 · 输入字段已失效，列 n10 不存在/)
    await expect(issue).toBeVisible()
    await expect(
        page.locator('.ont-step.active[data-kind="SOURCE"]')
    ).toHaveCount(1)
    await validate.click()
    await expect(issue).toHaveCount(0)
    await expect(page.getByRole('cell', { name: 'amount' })).toBeVisible()
})

test('窄屏新建管道默认显示详情，手动关闭后可重新打开', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await workspace(page)
    page = await openDesignerTab(page, '新建管道')
    const button = pipelineButton(page)
    const description = page.getByPlaceholder('添加管道说明')
    await expect(description).toBeInViewport({ ratio: 1 })
    await description.fill('订单筛选')
    await button('关闭侧栏').click()
    await expect(button('管道详情')).toHaveAttribute('aria-expanded', 'false')
    await button('管道详情').click()
    await expect(description).toHaveValue('订单筛选')
})

test('取消节点选择回到管道详情，手动关闭后不再自动展开详情', async ({
    page,
}) => {
    await workspace(page)
    page = await openDesignerTab(page, '新建管道')
    const button = pipelineButton(page)
    const description = page.getByPlaceholder('添加管道说明')
    const sidebar = page.locator('.ont-workbench aside')
    const source = page.locator('.ont-step[data-kind="SOURCE"]')
    const clearSelection = () =>
        page.locator('.ont-flow-canvas').click({ position: { x: 25, y: 25 } })
    await description.fill('保留未保存的说明')
    await button('添加输入').click()
    await expect(
        sidebar.getByRole('combobox', { name: '原始表' })
    ).toBeVisible()
    await clearSelection()
    await expect(description).toHaveValue('保留未保存的说明')
    await clearSelection()
    await expect(description).toBeVisible()
    await source.click()
    await button('关闭侧栏').click()
    await button('取消选择').click()
    await expect(sidebar).toHaveCount(0)
    await source.click()
    await expect(sidebar).toBeVisible()
    await clearSelection()
    await expect(sidebar).toHaveCount(0)
    await button('管道详情').click()
    await source.click()
    await button('取消选择').click()
    await expect(description).toHaveValue('保留未保存的说明')
})

test('手动移动、连线与移除节点，丢弃未保存需要确认', async ({ page }) => {
    await workspace(page)
    page = await openDesignerTab(page, '新建管道')
    const button = pipelineButton(page)
    await button('添加输入').click()
    await button('取消选择').click()
    await button('添加输出').dragTo(page.locator('.ont-flow-canvas'), {
        targetPosition: { x: 250, y: 220 },
    })
    const outputNode = page.locator('.ont-step[data-kind="OUTPUT"]')
    await expect(outputNode).toBeVisible()
    const bounds = await outputNode.boundingBox()
    if (!bounds) throw new Error('未找到输出节点')
    await page.mouse.move(
        bounds.x + bounds.width / 2,
        bounds.y + bounds.height / 2
    )
    await page.mouse.down()
    await page.mouse.move(
        bounds.x + bounds.width / 2 + 90,
        bounds.y + bounds.height / 2,
        { steps: 12 }
    )
    await page.mouse.up()
    await expect
        .poll(async () => (await outputNode.boundingBox())?.x)
        .toBeGreaterThan(bounds.x + 20)
    await page
        .locator('.ont-step[data-kind="SOURCE"] .vue-flow__handle')
        .dragTo(outputNode.locator('.vue-flow__handle'))
    await expect(page.locator('.vue-flow__edge')).toHaveCount(1)
    await button('移除节点').click()
    await expect(page.locator('.vue-flow__edge')).toHaveCount(0)
    await button('返回管道列表').click()
    await button('放弃并返回').click()
    await expect.poll(() => page.isClosed()).toBe(true)
})

test('有更新记录但无法确认修改人时不回填创建人', async ({ page }) => {
    await workspace(page)
    await page.context().route('**/api/pipeline/flow/list?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    items: [
                        {
                            ...flow,
                            audit: {
                                ...flow.audit,
                                updater: null,
                                updaterId: null,
                            },
                        },
                    ],
                    total: 1,
                },
            },
        })
    )
    await page.reload()
    const metadata = page.getByTitle('查看创建与更新信息')
    await expect(metadata).toHaveText('—')
    await metadata.click()
    await expect(page.getByText('管道创建者')).toBeVisible()
})

test('区分管道创建、最近修改和历史部署人员', async ({ page }) => {
    await workspace(page)
    await page.getByRole('button', { name: '管道修改者' }).click()
    await expect(page.getByText('管道创建者')).toBeVisible()
    page = await openDesignerTab(page, '打开画布')
    await page.getByRole('button', { name: '管道详情' }).click()
    const details = page.locator('.ont-workbench aside')
    await expect(details.getByText('管道创建者')).toBeVisible()
    await expect(details.getByText('管道修改者')).toBeVisible()
    await expect(details.getByText(/2026年12月16日.*20:34:56/)).toBeVisible()
    await page.getByRole('button', { name: '历史', exact: true }).click()
    await expect(details.getByText(/部署人.*历史部署者/)).toBeVisible()
    await expect(details.getByText('管道修改者')).toHaveCount(0)
})

test('历史视图的检查记录为只读', async ({ page }) => {
    await workspace(page)
    const item = {
        id: 'issue',
        runId: 'run-1',
        audit: { creator: '检查执行者', createTime: now },
        nodeId: 'n1',
        reason: '必填检查未通过',
        createdAt: now,
        release: 1,
    }
    await page
        .context()
        .route('**/api/pipeline/flow/orders/issues?*', (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: { items: [item], total: 1 },
                },
            })
        )
    page = await openDesignerTab(page, '打开画布')
    await page.getByRole('button', { name: '历史' }).click()
    await page.getByRole('button', { name: '检查记录' }).click()
    await expect(page.getByText('运行 run-1')).toBeVisible()
    await expect(page.getByText('执行人 检查执行者')).toBeVisible()
    await expect(page.getByRole('button', { name: /复验|处理/ })).toHaveCount(0)
})

test('右键查看输出时，切换历史不会丢失未保存的管道名称', async ({ page }) => {
    await workspace(page)
    page = await openDesignerTab(page, '打开画布')
    const button = pipelineButton(page)
    const input = page.getByRole('textbox', { name: '管道名称' })
    await input.fill('新名称')
    await button('历史').click()
    await expect(page.getByText('部署历史')).toBeVisible()
    const outputNode = page.locator('.ont-step[data-kind="OUTPUT"]')
    await outputNode.click({ button: 'right' })
    await expect(page.getByText('销售清单 · v1')).toBeVisible()
    await expect(button('打开')).toBeDisabled()
    await button('编辑').click()
    await expect(input).toHaveValue('新名称')
    await button('撤销').click()
    await outputNode.click({ button: 'right' })
    await expect(button('打开')).toBeEnabled()
})

test('全选、删除、撤销和重做均同步画布节点与边', async ({ page }) => {
    await workspace(page)
    page = await openDesignerTab(page, '打开画布')
    const button = pipelineButton(page)
    await button('全选').click()
    await button('移除节点').click()
    await expect(page.locator('.ont-step')).toHaveCount(0)
    await button('撤销').click()
    await expect(page.locator('.ont-step')).toHaveCount(2)
    await expect(page.locator('.vue-flow__edge')).toHaveCount(1)
    await button('重做').click()
    await expect(page.locator('.ont-step')).toHaveCount(0)
    await button('撤销').click()
    await button('自动布局').click()
    await expect(button('保存')).toBeEnabled()
})

test('部署检查失败时不生成输出，预览查询与列筛选只作用于当前节点', async ({
    page,
}) => {
    await workspace(page)
    await page
        .context()
        .route('**/api/pipeline/flow/orders/validate-deployment', (route) =>
            route.fulfill({ status: 422, json: { code: 422, msg: 'invalid' } })
        )
    page = await openDesignerTab(page, '打开画布')
    const button = pipelineButton(page)
    await button('部署').click()
    await expect(page.getByText(/规则校验失败/)).toBeVisible()
    await expect(button('确认部署')).toHaveCount(0)
    await page.locator('.ont-step[data-kind="SOURCE"] button').click()
    const request = page.waitForRequest('**/api/pipeline/flow/preview')
    await page.getByRole('tab', { name: '预览节点' }).click()
    expect((await request).postDataJSON().nodeId).toBe(source.id)
    await expect(page.getByRole('cell', { name: '120' })).toBeVisible()
    await page.getByRole('textbox', { name: '搜索列名' }).fill('noMatch')
    await expect(
        page.getByText('没有匹配的列').filter({ visible: true })
    ).toBeVisible()
    await button('取消选择').click()
    await expect(page.getByRole('cell', { name: '120' })).toHaveCount(0)
})
test('框选缩小范围后只移除当前选中的节点', async ({ page }) => {
    await workspace(page)
    page = await openDesignerTab(page, '打开画布')
    const button = pipelineButton(page)
    await button('框选').click()
    const source = page.locator('.ont-step[data-kind="SOURCE"]')
    const output = page.locator('.ont-step[data-kind="OUTPUT"]')
    async function box(final: typeof source) {
        const first = await source.boundingBox()
        const last = await final.boundingBox()
        if (!first || !last) throw Error('节点不可见')
        await page.mouse.move(first.x - 8, first.y - 12)
        await page.mouse.down()
        await page.mouse.move(
            last.x + last.width + 8,
            last.y + last.height + 12,
            { steps: 8 }
        )
        await page.mouse.up()
    }
    await expect(output).toBeVisible()
    await box(output)
    await expect(page.locator('.ont-step.active')).toHaveCount(2)
    await box(source)
    await expect(page.locator('.ont-step.active')).toHaveCount(1)
    await button('移除节点').click()
    await expect(output).toBeVisible()
    await expect(source).toHaveCount(0)
})

const secondSource = {
    ...source,
    id: 'n3',
    x: 20,
    y: 180,
    label: '销售库 / public.sales',
}
const thirdSource = {
    ...source,
    id: 'n4',
    x: 20,
    y: 340,
    label: '财务库 / public.ledger',
}
const fourthSource = {
    ...source,
    id: 'n5',
    x: 20,
    y: 500,
    label: '库存库 / public.stock',
}
async function openGraph(page: Page, nodes: object[]) {
    await workspace(page)
    await page.setViewportSize({ width: 1470, height: 880 })
    const inputFields = [
        { ...field, name: 'order_id', type: 'varchar' },
        field,
        { ...field, name: 'customer', type: 'varchar' },
        { ...field, name: 'created_at', type: 'date' },
    ]
    await page.route('**/api/pipeline/flow/compile', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    fields: inputFields,
                    rows: [],
                    beforeFields: [],
                    beforeRows: [],
                    sql: '',
                    truncated: false,
                    hits: 0,
                    readAt: now,
                    issues: [],
                },
            },
        })
    )
    let saved = { ...flow, nodes }
    await page.route('**/api/pipeline/flow/orders/detail', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: saved } })
    )
    await page.route('**/api/pipeline/flow/orders/update', (route) => {
        saved = { ...saved, ...route.request().postDataJSON() }
        return route.fulfill({ json: { code: 200, msg: '成功', data: saved } })
    })
    await page.goto('/pipeline/flows/design/orders')
    await expect(page.locator('.ont-step')).toHaveCount(nodes.length)
    return pipelineButton(page)
}
function selectField(page: Page) {
    return async (field: string, value: string | RegExp) => {
        await page
            .locator('.el-select')
            .filter({
                has: page.getByRole('combobox', { name: field, exact: true }),
            })
            .click()
        const list = await page
            .getByRole('combobox', { name: field, exact: true })
            .getAttribute('aria-controls')
        await page
            .locator('#' + list)
            .getByRole('option', { name: value })
            .click()
    }
}

test('操作菜单跟随选中节点和缩放，输出节点不显示下游操作', async ({ page }) => {
    const button = await openGraph(page, [source])
    const node = page.locator('.ont-step[data-kind="SOURCE"]')
    const menu = page.getByRole('toolbar', { name: '节点操作' })
    await node.click()
    await expect(menu.getByRole('button')).toHaveText([
        '转换',
        'Use LLM',
        '关联',
        '合并',
        '拆分',
        '输出',
    ])
    const popover = page.locator('.el-popover').filter({ has: menu })
    const arrow = popover.locator('.el-popper__arrow')
    // 缩放和适应画布后，浮层与节点各自取整，允许一个像素的误差。
    const expectAnchored = () =>
        expect
            .poll(async () => {
                const box = await node.boundingBox()
                const toolbar = await popover.boundingBox()
                if (!box || !toolbar) return Infinity
                return Math.max(
                    Math.abs(toolbar.x - box.x - box.width - 10),
                    Math.abs(
                        toolbar.y + toolbar.height / 2 - box.y - box.height / 2
                    )
                )
            })
            .toBeLessThanOrEqual(1)
    await expectAnchored()
    const gap = await button('执行转换').evaluate((el) => {
        const icon = el.querySelector('.el-icon')!
        return (
            icon.nextElementSibling!.getBoundingClientRect().left -
            icon.getBoundingClientRect().right
        )
    })
    expect(gap).toBeGreaterThanOrEqual(6)
    await button('缩小画布').click()
    await expectAnchored()
    const before = await node.boundingBox()
    if (!before) throw new Error('未找到选中节点')
    await page.mouse.move(before.x + 40, before.y + 18)
    await page.mouse.down()
    await page.mouse.move(before.x - 30, before.y + 60, { steps: 8 })
    await page.mouse.up()
    await expect
        .poll(async () => (await node.boundingBox())?.x)
        .toBeLessThan(before.x - 50)
    await expectAnchored()
    await button('执行输出').click()
    await expect(menu).toHaveCount(0)
    await expect(page.locator('.vue-flow__edge')).toHaveCount(1)
    await node.click()
    await expect(popover).toHaveAttribute('data-popper-placement', 'right')
    await expect(arrow).toBeVisible()
    await expect(popover).toHaveCSS('opacity', '1')
    await expectAnchored()
    const output = page.locator('.ont-step[data-kind="OUTPUT"]')
    // 取下游节点左侧的重叠区域，确认菜单覆盖在节点上方并可点击。
    const target = await output.boundingBox()
    if (!target) throw new Error('未找到下游节点')
    await expect
        .poll(() =>
            menu.evaluate(
                (el, box) =>
                    el.contains(
                        document.elementFromPoint(
                            box.x + 8,
                            box.y + box.height / 2
                        )
                    ),
                target
            )
        )
        .toBe(true)
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/pipeline-node-actions.png',
        })
    await button('执行转换').click()
    await expect(button('取消')).toBeVisible()
})

test('没有模型使用权限时仍可编辑普通转换，菜单隐藏 Use LLM', async ({
    page,
}) => {
    const button = await openGraph(page, [source])
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [
                    'pipeline:flow:read',
                    'pipeline:flow:update',
                    'dataconnection:data-source:read',
                ],
            },
        })
    )
    await page.reload()
    await page.locator('.ont-step').first().click()
    await expect(button('执行转换')).toBeVisible()
    await expect(button('执行Use LLM')).toHaveCount(0)
})

test('Use LLM 选择模型和输入，切换页签不外发，手动试跑后保存回显', async ({
    page,
}) => {
    const button = await openGraph(page, [source])
    await page.route('**/api/system/llm-provider/models', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [
                    { id: 'p', version: 2, name: '测试服务', models: ['demo'] },
                ],
            },
        })
    )
    const previews: unknown[] = []
    await page.route('**/api/pipeline/flow/preview', (route) => {
        previews.push(route.request().postDataJSON())
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    fields: [
                        field,
                        { ...field, name: 'summary', type: 'varchar' },
                    ],
                    rows: [['30', '订单摘要']],
                    beforeFields: [],
                    beforeRows: [],
                    sql: '',
                    truncated: false,
                    hits: 0,
                    readAt: now,
                    issues: [],
                },
            },
        })
    })
    await page.locator('.ont-step').first().click()
    await button('执行Use LLM').click()
    const choose = selectField(page)
    await choose('模型', /测试服务/)
    await choose('输入字段', /customer/)
    await page.keyboard.press('Escape')
    await choose('提示词模板', '摘要')
    await page.getByRole('textbox', { name: '结果列名' }).fill('summary')
    await page.getByRole('tab', { name: '查看结构' }).click()
    await expect(
        page.getByRole('cell', { name: 'amount', exact: true })
    ).toBeVisible()
    await page.getByRole('tab', { name: '预览节点' }).click()
    await expect(page.getByText(/最多试跑 3 行/)).toBeVisible()
    expect(previews).toHaveLength(0)
    await button('运行预览').click()
    await expect(page.getByRole('cell', { name: '订单摘要' })).toBeVisible()
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/llm-board.png',
        })
    await button('应用').click()
    const llm = page.locator('.ont-step[data-kind="USE_LLM"]')
    await expect(llm).toBeVisible()
    await expect(
        page.getByRole('toolbar', { name: '节点操作' }).getByRole('button')
    ).toHaveCount(1)
    await button('执行输出').click()
    const request = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    const node = (await request).postDataJSON().nodes[1]
    expect(node).toMatchObject({
        kind: 'USE_LLM',
        inputs: [source.id],
        fields: ['customer'],
        target: 'summary',
        llm: {
            model: 'demo',
            providerId: 'p',
            version: 2,
            prompt: expect.stringContaining('概括'),
        },
    })
    expect(previews).toHaveLength(1)
    await expect(button('已保存')).toBeDisabled()
    await page.reload()
    await llm.click()
    await button('编辑Use LLM').click()
    await expect(page.getByRole('textbox', { name: '提示词' })).toHaveValue(
        node.llm.prompt
    )
    await expect(page.getByRole('textbox', { name: '结果列名' })).toHaveValue(
        'summary'
    )
    await page.route('**/api/pipeline/flow/preview', (route) =>
        route.fulfill({ status: 502, json: { msg: '不应显示远端的原始信息' } })
    )
    await button('运行预览').click()
    await expect(page.getByText(/测试提供商连接/).first()).toBeVisible()
    await expect(page.getByText(/不应显示远端/)).toHaveCount(0)
})

async function providerWorkspace(page: Page) {
    await configurationWorkspace(page)
    await page.setViewportSize({ width: 1470, height: 880 })
    await page.route('**/api/dataconnection/raw-table/**', () => {
        throw new Error('注册服务商不能读取原始表')
    })
    return pipelineButton(page)
}

const modelPreset = {
    id: 'example',
    name: '示例模型服务',
    endpoint: 'https://api.example.com/v1/chat/completions',
    models: ['demo'],
}

test('自定义 LLM 服务商可无密钥访问 Ollama，支持选择和手填模型', async ({
    page,
}) => {
    const button = await providerWorkspace(page)
    const endpoint = 'http://localhost:11434'
    let saved = false
    await page.route('**/api/system/llm-provider/**', (route) => {
        const request = route.request()
        const path = request.url().split('/').pop()
        let data: unknown = []
        if (path === 'presets') data = [modelPreset]
        if (path === 'discover') {
            expect(request.postDataJSON()).toEqual({
                endpoint,
                version: 0,
                clearApiKey: false,
            })
            data = ['qwen3:8b', 'llama3.2']
        } else if (path === 'create') {
            expect(request.postDataJSON()).toEqual({
                name: '本地 Ollama',
                endpoint,
                version: 0,
                clearApiKey: false,
                enabled: true,
                models: ['qwen3:8b', 'custom:latest'],
            })
            saved = true
        }
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/llm-providers')
    await button('注册提供商').click()
    await page.getByText('自定义服务商', { exact: true }).click()
    await page.getByRole('textbox', { name: '提供商名称' }).fill('本地 Ollama')
    await page.getByRole('textbox', { name: '服务地址' }).fill(endpoint)
    await button('获取模型').click()
    await expect(page.getByText(/已获取 2 个模型/)).toBeVisible()
    await selectField(page)('模型', 'qwen3:8b')
    const model = page.getByRole('combobox', { name: '模型', exact: true })
    await model.fill('custom:latest')
    await page.getByRole('option', { name: 'custom:latest' }).click()
    await page.keyboard.press('Escape')
    await expect(page.getByText('允许外发的原始表')).toHaveCount(0)
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/llm-custom.png',
            animations: 'disabled',
        })
    await button('注册').click()
    await expect(page.getByRole('dialog')).toHaveCount(0)
    expect(saved).toBe(true)
})

test('LLM 更换服务地址须重新填写或清除密钥，目录失败仍可手填', async ({
    page,
}) => {
    const button = await providerWorkspace(page)
    let submitted = false
    const row = {
        id: 'existing',
        name: '自定义服务',
        endpoint: 'https://old.example.com/v1/chat/completions',
        version: 3,
        enabled: true,
        keyConfigured: true,
        models: ['demo'],
    }
    await page.route('**/api/system/llm-provider/**', (route) => {
        const req = route.request()
        const action = req.url().split('/').pop()
        if (action === 'discover')
            return route.fulfill({ status: 502, json: { msg: 'failed' } })
        if (action === 'update') {
            expect(req.postDataJSON()).toMatchObject({
                clearApiKey: true,
                endpoint: 'http://localhost:11434',
                version: 3,
            })
            expect(req.postDataJSON()).not.toHaveProperty('apiKey')
            submitted = true
        }
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: action === 'list' ? [row] : [modelPreset],
            },
        })
    })
    await page.goto('/system/llm-providers')
    await button('编辑').click()
    await page
        .getByRole('textbox', { name: '服务地址' })
        .fill('http://localhost:11434')
    await expect(button('获取模型')).toBeDisabled()
    await expect(button('保存')).toBeDisabled()
    await page.getByText('清除已保存的密钥').click()
    await button('获取模型').click()
    await expect(page.getByText(/未能获取模型/)).toBeVisible()
    await button('保存').click()
    await expect(page.getByRole('dialog')).toHaveCount(0)
    expect(submitted).toBe(true)
})

test('LLM 提供商注册、测试、停用和删除', async ({ page }) => {
    const button = await providerWorkspace(page)
    let rows: object[] = []
    await page.route('**/api/system/llm-provider/**', (route) => {
        const request = route.request()
        const path = request.url().split('/').pop()
        let data: unknown
        if (path === 'presets') data = [modelPreset]
        else if (path === 'list') data = rows
        else if (path === 'create' || path === 'update') {
            const body = request.postDataJSON()
            expect(body).toEqual({
                name: '测试服务',
                models: ['demo'],
                endpoint: modelPreset.endpoint,
                preset: 'example',
                clearApiKey: false,
                ...(path === 'create' ? { apiKey: 'fixture-key' } : {}),
                enabled: path === 'create',
                version: 0,
            })
            data = {
                ...body,
                apiKey: undefined,
                keyConfigured: true,
                id: 'p',
                version: path === 'create' ? 0 : 1,
                audit: { ...flow.audit, updater: '系统管理员' },
            }
            rows = [data as object]
        } else if (path === 'delete') {
            expect(request.postDataJSON()).toEqual({ version: 1 })
            rows = []
        } else expect(path).toBe('test')
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/llm-providers')
    await button('注册提供商').click()
    await selectField(page)('服务商', '示例模型服务')
    await page.getByRole('textbox', { name: '提供商名称' }).fill('测试服务')
    await page.getByLabel('API Key', { exact: true }).fill('fixture-key')
    await selectField(page)('模型', 'demo')
    await page.keyboard.press('Escape')
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/llm-preset.png',
            animations: 'disabled',
        })
    await button('注册').click()
    await expect(page.getByText('测试服务', { exact: true })).toBeVisible()
    await expect(
        page.getByRole('cell', { name: '启用', exact: true })
    ).toBeVisible()
    await expect(page.getByRole('dialog')).toHaveCount(0)
    if (process.env.ONT_PREVIEW_DIR) {
        await expect(page.getByText('已保存提供商')).toBeHidden()
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/llm-providers.png',
        })
    }
    await button('测试连接').click()
    await expect(page.getByText('demo 连接成功')).toBeVisible()
    await expect(button('删除')).toBeDisabled()
    await button('编辑').click()
    await expect(page.getByLabel('API Key', { exact: true })).toHaveValue('')
    await expect(page.getByText('清除已保存的密钥')).toBeVisible()
    await page.locator('.el-dialog .el-switch__core').click()
    await button('保存').click()
    await expect(button('删除')).toBeEnabled()
    await expect(
        page.getByRole('cell', { name: '停用', exact: true })
    ).toBeVisible()
    await button('删除').click()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '删除', exact: true })
        .click()
    await expect(page.getByText('尚未注册 LLM 提供商')).toBeVisible()
})

test('输出字段默认跟随上游，可删改、添加、预览、保存回显和恢复', async ({
    page,
}) => {
    const button = await openGraph(page, [source, output])
    const node = page.locator('.ont-step[data-kind="OUTPUT"]')
    const list = page.getByRole('region', { name: '输出字段' })
    const name = (index: number) =>
        list.getByRole('textbox', { name: '输出名称 ' + index, exact: true })
    const compile = page.waitForRequest('**/api/pipeline/flow/compile')
    await node.click()
    expect((await compile).postDataJSON().nodeId).toBe(source.id)
    await expect(name(4)).toHaveValue('created_at')
    await expect(list.locator('.ont-field-type-icon')).toHaveCount(4)
    await expect(
        list.locator('.ont-field-type-icon[title="varchar"]')
    ).toHaveCount(2)
    await expect(
        list.locator('.ont-field-type-icon[title="bigint"]')
    ).toHaveCount(1)
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/pipeline-output-fields.png',
        })
    await expect(button('已保存')).toBeDisabled()
    await button('删除输出字段 3').click()
    await name(2).fill('ORDER_ID')
    await expect(page.getByText(/输出名称重复/)).toBeVisible()
    await name(2).fill('total')
    await button('添加字段').click()
    await expect(name(4)).toHaveValue('customer')
    await selectField(page)('上游字段 4', /amount/)
    await name(4).fill('raw_amount')
    const mapping = [
        { from: 'order_id', to: 'order_id' },
        { from: 'amount', to: 'total' },
        { from: 'created_at', to: 'created_at' },
        { from: 'amount', to: 'raw_amount' },
    ]
    const request = page.waitForRequest('**/api/pipeline/flow/preview')
    await button('运行预览').click()
    expect((await request).postDataJSON().nodes[1].mapping).toEqual(mapping)
    await expect(button('刷新样例')).toBeEnabled()
    const save = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    expect((await save).postDataJSON().nodes[1].mapping).toEqual(mapping)
    await expect(button('已保存')).toBeDisabled()
    await page.reload()
    await node.click()
    await expect(name(2)).toHaveValue('total')
    await expect(name(4)).toHaveValue('raw_amount')
    await button('恢复全部').click()
    await expect(name(2)).toHaveValue('amount')
    await expect(name(3)).toHaveValue('customer')
    await button('添加字段').click()
    await expect(name(5)).toHaveValue('')
    await selectField(page)('上游字段 5', /customer/)
    await name(5).fill('buyer')
    await expect(list.getByText(/上游字段已失效/)).toHaveCount(0)
})

test('关联面板交换左右输入并配置投影，取消不写图，应用后可撤销', async ({
    page,
}) => {
    const button = await openGraph(page, [source, secondSource])
    await page.locator('.ont-step').first().click()
    await button('执行关联').click()
    await button('取消').click()
    await expect(button('已保存')).toBeDisabled()
    await button('执行关联').click()
    const choose = selectField(page)
    await choose('右表输入', /销售库/)
    await choose('关联方式', '全外关联')
    await choose('左表字段 1', /order_id/)
    await choose('右表字段 1', /order_id/)
    await button('添加条件').click()
    await choose('左表字段 2', /customer/)
    await choose('右表字段 2', /customer/)
    const pairBoxes = await page
        .locator('.ont-pair')
        .first()
        .evaluate((row) =>
            Array.from(row.children, (el) => {
                const rect = el.getBoundingClientRect()
                return {
                    x: rect.x,
                    y: rect.y,
                    width: rect.width,
                    height: rect.height,
                }
            })
        )
    expect(pairBoxes).toHaveLength(4)
    const [leftBox, , rightBox, removeBox] = pairBoxes
    expect(
        Math.abs(
            removeBox.y +
                removeBox.height / 2 -
                (rightBox.y + rightBox.height / 2)
        )
    ).toBeLessThan(8)
    expect(removeBox.x).toBeGreaterThanOrEqual(rightBox.x + rightBox.width)
    expect(Math.abs(leftBox.y - rightBox.y)).toBeLessThan(2)
    await button('添加条件').click()
    await button('移除条件 3').click()
    await button('交换左右表').click()
    await page.getByText('高级选项').click()
    await page.getByRole('textbox', { name: '右表字段前缀' }).fill('orders_')
    await choose('右表输出列', /amount/)
    await page.keyboard.press('Escape')
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/pipeline-join-board.png',
        })
    await page.route('**/api/pipeline/flow/preview', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    fields: [
                        { ...field, name: 'order_id', type: 'varchar' },
                        field,
                        { ...field, name: 'customer', type: 'varchar' },
                        { ...field, name: 'created_at', type: 'date' },
                        { ...field, name: 'orders_amount' },
                    ],
                    rows: [
                        ['SO-3021', '120', '华南商贸', '2026-12-08', '120'],
                        ['SO-3022', '980', '明远科技', '2026-12-09', null],
                        ['SO-3023', '4330', '云海传媒', '2026-12-10', '4330'],
                    ],
                    beforeFields: [],
                    beforeRows: [],
                    sql: '',
                    truncated: false,
                    hits: 0,
                    readAt: now,
                    issues: [],
                },
            },
        })
    )
    await button('运行预览').click()
    await expect(page.getByRole('cell', { name: '980' })).toBeVisible()
    await button('应用').click()
    await expect(page.locator('.vue-flow__edge')).toHaveCount(2)
    await button('撤销').click()
    await expect(page.locator('.ont-step')).toHaveCount(2)
    await button('重做').click()
    const req = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    expect((await req).postDataJSON().nodes[2]).toMatchObject({
        kind: 'JOIN',
        inputs: ['n3', 'n1'],
        mapping: [
            { from: 'order_id', to: 'order_id' },
            { from: 'customer', to: 'customer' },
        ],
        rightFields: ['amount'],
        operator: 'FULL',
        target: 'orders_',
    })
})
test('清空关联右表字段前缀后保存为空，不再回退默认前缀', async ({ page }) => {
    const button = await openGraph(page, [source, secondSource])
    await page.locator('.ont-step').first().click()
    await button('执行关联').click()
    const choose = selectField(page)
    await choose('右表输入', /销售库/)
    await choose('左表字段 1', /order_id/)
    await choose('右表字段 1', /order_id/)
    await page.getByText('高级选项').click()
    const prefix = page.getByRole('textbox', { name: '右表字段前缀' })
    await expect(prefix).toHaveValue('r_')
    await prefix.fill('')
    await expect(prefix).toHaveValue('')
    await button('应用').click()
    const req = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    const join = (await req)
        .postDataJSON()
        .nodes.find((node: { kind: string }) => node.kind === 'JOIN')
    expect(join.target).toBe('')
})

test('合并配置复用输入结构，切换输出取消等待并清除样例', async ({ page }) => {
    const button = await openGraph(page, [source, secondSource])
    await button('全选').click()
    await button('执行合并').click()
    await button('输入 1 · 4 列').click()
    const requests = await holdPreviews(page)
    await page.getByRole('tab', { name: '查看结构' }).click()
    await expect(page.getByRole('cell', { name: 'amount' })).toBeVisible()
    await page.getByRole('tab', { name: '预览节点' }).click()
    await expect(button('正在读取样例…')).toBeDisabled()
    await expect.poll(() => requests.length).toBe(1)
    expect(requests[0].request().postDataJSON().nodeId).toBe(source.id)
    await requests[0].fallback()
    await expect(page.getByRole('cell', { name: '120' })).toBeVisible()
    await button('刷新样例').click()
    await expect.poll(() => requests.length).toBe(2)
    await button('输出').click()
    await requests[1].abort()
    await expect(button('运行预览')).toBeEnabled()
    await expect(page.getByRole('cell', { name: '120' })).toHaveCount(0)
    await expect(page.getByText('列对应关系')).toBeVisible()
})

test('多选合并三张表，错误结构阻止应用后可重试', async ({ page }) => {
    const button = await openGraph(page, [source, secondSource, thirdSource])
    await button('全选').click()
    await button('执行合并').click()
    await expect(page.getByText('输入 3 · 4 列')).toBeVisible()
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
                        sql: '',
                        truncated: false,
                        hits: 0,
                        readAt: now,
                        issues: ['第三个输入缺少 amount'],
                    },
                },
            }),
        { times: 1 }
    )
    await button('应用').click()
    await expect(page.getByText('第三个输入缺少 amount')).toBeVisible()
    await button('应用').click()
    await expect(page.locator('.vue-flow__edge')).toHaveCount(3)
    const req = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    expect((await req).postDataJSON().nodes[3]).toMatchObject({
        kind: 'UNION',
        inputs: ['n1', 'n3', 'n4'],
    })
})
test('拆分端口预览与新增输出保持分支，删除拆分后可撤销', async ({ page }) => {
    const split = {
        id: 'n5',
        inputs: ['n1'],
        kind: 'SPLIT',
        x: 280,
        y: 20,
        steps: [
            {
                kind: 'FILTER',
                expression: {
                    op: 'IS_NULL',
                    args: [{ op: 'COLUMN', value: 'amount' }],
                },
            },
        ],
    }
    const button = await openGraph(page, [
        source,
        split,
        { ...output, inputs: ['n5:true'], label: '订单金额缺失', x: 560 },
    ])
    const node = page.locator('.ont-step[data-kind="SPLIT"]')
    await expect(node.locator('.vue-flow__handle')).toHaveCount(3)
    await node.click()
    await page.getByText('False', { exact: true }).click()
    const req = page.waitForRequest('**/api/pipeline/flow/preview')
    await page.getByRole('tab', { name: '预览节点' }).click()
    expect((await req).postDataJSON().nodeId).toBe('n5:false')
    await button('添加输出').click()
    await page.getByRole('textbox', { name: '数据集名称' }).fill('有效金额订单')
    await expect(page.locator('.vue-flow__edge')).toHaveCount(3)
    await node.click()
    await button('移除节点').click()
    await expect(page.locator('.vue-flow__edge')).toHaveCount(0)
    await button('撤销').click()
    await expect(page.locator('.vue-flow__edge')).toHaveCount(3)
    const saved = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    expect((await saved).postDataJSON().nodes[3].inputs).toEqual(['n5:false'])
})
test('复制粘贴重建内部连线并保留独立节点标识', async ({ page }) => {
    const button = await openGraph(page, [source, output])
    await button('全选').click()
    await page.keyboard.press('Control+c')
    await page.keyboard.press('Control+v')
    await expect(page.locator('.ont-step')).toHaveCount(4)
    await expect(page.locator('.vue-flow__edge')).toHaveCount(2)
    const saved = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    const nodes = (await saved).postDataJSON().nodes
    expect(nodes[2].id).not.toEqual('n1')
    expect(nodes[3].inputs).toEqual([nodes[2].id])
})

test('多输出历史预览与右键打开数据集均按节点标识定位', async ({ page }) => {
    const button = await openGraph(page, [
        source,
        { ...output, label: '会计明细' },
        { ...output, label: '销售明细', id: 'n8', y: 140 },
    ])
    await page.route('**/api/dataset/definition/outputs?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [
                    {
                        id: 'accounts',
                        name: '会计明细',
                        currentVersion: 2,
                        outputId: 'n2',
                    },
                    {
                        id: 'sales',
                        name: '销售明细',
                        currentVersion: 3,
                        outputId: 'n8',
                    },
                ],
            },
        })
    )
    await page.route('**/api/pipeline/flow/orders/detail?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    ...flow,
                    nodes: [
                        source,
                        { ...output, label: '会计明细' },
                        { ...output, label: '销售明细', id: 'n8', y: 140 },
                    ],
                },
            },
        })
    )
    await button('历史').click()
    await expect(page.getByRole('tab', { name: '运行预览' })).toBeDisabled()
    await page.getByText('选择预览输出', { exact: true }).click()
    await page.getByRole('option', { name: /销售明细/ }).click()
    const request = page.waitForRequest('**/api/pipeline/flow/orders/preview?*')
    await page.getByRole('tab', { name: '预览节点' }).click()
    expect(new URL((await request).url()).searchParams.get('outputId')).toBe(
        'n8'
    )
    await page
        .locator('.ont-step[data-kind="OUTPUT"]')
        .last()
        .click({ button: 'right' })
    await expect(page.getByText('销售明细 · v3')).toBeVisible()
    await expect(page.getByText('会计明细 · v2')).toHaveCount(0)
})

test('复制含参数的转换与复用节点时，参数名和引用同步重映射', async ({
    page,
}) => {
    const transform = {
        id: 't',
        kind: 'TRANSFORM',
        inputs: ['n1'],
        x: 280,
        y: 20,
        parameters: [{ name: 'factor', value: '3', type: 'NUMBER' }],
        steps: [
            {
                kind: 'DERIVE',
                target: 'price',
                expression: {
                    op: 'MULTIPLY',
                    args: [
                        { op: 'COLUMN', value: 'amount' },
                        { op: 'PARAMETER', value: 'factor' },
                    ],
                },
            },
        ],
    }
    const reuse = {
        id: 'r',
        kind: 'TRANSFORM',
        inputs: ['n1'],
        x: 280,
        y: 140,
        steps: [
            { kind: 'REUSE', field: 't' },
            {
                kind: 'DERIVE',
                target: 'copy',
                expression: { op: 'REUSE', value: 't:price' },
            },
        ],
    }
    const button = await openGraph(page, [source, transform, reuse])
    await button('全选').click()
    const errors = await page.evaluateHandle(() => {
        const messages: string[] = []
        window.addEventListener('error', (event) =>
            messages.push(event.message)
        )
        return messages
    })
    await page.keyboard.press('Control+c')
    await page.keyboard.press('Control+v')
    await expect(page.locator('.ont-step')).toHaveCount(6)
    await expect(page.locator('.vue-flow__edge-interaction')).toHaveCount(4)
    const saved = page.waitForRequest('**/api/pipeline/flow/orders/update')
    await button('保存').click()
    const nodes = (await saved).postDataJSON().nodes
    expect(nodes[4].parameters[0].name).toBe('factor_2')
    expect(nodes[4].steps[0].expression.args[1].value).toBe('factor_2')
    expect(nodes[5].steps[0].field).toBe(nodes[4].id)
    expect(nodes[5].steps[1].expression.value).toBe(nodes[4].id + ':price')
    expect(await errors.jsonValue()).toEqual([])
})

test('选中节点或连线按 Delete 删除，工具栏说明双击删除连线', async ({
    page,
}) => {
    await openGraph(page, [source, output])
    await expect(
        page.getByText('选中节点或连线按 Delete 删除 · 双击连线可删除')
    ).toBeVisible()
    const line = page.locator('.vue-flow__edge-interaction')
    await expect(line).toHaveCount(1)
    const middle = await line.evaluate((path) => {
        if (!(path instanceof SVGPathElement)) throw Error('未找到连线')
        const point = path
            .getPointAtLength(path.getTotalLength() / 2)
            .matrixTransform(path.getScreenCTM() ?? undefined)
        return { x: point.x, y: point.y }
    })
    await page.mouse.click(middle.x, middle.y)
    await expect(page.locator('.vue-flow__edge.selected')).toHaveCount(1)
    await page.keyboard.press('Delete')
    await expect(page.locator('.vue-flow__edge')).toHaveCount(0)
    const sourceNode = page.locator('.ont-step[data-kind="SOURCE"]')
    await sourceNode.click()
    await expect(sourceNode).toHaveClass(/active/)
    await page.keyboard.press('Delete')
    await expect(sourceNode).toHaveCount(0)
    await expect(page.locator('.ont-step[data-kind="OUTPUT"]')).toHaveCount(1)
})

test('双击断开指定连线后可以撤销并恢复原输入', async ({ page }) => {
    const button = await openGraph(page, [source, output])
    const line = page.locator('.vue-flow__edge-interaction')
    await expect(line).toHaveCount(1)
    const middle = await line.evaluate((path) => {
        if (!(path instanceof SVGPathElement)) throw Error('未找到连线')
        const point = path
            .getPointAtLength(path.getTotalLength() / 2)
            .matrixTransform(path.getScreenCTM() ?? undefined)
        return { x: point.x, y: point.y }
    })
    await page.mouse.dblclick(middle.x, middle.y)
    await expect(page.locator('.vue-flow__edge')).toHaveCount(0)
    await button('撤销').click()
    await expect(page.locator('.vue-flow__edge')).toHaveCount(1)
})

test('预览和刷新在请求期间显示加载动画，停止等待后恢复操作', async ({
    page,
}) => {
    const button = await openGraph(page, [source])
    const pending = await holdPreviews(page)
    await page.locator('.ont-step[data-kind="SOURCE"]').click()
    const loading = button('正在读取样例…')
    const spinning = () =>
        loading.evaluate((el) => {
            const animations = el.getAnimations({ subtree: true })
            return animations.some(
                (item) => item.effect?.getTiming().iterations === Infinity
            )
        })
    const panel = page.getByRole('tabpanel', { name: '预览节点' })
    await button('运行预览').click()
    await expect(loading).toBeDisabled()
    await expect.poll(spinning).toBe(true)
    await expect(panel).toHaveAttribute('aria-busy', 'true')
    await expect.poll(() => pending.length).toBe(1)
    await pending[0].fallback()
    await expect(panel.getByRole('cell', { name: '120' })).toBeVisible()
    await button('刷新样例').click()
    await expect.poll(spinning).toBe(true)
    await expect.poll(() => pending.length).toBe(2)
    await button('停止等待').click()
    await expect(panel).toHaveAttribute('aria-busy', 'false')
    await expect(button('刷新样例')).toBeEnabled()
    await pending[1].abort()
    await button('刷新样例').click()
    await expect.poll(() => pending.length).toBe(3)
    await button('取消选择').click()
    await expect(loading).toHaveCount(0)
    await pending[2].abort()
    await page.locator('.ont-step[data-kind="SOURCE"]').click()
    await expect(button('运行预览')).toBeEnabled()
})

test('选中原始表后可在预览区直接运行，失败后可原地重试', async ({ page }) => {
    const button = await openGraph(page, [source])
    const requests: string[] = []
    await page.route('**/api/pipeline/flow/preview', (route) => {
        requests.push(route.request().postDataJSON().nodeId)
        if (requests.length === 1)
            return route.fulfill({
                status: 422,
                json: { code: 422, msg: 'invalid' },
            })
        return route.fallback()
    })
    await page.locator('.ont-step[data-kind="SOURCE"]').click()
    const panel = page.getByRole('tabpanel', { name: '预览节点' })
    const run = panel.getByRole('button', { name: '运行预览' })
    await expect(run).toBeInViewport()
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(run).toBeInViewport({ ratio: 1 })
    expect(requests).toEqual([])
    await run.click()
    await expect(page.getByText(/规则校验失败/)).toBeVisible()
    await run.click()
    await expect(panel.getByRole('cell', { name: '120' })).toBeVisible()
    await expect(run).toHaveCount(0)
    await expect(button('刷新样例')).toHaveText('刷新样例')
    await button('取消选择').click()
    await expect(page.getByText('请选择节点或输出')).toBeVisible()
    await expect(button('运行预览')).toHaveCount(0)
    expect(requests).toEqual([source.id, source.id])
})

test('预览页签复用同次结果，拖动限高且选择节点不改变画布位置', async ({
    page,
}) => {
    await page.setViewportSize({ width: 1440, height: 900 })
    await workspace(page)
    const requests: string[] = []
    page.on('request', (req) => {
        const action = new URL(req.url()).pathname.match(
            /\/flow\/(preview|compile)$/
        )
        if (action) requests.push(action[1])
    })
    const button = pipelineButton(page)
    await page.goto('/pipeline/flows/design/orders')
    const sourceNode = page.locator('.ont-step[data-kind="SOURCE"]')
    const preview = page.locator('.ont-node-preview')
    const height = () => preview.evaluate((el) => el.clientHeight)
    const position = () =>
        sourceNode.evaluate((el) => {
            const { x, y, width } = el.getBoundingClientRect()
            return [x, y, width].map(Math.round)
        })
    await expect(sourceNode).toBeVisible()
    await expectFlowAttribution(page.locator('.ont-flow-canvas'))
    await expect(button('缩小画布')).toBeVisible()
    await expect(button('放大画布')).toBeVisible()
    await button('适应画布').click()
    const initial = await position()
    const start = await height()
    await sourceNode.click()
    const sample = page.getByRole('tab', { name: '预览节点' })
    const fields = page.getByRole('tab', { name: '查看结构' })
    await fields.click()
    await expect(page.getByRole('cell', { name: 'amount' })).toBeVisible()
    await sample.click()
    await expect(page.getByRole('cell', { name: '120' })).toBeVisible()
    expect(await position()).toEqual(initial)
    await expect(
        preview.locator('header').getByRole('textbox', { name: '搜索列名' })
    ).toBeVisible()
    await expect(preview.locator('.el-table--small:visible')).toBeVisible()
    await expect(
        preview.getByRole('radiogroup', { name: '结果视图' })
    ).toHaveCount(0)
    if (process.env.ONT_PREVIEW_DIR)
        await page.screenshot({
            path: process.env.ONT_PREVIEW_DIR + '/pipeline-node-preview.png',
        })
    await fields.click()
    await expect(page.getByRole('cell', { name: 'amount' })).toBeVisible()
    expect(await height()).toBe(start)
    await sample.click()
    await sample.click()
    await sourceNode.click()
    await expect(page.getByRole('cell', { name: '120' })).toBeVisible()
    expect(requests).toEqual(['compile', 'preview'])
    await button('刷新样例').click()
    await expect.poll(() => requests.length).toBe(3)
    const drag = async (delta: number) => {
        const rect = await preview.boundingBox()
        if (!rect) throw new Error('未找到预览区')
        const x = rect.x + rect.width / 2
        await page.mouse.move(x, rect.y)
        await page.mouse.down()
        await page.mouse.move(x, rect.y + delta, { steps: 6 })
        await page.mouse.up()
    }
    const space = await page
        .locator('.ont-split-view')
        .evaluate((el) => el.clientHeight)
    await drag(-space)
    const max = Math.min(space - 180, Math.floor(space * 0.65))
    await expect.poll(height).toBeCloseTo(max, 0)
    await fields.click()
    expect(await height()).toBeCloseTo(max, 0)
    await drag(space)
    await expect.poll(height).toBe(160)
    await drag(-50)
    await expect.poll(height).toBe(210)
    await button('收起预览').click()
    await expect.poll(height).toBe(40)
    await button('展开预览').click()
    await expect.poll(height).toBe(210)
    await button('取消选择').click()
    await expect(page.getByPlaceholder('添加管道说明')).toBeVisible()
    expect(await position()).toEqual(initial)
    expect(await height()).toBe(210)
    await page.setViewportSize({ width: 1050, height: 565 })
    await expect.poll(height).toBe(210)
    await page.setViewportSize({ width: 1050, height: 430 })
    await expect.poll(height).toBeLessThan(210)
    await page.setViewportSize({ width: 1440, height: 900 })
    await expect.poll(height).toBe(210)
    expect(requests).toEqual(['compile', 'preview', 'preview'])
})
