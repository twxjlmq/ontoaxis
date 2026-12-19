import { expect, test, type Page } from '@playwright/test'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const pageOf = (item: unknown) => ok({ items: [item], total: 1 })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
async function select(page: Page, label: string, option: string) {
    await page
        .getByRole('combobox', { name: label, exact: true })
        .press('Enter')
    await page
        .getByRole('listbox', { name: label, exact: true })
        .getByRole('option', { name: option, exact: true })
        .click()
}
const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
const action = {
    id: 'ship',
    typeName: '订单',
    version: 2,
    audit,
    definition: {
        code: 'shipOrder',
        name: '更新发货状态',
        typeId: 'order',
        status: 'ACTIVE',
        effect: 'EDIT',
        parameters: ['status'],
        required: ['status'],
        defaults: {},
        description: '',
        reviewer: '',
        conditionField: '',
        conditionValue: '',
        linkTypeId: '',
    },
}
const block = {
    name: 'action1',
    resourceId: 'ship',
    version: 2,
    kind: 'ACTION',
    model: '',
    prompt: '',
    bindings: {
        $objectId: 'orderId',
        $objectVersion: 'revision',
        status: 'state',
    },
}
const summary = {
    id: 'logic1',
    name: '订单发货',
    description: '',
    note: '',
    published: true,
    version: 1,
    release: 1,
    audit,
}
const inputs = ['orderId', 'revision', 'state']
const edit = {
    block: 'action1',
    actionId: 'ship',
    actionName: '更新发货状态',
    effect: 'EDIT',
    objectId: 'order-42',
    targetId: '',
    linkId: '',
    before: { status: '待发货' },
    after: { status: '已发货' },
}
const object = {
    id: 'order',
    name: '订单',
    code: 'order',
    status: 'ACTIVE',
    visibility: 'NORMAL',
    version: 1,
    publishedVersion: 1,
    description: '',
    icon: 'lucide:box',
    color: '',
    owner: '小林',
    audit,
}
const field = {
    name: '发货状态',
    code: 'status',
    description: '',
    type: 'STRING',
    source: 'ACTION',
    field: '',
    referenceTypeId: '',
    required: true,
    indexed: false,
    options: [],
    defaultValue: '',
    unit: '',
    precision: 0,
    scale: 0,
    display: 'TEXT',
}
async function workspace(page: Page) {
    await mockWorkspace(page)
    await page.setViewportSize({ width: 1536, height: 968 })
    const operations = ['update', 'execute'].map((name, sortOrder) => ({
        name,
        sortOrder,
        operationTypeId: name,
        operationCode: name,
        enabled: true,
        permissionCode: 'aip:logic:' + name,
    }))
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'aip',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: 'AIP',
                        enabled: true,
                        sortOrder: 0,
                        icon: 'lucide:bot',
                    },
                    {
                        id: 'logic',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: 'AIP Logic',
                        enabled: true,
                        sortOrder: 1,
                        icon: 'lucide:bot',
                        routePath: '/aip/logic',
                        accessPermissionCode: 'aip:logic:read',
                        operations,
                    },
                    {
                        id: 'evals',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: 'AIP Evals',
                        enabled: true,
                        sortOrder: 2,
                        icon: 'lucide:flask-conical',
                        routePath: '/aip/evals',
                        accessPermissionCode: 'aip:agent:read',
                        operations: [],
                    },
                ])
            )
        )
    )
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'aip:logic:read',
                'system:llm-provider:execute',
                'aip:agent:read',
                'object:action:read',
                'object:link:read',
                'object:action:execute',
                'object:type:read',
                'object:instance:read',
                ...operations.map((o) => o.permissionCode),
            ])
        )
    )
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(
            ok([
                {
                    id: 'llm',
                    name: '测试模型',
                    version: 2,
                    models: ['summary'],
                },
            ])
        )
    )
    await page.route('**/api/object/action/available?*', (r) =>
        r.fulfill(pageOf(action))
    )
    await page.route('**/api/object/action/ship/available?*', (r) =>
        r.fulfill(ok(action))
    )
    await page.route('**/api/object/instance/types?*', (r) =>
        r.fulfill(pageOf(object))
    )
    await page.route('**/api/object/instance/order/schema?*', (r) =>
        r.fulfill(
            ok({
                operations: [],
                editable: [],
                protectedType: false,
                searchable: [],
                masked: [],
                summary: object,
                release: 1,
                references: [],
                versions: [],
                definition: {
                    ...object,
                    identity: ['code'],
                    titleProperty: 'status',
                    datasetId: '',
                    deprecationReason: '',
                    deprecationDate: '',
                    replacementId: '',
                    pluralName: '订单',
                    revision: 0,
                    properties: [
                        field,
                        {
                            ...field,
                            display: 'HIDDEN',
                            name: '隐藏属性',
                            code: 'internal',
                        },
                    ],
                },
            })
        )
    )
    await page.route('**/api/aip/logic/list?*', (r) =>
        r.fulfill(pageOf(summary))
    )
    await page.route('**/api/aip/logic/logic1/detail?*', (r) => {
        const published =
            new URL(r.request().url()).searchParams.get('version') === '1'
        return r.fulfill(
            ok({
                summary,
                definition: {
                    name: summary.name,
                    description: '',
                    inputs,
                    blocks: published ? [block] : [],
                    output: published ? 'action1' : '',
                    outputType: 'STRING',
                },
            })
        )
    })
    const runs: unknown[] = [],
        commits: unknown[] = []
    await page.route('**/api/aip/logic/logic1/run', (r) => {
        const data = r.request().postDataJSON()
        runs.push(data)
        return r.fulfill(
            ok({
                requestId: data.requestId,
                steps: [
                    {
                        kind: 'ACTION',
                        name: 'action1',
                        value: '@1',
                        elapsedMs: 6,
                    },
                ],
                edits: [edit],
                value: '@1',
                commitToken: data.release ? 'one-time-token' : '',
            })
        )
    })
    await page.route('**/api/aip/logic/logic1/commit', (r) => {
        commits.push(r.request().postDataJSON())
        return r.fulfill(ok([edit]))
    })
    return { runs, commits }
}
async function fill(page: Page) {
    for (const [name, value] of Object.entries({
        orderId: 'order-42',
        revision: '2',
        state: '已发货',
    }))
        await page.getByLabel(name, { exact: true }).fill(value)
}
async function shot(page: Page, name: string) {
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
test('编排动作与后续对象读取，试跑展示拟议变更且不能提交', async ({ page }) => {
    const { runs, commits } = await workspace(page)
    await page.goto('/aip/logic')
    await button(page, '打开').click()
    await button(page, '应用动作').click()
    await button(page, '更新发货状态 · 订单 · V2').click()
    await expect(button(page, '试跑当前配置')).toBeDisabled()
    await select(page, '来源对象标识', 'orderId')
    await select(page, '来源对象版本', 'revision')
    await select(page, 'status', 'state')
    await button(page, '读取对象属性').click()
    await button(page, '订单 · V1').click()
    await select(page, '读取属性', '发货状态 · status')
    await expect(page.getByText(/隐藏属性/)).toHaveCount(0)
    await select(page, '对象标识', 'action1')
    await select(page, '输出类型', '本体编辑')
    await fill(page)
    await button(page, '试跑当前配置').click()
    await expect(page.getByRole('dialog')).toContainText('确认运行不会写入')
    await button(page, '确认运行').click()
    await expect(page.getByText('拟议变更 · 1')).toBeVisible()
    await expect(page.getByText('待发货')).toBeVisible()
    await expect(page.getByText(/核对并提交/)).toHaveCount(0)
    expect(runs[0]).toMatchObject({
        release: 0,
        definition: {
            blocks: [
                block,
                {
                    kind: 'OBJECT_READ',
                    resourceId: 'order',
                    version: 1,
                    prompt: 'status',
                    bindings: { $objectId: 'action1' },
                },
            ],
            outputType: 'EDITS',
        },
    })
    expect(runs[0]).not.toHaveProperty('prepareCommit')
    expect(commits).toHaveLength(0)
    await expect(page.getByText('查看 1 项变更的 JSON')).toBeVisible()
    await shot(page, 'logic-simulation')
})
test('发布版确认后才提交，取消和恢复历史运行均不能重放凭证', async ({
    page,
}) => {
    const { runs, commits } = await workspace(page)
    await page.goto('/aip/logic')
    await button(page, '运行发布版').click()
    await fill(page)
    await button(page, '运行发布版').click()
    await button(page, '确认运行').click()
    const review = button(page, '核对并提交 1 项变更')
    await review.click()
    await expect(page.getByRole('dialog')).toContainText('待发货')
    await button(page, '取消').click()
    expect(commits).toHaveLength(0)
    await review.click()
    await shot(page, 'logic-confirm-edits')
    await button(page, '确认写入本体').click()
    await expect(page.getByText('已提交本体编辑')).toBeVisible()
    expect(runs[0]).toMatchObject({ release: 1, prepareCommit: true })
    expect(commits).toEqual([
        {
            release: 1,
            requestId: (runs[0] as { requestId: string }).requestId,
            confirmed: true,
            commitToken: 'one-time-token',
        },
    ])
    await page.getByText(/最近运行/).click()
    await page.getByRole('button', { name: /第 1 次/ }).click()
    await expect(review).toHaveCount(0)
})
async function openSuite(page: Page) {
    await workspace(page)
    const root = '**/api/aip/evals/suites'
    const suite = {
        id: 'suite1',
        version: 1,
        audit,
        name: '发货回归',
        targetCount: 1,
        caseCount: 1,
        metricCount: 0,
        updatedAt: audit.createTime,
    }
    const definition = {
        name: suite.name,
        columns: inputs,
        targets: [
            {
                kind: 'LOGIC',
                resourceId: 'logic1',
                name: summary.name,
                release: 1,
                bindings: {
                    orderId: 'orderId',
                    revision: 'revision',
                    state: 'state',
                },
            },
        ],
        cases: [
            {
                name: '发货测试',
                values: { orderId: 'order-42', revision: '2', state: '已发货' },
            },
        ],
        metrics: [],
    }
    await page.route(root + '/list?*', (r) => r.fulfill(pageOf(suite)))
    await page.route(root + '/suite1', (r) =>
        r.fulfill(ok({ ...suite, definition }))
    )
    await page.route(root + '/suite1/runs?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    const saves: unknown[] = []
    await page.route(root + '/suite1/update', (r) => {
        const body = r.request().postDataJSON()
        saves.push(body)
        return r.fulfill(ok({ ...suite, ...body, version: 2 }))
    })
    await page.goto('/aip/evals')
    await button(page, '打开').click()
    return { saves, definition }
}
test('本体模拟按发布版动作步骤配置预期属性并回显', async ({ page }) => {
    const { saves } = await openSuite(page)
    await button(page, '配置场景').click()
    await page.getByText('本体模拟', { exact: true }).click()
    await select(page, '预期变更操作', '修改')
    await select(page, '预期动作步骤', 'action1')
    await expect(button(page, '应用场景')).toBeEnabled()
    await page.getByRole('button', { name: /添加属性/ }).click()
    await page.getByLabel('预期变更属性名').fill('status')
    await page.getByLabel('预期变更属性值').fill('已发货')
    await shot(page, 'eval-ontology')
    await button(page, '应用场景').click()
    await button(page, '保存').click()
    await button(page, '1 项变更').click()
    await expect(page.getByLabel('预期变更属性值')).toHaveValue('已发货')
    expect(saves[0]).toMatchObject({
        definition: {
            cases: [
                {
                    scenario: {
                        mode: 'ONTOLOGY',
                        setup: [],
                        inputs: {},
                        expected: [
                            {
                                operation: 'EDIT',
                                object: 'action1',
                                properties: { status: '已发货' },
                            },
                        ],
                    },
                },
            ],
        },
    })
})

test('四轮指标显示零分，指标失败下钻仅展示对应失败迭代', async ({ page }) => {
    const { definition } = await openSuite(page)
    const history = [4, 3, 2, 1].map((n) => ({
        id: 'history' + n,
        version: 1,
        audit,
        startedAt: '2026-12-19T10:00:0' + n + '+08:00',
        results: [1, 2].map((iteration) => {
            const failed = n === 1 && iteration === 1
            return {
                target: definition.targets[0],
                caseNumber: 1,
                iteration,
                elapsedMs: 12,
                modelCalls: 1,
                requestId: 'test' + n + iteration,
                status: failed ? 'FAILED' : 'PASSED',
                metrics: [
                    {
                        name: '状态判定',
                        status: failed ? 'FAILED' : 'PASSED',
                        score: n === 1 ? 0 : 1,
                    },
                ],
            }
        }),
    }))
    await page.route('**/api/aip/evals/suites/suite1/runs?*', (r) =>
        r.fulfill(ok({ items: history, total: 4 }))
    )
    await page.getByRole('tab', { name: '运行结果' }).click()
    await expect(page.getByText('状态判定')).toBeVisible()
    await page.getByText('指标面板', { exact: true }).click()
    const row = page.getByRole('button', { name: /状态判定.*history1.*50%/ })
    await expect(row).toContainText('平均得分 0')
    await expect(
        page.getByRole('button', { name: /状态判定.*history/ })
    ).toHaveCount(4)
    await shot(page, 'eval-metrics')
    await row.click()
    await expect(button(page, '调试')).toHaveCount(1)
    await expect(page.getByText('发货测试 · 第 1 次')).toBeVisible()
})

test('两步模型实验预览四组组合并比较四轮结果', async ({ page }) => {
    await workspace(page)
    const root = '**/api/aip/logic/logic1'
    const blocks = ['summary', 'classify'].map((name) => ({
        name,
        kind: 'LLM',
        model: 'summary',
        resourceId: 'llm',
        version: 2,
        prompt: '默认 ' + name,
        bindings: { input: 'input' },
    }))
    const suite = {
        name: '多步实验',
        version: 1,
        release: 1,
        audit,
        cases: [
            {
                name: '订单',
                inputs: { input: '订单查询' },
                block: '',
                expected: '订单',
                matchMode: 'EXACT',
            },
        ],
        runs: [],
    }
    await page.route('**/api/aip/evals/suites/list?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    await page.route(root + '/detail?*', (r) =>
        r.fulfill(
            ok({
                summary,
                definition: {
                    name: summary.name,
                    description: '',
                    blocks,
                    inputs: ['input'],
                    output: 'classify',
                    outputType: 'STRING',
                },
            })
        )
    )
    await page.route(root + '/evals', (r) => r.fulfill(ok(suite)))
    await page.route(root + '/evals/experiments', (r) =>
        r.fulfill(
            ok({
                ...suite,
                runs: [1, 2, 3, 4].map((n) => ({
                    id: 'test' + n,
                    release: 1,
                    version: 1,
                    audit,
                    startedAt: audit.createTime,
                    pricePerCall: 0.5,
                    experimentId: 'test',
                    variant: '组合 ' + n,
                    parameters: blocks.map((b) => ({
                        block: b.name,
                        providerId: b.resourceId,
                        providerVersion: b.version,
                        model: b.model,
                        modelNumber: 1,
                        promptNumber:
                            b.name === 'summary'
                                ? Math.ceil(n / 2)
                                : 1 + ((n - 1) % 2),
                    })),
                    results: [
                        {
                            caseNumber: 1,
                            iteration: 1,
                            elapsedMs: n * 10,
                            modelCalls: 2,
                            status: n === 1 ? 'FAILED' : 'PASSED',
                            answerMatched: n !== 1,
                            toolsMatched: true,
                            citationMatched: true,
                            steps: ['LLM', 'LLM'],
                            requestId: 'run' + n,
                        },
                    ],
                })),
            })
        )
    )
    await page.goto('/aip/evals')
    await page
        .getByRole('radiogroup', { name: '评估目标类型' })
        .getByText('AIP Logic', { exact: true })
        .click()
    await button(page, '打开评估集').click()
    await button(page, '运行配置').click()
    const dialog = page.getByRole('dialog', { name: '运行配置' })
    await dialog.getByText('组合测试模型与提示词').click()
    await dialog.getByLabel('实验名称').fill('发货问题回归')
    await button(page, '添加提示词').click()
    await dialog.getByRole('textbox', { name: /提示词 2/ }).fill('归纳订单')
    await button(page, '添加模型步骤').click()
    await button(page, '添加提示词').last().click()
    await dialog
        .getByRole('textbox', { name: /提示词 2/ })
        .last()
        .fill('分类订单')
    await dialog.getByText('预览全部组合').click()
    await expect(dialog).toContainText('4 组组合')
    await expect(dialog.locator('article').nth(1)).toContainText('默认 summary')
    await expect(dialog.locator('article').nth(1)).toContainText('分类订单')
    await shot(page, 'logic-grid')
    await button(page, '应用配置').click()
    await button(page, '运行实验').click()
    const request = page.waitForRequest('**/evals/experiments')
    await button(page, '确认发送并运行').click()
    expect((await request).postDataJSON()).toMatchObject({
        block: 'summary',
        prompts: ['默认 summary', '归纳订单'],
        layers: [{ block: 'classify', prompts: ['默认 classify', '分类订单'] }],
    })
    await expect(page.getByText('对照 3 · V1').first()).toBeVisible()
    await shot(page, 'logic-grid-results')
    await page.getByText('指标面板', { exact: true }).click()
    await select(page, '实验分组依据', 'summary · 模型')
    const models = page
        .getByText('模型 1 · summary · V2 · 4 次运行')
        .locator('..')
    await expect(models).toContainText('用例通过率 75%')
    await expect(models).toContainText('平均耗时 25 ms')
    await expect(models).toContainText('估算费用 4')
    await select(page, '实验分组依据', 'classify · 提示词')
    const prompts = page.getByText('提示词 1 · 2 次运行').locator('..')
    await expect(prompts).toContainText('用例通过率 50%')
    await expect(prompts).toContainText('平均耗时 20 ms')
    await expect(prompts).toContainText('模型调用 4')
    await shot(page, 'logic-grid-group')
    await page.getByRole('button', { name: /组合 3.*用例通过率/ }).click()
    await expect(page.getByText('测试用例 · 1')).toBeVisible()
    await expect(
        page
            .getByRole('navigation', { name: '查看运行' })
            .getByRole('button', { name: /组合 3/ })
    ).toHaveAttribute('aria-pressed', 'true')
})
