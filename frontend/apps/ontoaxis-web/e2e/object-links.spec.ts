import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
const now = '2026-12-18T08:00:00Z'
const audit = { creator: '张三', createTime: now }
const types = ['客户', '订单', '产品', '供应商']
const nodes = types.map((_, index) => ({
    id: 'obj' + index,
    typeId: 'type' + index,
    title: ['星辰科技', '订单 1002', '无线网卡', '仓储合作商'][index],
}))
const links = ['订单列表', '订购产品', '合作供应商'].map(
    (forwardName, index) => ({
        id: 'link' + index,
        version: 1,
        audit,
        sourceTypeName: types[index],
        targetTypeName: types[index + 1],
        definition: {
            code: 'relation' + index,
            forwardName,
            reverseName: ['下单客户', '所属订单', '供应产品'][index],
            description: '测试关联',
            sourceTypeId: 'type' + index,
            targetTypeId: 'type' + (index + 1),
            cardinality: 'ONE_TO_MANY',
            mode: 'FOREIGN_KEY',
            sourceField: 'name',
            targetField: 'owner',
            datasetId: '',
            revision: 0,
            attributes: {},
        },
    })
)
const field = {
    name: '名称',
    code: 'name',
    type: 'STRING',
    field: 'name',
    display: 'TEXT',
    source: 'DATASET',
    required: true,
    indexed: false,
    options: [],
    defaultValue: '',
    description: '',
    unit: '',
    precision: 0,
    scale: 0,
    referenceTypeId: '',
}
const summaries = types.map((name, i) => ({
    name,
    code: 'Obj' + i,
    status: 'ACTIVE',
    visibility: 'NORMAL',
    id: 'type' + i,
    icon: 'lucide:box',
    color: '#2463EB',
    description: '',
    owner: '张三',
    version: 1,
    publishedVersion: 1,
    audit,
}))
function definition(i: number) {
    return {
        ...summaries[i],
        identity: ['name'],
        titleProperty: 'name',
        pluralName: types[i],
        deprecationReason: '',
        deprecationDate: '',
        replacementId: '',
        datasetId: 'sample',
        revision: 1,
        properties: [
            field,
            { ...field, name: '客户编号', code: 'owner', field: 'owner' },
        ],
    }
}
const instances = nodes.map((n) => ({
    ...n,
    businessKey: n.title,
    properties: { name: n.title, owner: 'customer' },
    version: 1,
    runId: 'run1',
    release: 1,
    deletionCandidate: false,
    audit,
}))
async function workspace(page: Page, readOnly = false) {
    await configurationWorkspace(page, readOnly)
    const requests: string[] = []
    let ended = false
    const runs: unknown[] = []
    await page.route('**/api/object/**', async (route) => {
        const req = route.request(),
            url = new URL(req.url()),
            path = url.pathname.slice('/api/object/'.length)
        const reply = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        const list = (items: unknown[]) =>
            reply({ items, total: items.length, page: 1, pageSize: 20 })
        if (req.method() === 'POST') requests.push(path + ' ' + req.postData())
        const i = Number(path.match(/type(\d)/)?.[1] ?? 0)
        switch (path) {
            case 'instance/types':
            case 'type/list':
                return list(summaries)
            case 'type/type' + i + '/detail':
                return reply({
                    summary: summaries[i],
                    definition: definition(i),
                    references: [],
                    versions: [],
                    release: 1,
                })
            case 'instance/type' + i + '/query':
                return list([instances[i]])
            case 'instance/type' + i + '/obj' + i + '/detail':
                return reply({
                    instance: instances[i],
                    definition: definition(i),
                    datasetId: 'sample',
                    readId: 'reader',
                    revision: 1,
                    events: [],
                })
            case 'link/list': {
                const type = url.searchParams.get('objectTypeId')
                return list(
                    links.filter(
                        (l) =>
                            !type ||
                            [
                                l.definition.sourceTypeId,
                                l.definition.targetTypeId,
                            ].includes(type)
                    )
                )
            }
            case 'link/create':
                return reply({
                    ...links[0],
                    definition: req.postDataJSON().definition,
                })
            case 'link/link0/detail':
                return reply(links[0])
            case 'link/link0/runs':
                return list(runs)
            case 'link/link0/sync': {
                const body = req.postDataJSON()
                runs.unshift({
                    id: body.runId,
                    typeId: 'link0',
                    release: 1,
                    status: 'SUCCEEDED',
                    preview: body.preview,
                    created: 2,
                    ended: 0,
                    matched: 2,
                    startedAt: now,
                    finishedAt: now,
                    issues: [],
                    audit,
                })
                return reply(runs[0])
            }
            case 'link/instances':
                return list(
                    (url.searchParams.get('history') === 'true') === ended
                        ? [
                              {
                                  id: 'rel',
                                  typeId: 'link0',
                                  sourceId: 'obj0',
                                  targetId: 'obj1',
                                  sourceTypeId: 'type0',
                                  targetTypeId: 'type1',
                                  sourceTitle: nodes[0]?.title,
                                  targetTitle: nodes[1]?.title,
                                  forwardName: '订单列表',
                                  reverseName: '下单客户',
                                  version: 1,
                                  release: 1,
                                  runId: 'run',
                                  properties: { quantity: '10' },
                                  validFrom: now,
                                  validTo: ended ? now : null,
                                  audit,
                              },
                          ]
                        : []
                )
            case 'link/instances/rel/unlink':
                ended = true
                return reply(undefined)
            case 'graph/status':
            case 'graph/rebuild':
                return reply({
                    enabled: true,
                    status: 'READY',
                    pending: 0,
                    updatedAt: now,
                })
            case 'graph/paths':
                return reply({
                    plan: 'NEO4J',
                    total: 1,
                    paths: [{ nodes, edgeIds: ['first', 'second', 'third'] }],
                })
            default:
                throw new Error(path)
        }
    })
    return requests
}
test('新建外键关联、查看更改和保存', async ({ page }) => {
    const requests = await workspace(page)
    await page.goto('/object/links')
    await page.getByRole('button', { name: '新建关联类型' }).click()
    for (const name of ['客户', '订单']) {
        await page.getByRole('button', { name: '选择对象类型' }).first().click()
        await page
            .getByRole('dialog')
            .getByRole('row')
            .filter({ hasText: name })
            .getByRole('button', { name: '选择' })
            .click()
        await expect(page.getByRole('dialog')).toHaveCount(0)
    }
    await page.getByRole('button', { name: '下一步' }).click()
    await page.getByRole('combobox', { name: '目标对象类型字段' }).click()
    await page.getByRole('option', { name: /客户编号/ }).click()
    await page.getByRole('button', { name: '下一步' }).click()
    await page.getByPlaceholder('例如 customerOrders').fill('customerOrders')
    await page.getByPlaceholder('例如 购买的订单').fill('全部订单')
    await page.getByPlaceholder('例如 下单客户').fill('客户')
    await page.getByRole('button', { name: '查看更改' }).click()
    await page.getByRole('button', { name: '保存至本体' }).click()
    await expect(
        page.getByRole('heading', { name: 'customerOrders' })
    ).toBeVisible()
    expect(requests.at(-1)).toContain('"targetField":"owner"')
})
test('预览与执行分开、解除后保留历史', async ({ page }) => {
    const requests = await workspace(page)
    await page.goto('/object/links')
    await page.getByRole('button', { name: /订单列表.*下单客户/ }).click()
    await page.getByRole('tab', { name: '同步' }).click()
    await page.getByRole('button', { name: '预览匹配' }).click()
    await expect(page.getByText(/预览匹配 · V1/)).toBeVisible()
    await page.getByRole('button', { name: '同步关联' }).click()
    await expect(page.getByText(/上次预览匹配 2/)).toBeVisible()
    await page.getByRole('button', { name: '确认同步' }).click()
    await expect(page.getByText(/同步关联 · V1/)).toBeVisible()
    expect(requests).toHaveLength(2)
    await page.getByRole('tab', { name: '关联实例' }).click()
    await page.getByRole('button', { name: '详情' }).click()
    await page.getByRole('button', { name: '解除关联' }).click()
    await page.getByRole('button', { name: '确认解除' }).click()
    await expect(page.getByText('暂无当前关联')).toBeVisible()
    await page.getByText('历史', { exact: true }).click()
    await expect(page.getByText('订单 1002', { exact: true })).toBeVisible()
})
test('存在未结束的任务时仍可发起预览检查超时', async ({ page }) => {
    const requests = await workspace(page)
    await page.route(
        '**/api/object/link/link0/runs?*',
        (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: {
                        items: [
                            {
                                id: 'previous',
                                typeId: 'link0',
                                release: 1,
                                status: 'RUNNING',
                                preview: false,
                                matched: 0,
                                created: 0,
                                ended: 0,
                                issues: [],
                                startedAt: now,
                                audit,
                            },
                        ],
                        total: 1,
                        page: 1,
                        pageSize: 20,
                    },
                },
            }),
        { times: 1 }
    )
    await page.goto('/object/links')
    await page.getByRole('button', { name: /订单列表.*下单客户/ }).click()
    await page.getByRole('tab', { name: '同步' }).click()
    await expect(page.getByText(/存在运行中的任务/)).toBeVisible()
    await page.getByRole('button', { name: '预览匹配' }).click()
    await expect(page.getByText(/预览匹配 · V1/)).toBeVisible()
    expect(requests.at(-1)).toContain('"preview":true')
})
test('双向浏览、三跳路径及图中节点', async ({ page }) => {
    const requests = await workspace(page)
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: '星辰科技' }).click()
    await page.getByText('关联对象', { exact: true }).click()
    await page.getByRole('button', { name: '订单 1002' }).click()
    await page.getByText('关联对象', { exact: true }).click()
    await expect(page.getByText('下单客户', { exact: true })).toBeVisible()
    await page.getByRole('button', { name: /返回上一个对象/ }).click()
    await page.getByText('关系图', { exact: true }).click()
    await expect(page.locator('.ont-node')).toHaveCount(2)
    await page.getByText('三跳查询', { exact: true }).click()
    for (const [index, name] of [
        '订单列表',
        '订购产品',
        '合作供应商',
    ].entries()) {
        await page
            .getByRole('combobox', { name: '第' + (index + 1) + '跳' })
            .click()
        await page.getByRole('option', { name: new RegExp(name) }).click()
    }
    await page.getByRole('button', { name: '查询路径' }).click()
    await expect(page.getByText(/1 个关联终点/)).toBeVisible()
    await expect(page.locator('.ont-node')).toHaveCount(4)
    expect(requests.at(-1)).toContain('"reverse":[false,false,false]')
    await page.getByRole('button', { name: '全屏', exact: true }).click()
    await expect(page.getByRole('button', { name: '退出全屏' })).toBeVisible()
    await expect
        .poll(
            async () =>
                (await page.locator('.ont-node').first().boundingBox())
                    ?.width ?? 0
        )
        .toBeGreaterThan(135)
    await page
        .getByRole('button', { name: '仓储合作商', exact: true })
        .first()
        .click()
    await expect
        .poll(() => page.evaluate(() => !!document.fullscreenElement))
        .toBe(false)
})
test('只读角色与窄屏详情', async ({ page }) => {
    await workspace(page, true)
    await page.setViewportSize({ width: 390, height: 844 })
    await page.goto('/object/links')
    await expect(
        page.getByRole('button', { name: '新建关联类型' })
    ).toHaveCount(0)
    await page.getByRole('button', { name: /订单列表.*下单客户/ }).click()
    await expect(page.getByRole('button', { name: '编辑' })).toHaveCount(0)
    await page.getByRole('tab', { name: '同步' }).click()
    await expect(page.getByRole('button', { name: '预览匹配' })).toHaveCount(0)
})
test('重建投影需要显式确认', async ({ page }) => {
    const requests = await workspace(page)
    await page.goto('/object/links')
    await page.getByRole('button', { name: '图投影' }).click()
    await expect(page.getByText('已就绪')).toBeVisible()
    await page.getByRole('button', { name: '重建投影' }).click()
    expect(requests).toHaveLength(0)
    await page.getByRole('button', { name: '确认重建' }).click()
    await expect.poll(() => requests.at(-1)).toContain('graph/rebuild')
})
