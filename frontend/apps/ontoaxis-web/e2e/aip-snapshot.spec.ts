import { expect, test, type Page } from '@playwright/test'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'
import { objectSamples } from './fixtures/eval-source'
const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const pageOf = (row: unknown) => ok({ items: [row], total: 1 })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
const summary = {
    id: 'snapshot',
    name: '准备工单',
    description: '',
    release: 1,
    version: 1,
    note: '',
    published: true,
    audit,
}
const definition = {
    name: summary.name,
    description: '',
    inputs: [],
    blocks: [],
    output: '',
    outputType: 'STRING',
}
async function workspace(page: Page) {
    await mockWorkspace(page)
    await page.setViewportSize({ width: 1536, height: 968 })
    const pages = ['evals', 'logic'].map((id, index) => {
        const code = index ? 'aip:logic:' : 'aip:agent:'
        return {
            id,
            parentId: 'aip',
            menuType: 'PAGE',
            name: index ? 'AIP Logic' : 'AIP Evals',
            enabled: true,
            sortOrder: index + 1,
            icon: 'lucide:bot',
            routePath: '/aip/' + id,
            accessPermissionCode: code + 'read',
            operations: ['update', 'execute'].map((name, sortOrder) => ({
                name,
                sortOrder,
                operationTypeId: name,
                operationCode: name,
                enabled: true,
                permissionCode: code + name,
            })),
        }
    })
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'aip',
                        parentId: null,
                        menuType: 'APPLICATION',
                        icon: 'lucide:bot',
                        enabled: true,
                        name: 'AIP',
                        sortOrder: 0,
                    },
                    ...pages,
                ])
            )
        )
    )
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                ...pages.flatMap((p) => [
                    p.accessPermissionCode,
                    ...p.operations.map((o) => o.permissionCode),
                ]),
                'system:llm-provider:execute',
                'logic:function:read',
                'logic:function:execute',
                'object:set:read',
                'object:type:read',
                'object:instance:read',
            ])
        )
    )
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(ok([]))
    )
    await page.route('**/api/aip/logic/list?*', (r) =>
        r.fulfill(pageOf(summary))
    )
}
test('助手用例绑定准备操作、重命名列和历史回显', async ({ page }) => {
    await workspace(page)
    const root = '**/api/aip/evals/suites'
    const row = {
        id: 'saved',
        name: '工单回归',
        version: 4,
        targetCount: 1,
        caseCount: 1,
        metricCount: 1,
        updatedAt: audit.createTime,
        audit,
    }
    const target = {
        kind: 'AGENT',
        resourceId: 'agent',
        release: 2,
        name: '工单助手',
        bindings: { question: 'question' },
    }
    const suite = {
        name: row.name,
        targets: [target],
        columns: ['input', 'question', 'expected'],
        cases: [
            {
                name: '测试',
                values: {
                    input: '工单一',
                    question: '工单一是否存在',
                    expected: '存在',
                },
            },
        ],
        metrics: [
            { name: '存在', matchMode: 'EXACT', expectedColumn: 'expected' },
        ],
    }
    const block = {
        kind: 'ACTION',
        name: 'createTicket',
        resourceId: 'create',
        version: 1,
        bindings: { number: 'number' },
        model: '',
        prompt: '',
    }
    await page.route('**/api/aip/logic/snapshot/detail?version=1', (r) =>
        r.fulfill(
            ok({
                summary,
                definition: {
                    ...definition,
                    inputs: ['number'],
                    blocks: [block],
                    output: block.name,
                    outputType: 'EDITS',
                },
            })
        )
    )
    await page.route(root + '/list?*', (r) => r.fulfill(pageOf(row)))
    await page.route(root + '/saved', (r) =>
        r.fulfill(ok({ id: row.id, definition: suite, audit, version: 4 }))
    )
    const saves: unknown[] = []
    await page.route(root + '/saved/update', (r) => {
        const data = r.request().postDataJSON()
        saves.push(data)
        return r.fulfill(ok({ ...data, id: row.id, version: 5, audit }))
    })
    await page.goto('/aip/evals')
    await button(page, row.name).click()
    await button(page, '配置场景').click()
    await page.getByText('本体模拟', { exact: true }).click()
    await expect(button(page, '应用场景')).toBeDisabled()
    await button(page, '＋ 添加准备函数').click()
    await button(page, '准备工单 · V1').click()
    await page.getByRole('combobox', { name: '准备参数 · number' }).click()
    await page.getByRole('option', { name: 'input', exact: true }).click()
    await button(page, '应用场景').click()
    await button(page, '编辑用例参数').click()
    await page.getByLabel('用例列 1').fill('ticket')
    await button(page, '确定').click()
    await button(page, '保存').click()
    await expect(page.getByText('V5', { exact: true })).toBeVisible()
    expect(saves[0]).toMatchObject({
        definition: {
            cases: [
                {
                    scenario: {
                        mode: 'ONTOLOGY',
                        setup: [],
                        inputs: {},
                        expected: [],
                        preparation: {
                            resourceId: summary.id,
                            release: 1,
                            bindings: { number: 'ticket' },
                        },
                    },
                },
            ],
        },
    })
    await button(page, '已配置准备').click()
    await expect(page.getByRole('dialog')).toContainText(
        '准备动作 · createTicket (@1)'
    )
    await expect(page.getByRole('dialog')).toContainText('ticket')
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('snapshot-preparation.png'),
            animations: 'disabled',
        })
    await button(page, '取消').click()
    await button(page, '运行评估集').click()
    await expect(page.getByRole('dialog')).toContainText('共享本次模拟快照')
    await button(page, '取消').click()
    await page.route(root + '/saved/runs?*', (r) =>
        r.fulfill(
            pageOf({
                id: 'history',
                version: 5,
                audit,
                startedAt: audit.createTime,
                results: [
                    {
                        target,
                        caseNumber: 1,
                        iteration: 1,
                        status: 'ERROR',
                        elapsedMs: 5,
                        modelCalls: 0,
                        metrics: [],
                        requestId: '',
                        preparationId: summary.id,
                        preparationRequestId: 'prepare-1',
                        errorCode: 'PREPARATION_FAILED',
                    },
                ],
            })
        )
    )
    await page.route('**/api/aip/logic/snapshot/runs/prepare-1/trace', (r) =>
        r.fulfill(
            ok({
                requestId: 'prepare-1',
                status: 'FAILED',
                release: 1,
                elapsedMs: 5,
                spans: [],
            })
        )
    )
    await page.getByRole('tab', { name: '运行结果' }).click()
    await button(page, '调试').click()
    await expect(
        page.getByRole('dialog').locator('.el-segmented')
    ).toContainText('准备函数')
    await expect(
        page.getByRole('dialog').locator('.el-segmented')
    ).not.toContainText('执行链路')
    await expect(page.getByRole('dialog')).toContainText('prepare-1')
})
test('AIP Logic 为函数的对象集合参数绑定版本并回显', async ({ page }) => {
    await workspace(page)
    const { set } = await objectSamples(page, 'work')
    const fn = {
        ...summary,
        id: 'count',
        name: '工单数量',
        owner: '小林',
        code: 'count',
        changed: false,
    }
    await page.route('**/api/logic/function/list?*', (r) =>
        r.fulfill(pageOf(fn))
    )
    await page.route('**/api/logic/function/count/detail?release=1', (r) =>
        r.fulfill(
            ok({
                summary: fn,
                definition: {
                    code: fn.code,
                    name: fn.name,
                    description: '',
                    inputs: [
                        {
                            type: 'OBJECT_SET',
                            typeId: set.typeId,
                            name: 'tickets',
                            description: '',
                        },
                    ],
                    blocks: [],
                    tests: [],
                    outputType: 'NUMBER',
                },
            })
        )
    )
    await page.route('**/api/aip/logic/snapshot/detail?*', (r) =>
        r.fulfill(ok({ summary, definition }))
    )
    const saves: unknown[] = []
    await page.route('**/api/aip/logic/snapshot/update', (r) => {
        const data = r.request().postDataJSON()
        saves.push(data)
        return r.fulfill(
            ok({
                summary: { ...summary, version: 2, published: false },
                definition: data.definition,
            })
        )
    })
    await page.goto('/aip/logic')
    await button(page, '打开').click()
    await button(page, '执行函数').click()
    await button(page, '工单数量 · V1').click()
    await expect(button(page, '试跑当前配置')).toBeDisabled()
    await page.getByRole('combobox', { name: '选择对象集合' }).click()
    await page.getByRole('option', { name: /未结工单/ }).click()
    await expect(button(page, '试跑当前配置')).toBeEnabled()
    await button(page, '试跑当前配置').click()
    await expect(page.getByRole('dialog')).toContainText(
        'tickets ← 未结工单 · V2'
    )
    await button(page, '取消').click()
    await button(page, '保存').click()
    await button(page, '保存修订').click()
    await expect(page.getByText('已保存 V2')).toBeVisible()
    expect(saves[0]).toMatchObject({
        definition: {
            blocks: [
                {
                    kind: 'FUNCTION',
                    bindings: {},
                    sets: { tickets: { id: set.id, version: 2 } },
                },
            ],
        },
    })
    await expect(page.getByText(/未结工单/).first()).toBeVisible()
})
