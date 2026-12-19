import { objectSamples, chooseMapping } from './fixtures/eval-source'
import { test, expect, type Page } from './fixtures/browser'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (p: Page, name: string) =>
    p.getByRole('button', { name, exact: true })
const path = '/aip/logic'
const audit = { creator: '小林', createTime: '2026-12-19T02:00:00+08:00' }
const block = {
    name: 'answer',
    kind: 'LLM',
    prompt: '归纳客户需求',
    model: 'summary',
    resourceId: 'llm',
    version: 3,
    bindings: { query: 'query' },
}
const definition = {
    name: '客户反馈',
    description: '归纳问题',
    inputs: ['query'],
    blocks: [block],
    output: 'answer',
    outputType: 'STRING',
}
const summary = {
    id: 'logic1',
    name: definition.name,
    description: definition.description,
    version: 1,
    release: 1,
    published: true,
    note: '首个版本',
    audit,
}
async function shot(page: Page, name: string) {
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
async function workspace(page: Page, viewer = false) {
    await mockWorkspace(page)
    const ops = ['create', 'update', 'delete', 'publish', 'execute'].map(
        (name, sortOrder) => ({
            name,
            sortOrder,
            operationTypeId: name,
            operationCode: name,
            enabled: true,
            permissionCode: 'aip:logic:' + name,
        })
    )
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
                        sortOrder: 1,
                        icon: 'lucide:bot',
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
                    {
                        id: 'logic',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: 'AIP Logic',
                        enabled: true,
                        sortOrder: 1,
                        icon: 'lucide:bot',
                        routePath: path,
                        accessPermissionCode: 'aip:logic:read',
                        operations: ops,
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
                'aip:agent:execute',
                'logic:function:read',
                'logic:function:execute',
                'wiki:article:read',
                ...ops
                    .filter((o) => !viewer || o.name === 'execute')
                    .map((o) => o.permissionCode),
            ])
        )
    )
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(
            ok([
                {
                    id: 'llm',
                    name: '测试模型',
                    version: 3,
                    models: ['summary'],
                },
            ])
        )
    )
    let current = { ...summary },
        draft = { ...definition },
        removed = false
    const runs: unknown[] = []
    await page.route('**/api/aip/logic/**', (r) => {
        const url = new URL(r.request().url()),
            body =
                r.request().method() === 'POST'
                    ? r.request().postDataJSON()
                    : null
        switch (url.pathname.split('/').pop()) {
            case 'list':
                return r.fulfill(
                    ok({
                        items: removed ? [] : [current],
                        total: removed ? 0 : 1,
                    })
                )
            case 'detail':
                return r.fulfill(
                    ok(
                        url.searchParams.get('version') === '1'
                            ? { summary, definition }
                            : { summary: current, definition: draft }
                    )
                )
            case 'versions':
                return r.fulfill(ok({ items: [current, summary], total: 2 }))
            case 'create':
            case 'update':
                draft = body.definition
                current = {
                    ...current,
                    name: draft.name,
                    version: (body.version ?? 0) + 1,
                    published: false,
                    note: body.note,
                    release: body.version ? current.release : 0,
                }
                return r.fulfill(ok({ summary: current, definition: draft }))
            case 'publish':
                current = { ...current, published: true, release: body.version }
                return r.fulfill(ok({ summary: current, definition: draft }))
            case 'delete':
                removed = true
                return r.fulfill(ok(null))
            case 'run':
                runs.push(body)
                return r.fulfill(
                    ok({
                        value: '输出示例',
                        steps: [
                            {
                                kind: 'LLM',
                                name: 'answer',
                                value: '步骤示例',
                                elapsedMs: 19,
                            },
                        ],
                    })
                )
            default:
                return r.abort()
        }
    })
    await page.goto(path)
    return runs
}
test('AI 函数三栏试跑，核对模型发送内容，保存发布并查看历史', async ({
    page,
}) => {
    const runs = await workspace(page)
    await button(page, '打开').click()
    await page.getByLabel('系统指令').fill('提取关键意见')
    await page.getByLabel('query', { exact: true }).fill('发货延迟')
    await expect(button(page, '发布')).toBeDisabled()
    await button(page, '试跑当前配置').click()
    await expect(page.getByRole('dialog')).toContainText('提取关键意见')
    await expect(page.getByRole('dialog')).toContainText('发货延迟')
    expect(runs).toHaveLength(0)
    await button(page, '确认运行').click()
    await expect(page.getByText('步骤示例')).toBeVisible()
    await expect(page.getByText('输出示例')).toBeVisible()
    expect(runs[0]).toMatchObject({
        release: 0,
        inputs: { query: '发货延迟' },
        confirmed: true,
        definition: { blocks: [{ ...block, prompt: '提取关键意见' }] },
    })
    await shot(page, 'aip-logic-debugger')
    await button(page, '保存').click()
    await page.getByLabel('版本说明').fill('修改了指令')
    await button(page, '保存修订').click()
    await button(page, '发布').click()
    await button(page, '确认发布').click()
    await expect(page.getByText('已发布 V2')).toBeVisible()
    await button(page, '查看版本').click()
    await button(page, '查看 V1').click()
    await expect(page.getByLabel('系统指令')).toHaveValue('归纳客户需求')
    await expect(page.getByLabel('系统指令')).toBeDisabled()
    await button(page, '运行发布版').click()
    await button(page, '确认运行').click()
    await expect(page.getByText('输出示例')).toBeVisible()
    expect(runs[1]).toMatchObject({ release: 1, confirmed: true })
    expect(runs[1]).not.toHaveProperty('definition')
})
test('新建 AI 函数、添加输入和常量，重命名与保护未保存的修改', async ({
    page,
}) => {
    await workspace(page)
    await button(page, '新建 AI 函数').click()
    await page.getByPlaceholder('例如，分析客户反馈').fill('问候语')
    await button(page, '创建').click()
    await button(page, '添加输入').click()
    await page.getByLabel('输入名称').fill('测试')
    await expect(button(page, '确定')).toBeDisabled()
    await page.getByLabel('输入名称').fill('greeting')
    await button(page, '确定').click()
    await button(page, '创建变量').click()
    await page.getByLabel('文本常量').fill('你好')
    await button(page, 'variable1').click()
    await page.getByLabel('步骤变量名').fill('hello')
    await button(page, '确定').click()
    await expect(button(page, 'hello')).toBeVisible()
    await expect(button(page, '试跑当前配置')).toBeEnabled()
    await button(page, '返回 AI 函数列表').click()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '放弃更改' })
        .click()
    await button(page, '删除').click()
    await button(page, '确认删除').click()
    await expect(button(page, '打开')).toHaveCount(0)
})
test('只有发布执行权限时禁止试跑与编辑，窄屏分栏可切换', async ({ page }) => {
    await page.setViewportSize({ width: 940, height: 750 })
    await workspace(page, true)
    await expect(button(page, '新建 AI 函数')).toHaveCount(0)
    await button(page, '打开').click()
    await expect(page.getByLabel('系统指令')).toBeDisabled()
    await expect(button(page, '保存')).toHaveCount(0)
    await button(page, '返回 AI 函数列表').click()
    await button(page, '运行发布版').click()
    await expect(page.getByLabel('query', { exact: true })).toBeVisible()
    await button(page, '运行发布版').click()
    await button(page, '确认运行').click()
    await expect(page.getByText('输出示例')).toBeVisible()
    await page
        .getByText('调试器', { exact: true })
        .filter({ visible: true })
        .first()
        .click()
    await expect(page.getByText('步骤示例')).toBeVisible()
    await shot(page, 'aip-logic-narrow')
})

async function evaluation(page: Page) {
    const api = '**/api/aip/logic/logic1'
    const run = {
        id: 'run1',
        release: 1,
        version: 1,
        startedAt: audit.createTime,
        pricePerCall: 0,
        audit,
        results: [1, 2].map((iteration) => ({
            caseNumber: 1,
            iteration,
            elapsedMs: 40,
            modelCalls: 1,
            status: 'PASSED',
            answerMatched: true,
            toolsMatched: true,
            citationMatched: true,
            steps: ['LLM'],
            requestId: 'case-' + iteration,
        })),
    }
    let suite: unknown = {
        name: '',
        version: 0,
        release: 0,
        cases: [],
        runs: [],
    }
    await page.route(api + '/evals', (r) => {
        if (r.request().method() === 'POST')
            suite = {
                ...r.request().postDataJSON(),
                version: 1,
                runs: [],
                audit,
            }
        return r.fulfill(ok(suite))
    })
    await page.route(api + '/evals/run', (r) => {
        suite = { ...(suite as object), runs: [run] }
        return r.fulfill(ok(suite))
    })
    await page.route(api + '/runs?*', (r) =>
        r.fulfill(
            ok({
                items: [
                    {
                        requestId: 'case-1',
                        release: 1,
                        status: 'FAILED',
                        errorCode: 'MODEL_ERROR',
                        elapsedMs: 51,
                        audit,
                    },
                ],
                total: 1,
            })
        )
    )
    await page.route(api + '/runs/*/trace', (r) =>
        r.fulfill(
            ok({
                requestId: r.request().url().split('/').at(-2),
                release: 1,
                status: 'SUCCEEDED',
                elapsedMs: 40,
                spans: [
                    {
                        id: 1,
                        parentId: 0,
                        kind: 'AI_LOGIC',
                        name: '客户反馈',
                        startMs: 0,
                        elapsedMs: 40,
                        status: 'SUCCEEDED',
                        errorCode: '',
                        inputs: ['query'],
                        output: '1 个步骤',
                        page: 0,
                    },
                    {
                        id: 2,
                        parentId: 1,
                        kind: 'LLM',
                        name: 'answer',
                        startMs: 2,
                        elapsedMs: 34,
                        status: 'SUCCEEDED',
                        errorCode: '',
                        inputs: ['query'],
                        output: '文本 4 字',
                        page: 0,
                    },
                    {
                        id: 3,
                        parentId: 2,
                        kind: 'MODEL',
                        name: 'summary',
                        startMs: 3,
                        elapsedMs: 32,
                        status: 'SUCCEEDED',
                        errorCode: '',
                        inputs: ['query'],
                        output: '文本 4 字',
                        page: 0,
                        inputTokens: 56,
                        outputTokens: 4,
                    },
                    {
                        id: 4,
                        parentId: 1,
                        kind: 'OUTPUT',
                        name: '校验最终输出',
                        startMs: 37,
                        elapsedMs: 3,
                        status: 'SUCCEEDED',
                        errorCode: '',
                        inputs: ['answer'],
                        output: 'STRING',
                        page: 0,
                    },
                ],
            })
        )
    )
}
test('预览加入用例，烧瓶选择中间参数，单例迭代和历史查看同一节点 Trace', async ({
    page,
}) => {
    await workspace(page)
    await evaluation(page)
    await button(page, '打开').click()
    await page.getByLabel('query', { exact: true }).fill('反馈')
    await button(page, '试跑当前配置').click()
    await button(page, '确认运行').click()
    await button(page, '执行链路').click()
    const trace = page.getByRole('dialog', { name: '执行链路' })
    await expect(trace).toContainText('文本 4 字')
    await trace
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await button(page, '添加为测试用例').click()
    const editor = page.getByRole('dialog', { name: '函数评估' })
    await expect(editor.getByLabel('预期文本', { exact: true })).toHaveValue(
        '输出示例'
    )
    await editor
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page
        .getByRole('dialog', { name: '放弃更改' })
        .getByRole('button', { name: '放弃更改' })
        .click()
    await button(page, '评估步骤 answer').click()
    await expect(editor.getByLabel('预期文本', { exact: true })).toHaveValue(
        '步骤示例'
    )
    await expect(editor.getByLabel('query', { exact: true })).toHaveValue(
        '反馈'
    )
    await shot(page, 'logic-eval-case')
    const saved = page.waitForRequest(
        (r) => r.url().endsWith('/evals') && r.method() === 'POST'
    )
    await button(page, '保存评估集').click()
    expect((await saved).postDataJSON()).toMatchObject({
        release: 1,
        version: 0,
        cases: [
            { inputs: { query: '反馈' }, block: 'answer', matchMode: 'EXACT' },
        ],
    })
    await editor.getByRole('spinbutton', { name: '每个用例运行次数' }).fill('2')
    await button(page, '运行此用例').click()
    const confirm = page.getByRole('dialog', { name: '确认评估范围' })
    await expect(confirm).toContainText('共 2 次执行')
    await expect(confirm).toContainText('反馈')
    const request = page.waitForRequest('**/evals/run')
    await button(page, '确认发送并运行').click()
    expect((await request).postDataJSON()).toMatchObject({
        caseNumber: 1,
        release: 1,
        iterations: 2,
        version: 1,
        confirmed: true,
    })
    await editor.getByText('用例 1 · 第 2 次', { exact: true }).dblclick()
    const debug = page.getByRole('dialog', { name: '调试测试用例' })
    await expect(debug).toContainText('case-2')
    await expect(debug).toContainText('文本 4 字')
    await shot(page, 'logic-eval-trace')
    await debug.getByText('测试函数', { exact: true }).click()
    await expect(debug).toContainText('反馈')
    await expect(debug).toContainText('answer')
    await button(page, '返回运行结果').click()
    await editor
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await button(page, '运行历史').click()
    const history = page.getByRole('dialog', { name: '运行历史' })
    await expect(history).toContainText('MODEL_ERROR')
    await history.getByRole('button', { name: '执行链路' }).click()
    await expect(trace).toContainText('case-1')
})
test('独立评估支持已发布函数，多输入及失效参数拒绝运行', async ({ page }) => {
    await workspace(page)
    await evaluation(page)
    await page.route('**/api/aip/agent/list?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    await page.route('**/api/aip/logic/logic1/detail?*', (r) =>
        r.fulfill(
            ok({
                summary,
                definition: { ...definition, inputs: ['query', 'region'] },
            })
        )
    )
    await page.goto('/aip/evals')
    const search = page.waitForRequest('**/api/aip/logic/list?*')
    await page
        .getByRole('radiogroup', { name: '评估目标类型' })
        .getByText('AIP Logic', { exact: true })
        .click()
    expect(
        new URL((await search).url()).searchParams.get('publishedOnly')
    ).toBe('true')
    await button(page, '打开评估集').click()
    await button(page, '添加用例').click()
    await page.getByLabel('query', { exact: true }).fill('退款')
    await page.getByLabel('region', { exact: true }).fill('中国')
    await page.getByLabel('预期文本', { exact: true }).fill('受理')
    const saved = page.waitForRequest(
        (r) => r.url().endsWith('/evals') && r.method() === 'POST'
    )
    await button(page, '保存评估集').click()
    expect((await saved).postDataJSON()).toMatchObject({
        cases: [{ inputs: { query: '退款', region: '中国' } }],
    })
    await expect(button(page, '运行此用例')).toBeEnabled()
    await page.reload()
    await page.route('**/api/aip/logic/logic1/detail?*', (r) =>
        r.fulfill(ok({ summary, definition }))
    )
    await page
        .getByRole('radiogroup', { name: '评估目标类型' })
        .getByText('AIP Logic', { exact: true })
        .click()
    await button(page, '打开评估集').click()
    await expect(page.getByText(/输入与当前函数版本不一致/)).toBeVisible()
    await expect(button(page, '运行此用例')).toBeDisabled()
})

test('裁判模型默认布尔判定，参考答案可选，必须额外确认，单例运行按选择范围授权', async ({
    page,
}) => {
    await workspace(page)
    await evaluation(page)
    await button(page, '打开').click()
    await button(page, '评估步骤 answer').click()
    const editor = page.getByRole('dialog', { name: '函数评估' })
    await editor.getByRole('combobox', { name: '文本评估器' }).press('Enter')
    await page.getByRole('option', { name: '大模型裁判' }).click()
    await expect(button(page, '保存评估集')).toBeDisabled()
    await editor.getByRole('combobox', { name: '裁判模型' }).press('Enter')
    await page.getByRole('option', { name: /测试模型/ }).click()
    await editor.getByLabel('裁判标准').fill('含清晰的处理期限')
    await shot(page, 'logic-judge')
    const saved = page.waitForRequest(
        (r) => r.url().endsWith('/evals') && r.method() === 'POST'
    )
    await button(page, '保存评估集').click()
    const body = (await saved).postDataJSON()
    expect(body).toMatchObject({
        cases: [
            {
                matchMode: 'JUDGE',
                grader: {
                    resourceId: 'llm',
                    version: 3,
                    model: 'summary',
                    rubric: '含清晰的处理期限',
                },
            },
        ],
    })
    expect(body.cases[0]).not.toHaveProperty('threshold')
    await button(page, '运行此用例').click()
    const confirm = page.getByRole('dialog', { name: '确认评估范围' })
    await expect(confirm).toContainText('含清晰的处理期限')
    await expect(button(page, '确认发送并运行')).toBeDisabled()
    await confirm.getByText('同意向裁判模型发送以上内容和实际输出').click()
    const request = page.waitForRequest('**/evals/run')
    await button(page, '确认发送并运行').click()
    expect((await request).postDataJSON()).toMatchObject({
        graderConfirmed: true,
    })
    await editor.getByText('评估集', { exact: true }).click()
    await button(page, '添加用例').click()
    await editor.getByLabel('预期文本', { exact: true }).fill('期限')
    await button(page, '保存评估集').click()
    await button(page, '运行此用例').click()
    await expect(confirm).not.toContainText('单独确认裁判调用')
    await expect(button(page, '确认发送并运行')).toBeEnabled()
})
test('自定义函数映射实际和预期，数值阈值支持上限与下限', async ({ page }) => {
    await workspace(page)
    await evaluation(page)
    const grader = {
        ...summary,
        id: 'metric',
        name: '评分差距',
        owner: '测试',
        changed: false,
        code: 'distance',
    }
    await page.route('**/api/logic/function/list?*', (r) =>
        r.fulfill(ok({ items: [grader], total: 1 }))
    )
    await page.route('**/api/logic/function/metric/detail?release=1', (r) =>
        r.fulfill(
            ok({
                summary: grader,
                definition: {
                    name: grader.name,
                    code: 'distance',
                    description: '',
                    outputType: 'NUMBER',
                    blocks: [],
                    tests: [],
                    inputs: ['output', 'reference'].map((name) => ({
                        name,
                        type: 'STRING',
                        description: '',
                    })),
                },
            })
        )
    )
    await button(page, '打开').click()
    await button(page, '评估步骤 answer').click()
    const editor = page.getByRole('dialog', { name: '函数评估' })
    await editor.getByRole('combobox', { name: '文本评估器' }).press('Enter')
    await page.getByRole('option', { name: '自定义评估函数' }).click()
    await editor.getByRole('button', { name: /评分差距/ }).click()
    await editor.getByRole('combobox', { name: '通过条件' }).press('Enter')
    await page.getByRole('option', { name: '小于或等于' }).click()
    await editor.getByRole('spinbutton', { name: '函数评分阈值' }).fill('4')
    await editor.getByLabel('参考答案（可选）').fill('人工标准')
    const saved = page.waitForRequest(
        (r) => r.url().endsWith('/evals') && r.method() === 'POST'
    )
    await button(page, '保存评估集').click()
    expect((await saved).postDataJSON()).toMatchObject({
        cases: [
            {
                matchMode: 'FUNCTION',
                threshold: 4,
                expected: '人工标准',
                grader: {
                    resourceId: 'metric',
                    version: 1,
                    bindings: { output: 'actual', reference: 'expected' },
                    direction: 'MAX',
                },
            },
        ],
    })
})
test('血缘按函数版本与运行标识定位，历史过期时不显示其他运行', async ({
    page,
}) => {
    await workspace(page)
    await evaluation(page)
    await page.route('**/api/aip/logic/logic1/evals/runs?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    await page.goto('/aip/logic?kind=AI_LOGIC&id=logic1&release=1&run=missing')
    await expect(page.getByRole('dialog', { name: '函数评估' })).toContainText(
        '该次运行已不存在或不可访问'
    )
})

test('运行配置预览实验组合，确认发布版外发，按实验筛选并比较两次结果', async ({
    page,
}) => {
    await workspace(page)
    await evaluation(page)
    await page.route('**/api/aip/logic/logic1/evals/experiments', (r) => {
        const req = r.request().postDataJSON()
        const runs = [1, 2, 3].map((i) => ({
            id: 'result' + i,
            version: 1,
            release: 1,
            audit,
            startedAt: audit.createTime,
            pricePerCall: 0,
            experimentId: i === 3 ? '' : 'exp',
            variant: i === 3 ? '' : '摘要优化 · summary · 提示 ' + i,
            fullSuite: true,
            results: [
                {
                    status: i === 1 ? 'PASSED' : 'FAILED',
                    answerMatched: i === 1,
                    toolsMatched: true,
                    citationMatched: true,
                    requestId: 'req' + i,
                    elapsedMs: 62,
                    steps: ['LLM'],
                    modelCalls: 1,
                    caseNumber: 1,
                    iteration: 1,
                },
            ],
        }))
        return r.fulfill(
            ok({
                version: req.version,
                release: req.release,
                name: '测试',
                cases: [
                    {
                        name: '测试',
                        inputs: { query: '反馈' },
                        expected: '期限',
                        block: 'answer',
                        matchMode: 'EXACT',
                    },
                ],
                runs,
                audit,
            })
        )
    })
    await button(page, '打开').click()
    await button(page, '评估步骤 answer').click()
    const editor = page.getByRole('dialog', { name: '函数评估' })
    await editor.getByLabel('预期文本', { exact: true }).fill('期限')
    await button(page, '保存评估集').click()
    await button(page, '运行配置').click()
    const config = page.getByRole('dialog', { name: '运行配置' })
    await config.getByText('组合测试模型与提示词').click()
    await config.getByLabel('实验名称').fill('摘要优化')
    await expect(config.getByRole('textbox', { name: /提示词 1/ })).toHaveValue(
        '归纳客户需求'
    )
    await expect(button(page, '应用配置')).toBeDisabled()
    await button(page, '添加提示词').click()
    await config
        .getByRole('textbox', { name: /提示词 2/ })
        .fill('只概括时间期限')
    await config.getByText('预览全部组合').click()
    await expect(config).toContainText('2 组组合')
    await shot(page, 'logic-experiment')
    await button(page, '应用配置').click()
    await editor.getByRole('button', { name: '运行实验' }).click()
    const confirm = page.getByRole('dialog', { name: '确认评估范围' })
    await expect(confirm).toContainText('只概括时间期限')
    await expect(confirm).toContainText('共 2 次执行')
    const request = page.waitForRequest('**/evals/experiments')
    await button(page, '确认发送并运行').click()
    expect((await request).postDataJSON()).toMatchObject({
        release: 1,
        version: 1,
        confirmed: true,
        name: '摘要优化',
        block: 'answer',
        models: [{ providerId: 'llm', providerVersion: 3, model: 'summary' }],
        prompts: ['归纳客户需求', '只概括时间期限'],
    })
    const history = editor.getByRole('navigation', { name: '查看运行' })
    await expect(history.getByRole('button')).toHaveCount(2)
    await expect(editor.getByText('对照 · V1').first()).toBeVisible()
    await expect(history).toContainText('提示 1')
    await expect(history).toContainText('提示 2')
    await shot(page, 'logic-experiment-result')
    await editor.getByText('指标面板', { exact: true }).click()
    await expect(editor.getByText('实验组合对比')).toBeVisible()
    await expect(
        editor.getByRole('button', { name: /提示 1.*用例通过率 100%/ })
    ).toBeVisible()
    await editor.getByText('测试用例', { exact: true }).click()
    await button(page, '清除实验筛选').click()
    await expect(history.getByRole('button')).toHaveCount(3)
})

test('函数评估的集合用例只保存映射，确认外发时展示目标属性', async ({
    page,
}) => {
    await workspace(page)
    await evaluation(page)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'aip:logic:read',
                'aip:logic:update',
                'aip:logic:execute',
                'aip:agent:read',
                'system:llm-provider:execute',
                'object:instance:read',
                'object:type:read',
                'object:set:read',
            ])
        )
    )
    await page.route('**/api/aip/agent/list?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    const { source } = await objectSamples(page, 'query')
    await page.goto('/aip/evals')
    await page
        .getByRole('radiogroup', { name: '评估目标类型' })
        .getByText('AIP Logic', { exact: true })
        .click()
    await button(page, '打开评估集').click()
    await chooseMapping(page, 'query')
    await button(page, '预览样本').click()
    await button(page, '添加 1 条用例').click()
    await expect(page.getByLabel('query', { exact: true })).toHaveCount(0)
    const saved = page.waitForRequest(
        (r) => r.url().endsWith('/evals') && r.method() === 'POST'
    )
    await button(page, '保存评估集').click()
    const data = (await saved).postDataJSON()
    expect(data.cases).toHaveLength(1)
    expect(data.cases[0]).toMatchObject({ source, expected: '' })
    expect(data.cases[0].inputs).toEqual({})
    await button(page, '运行此用例').click()
    const dialog = page.getByRole('dialog', { name: '确认评估范围' })
    await expect(dialog).toContainText('query ← number')
    await expect(dialog).toContainText('预期输出 ← result')
})

async function openFailureAnalysis(page: Page, withoutModel = false) {
    await workspace(page)
    await evaluation(page)
    const failed = {
        caseNumber: 1,
        iteration: 1,
        status: 'FAILED',
        answerMatched: false,
        toolsMatched: true,
        citationMatched: true,
        score: 0.4,
        steps: ['LLM'],
        requestId: 'case-1',
        modelCalls: 1,
        elapsedMs: 40,
    }
    const run = {
        id: 'failed',
        release: 1,
        version: 2,
        startedAt: audit.createTime,
        pricePerCall: 0,
        audit,
        results: [
            failed,
            {
                ...failed,
                score: null,
                status: 'ERROR',
                iteration: 2,
                errorCode: 'MODEL_TIMEOUT',
                requestId: 'case-2',
            },
        ],
    }
    await page.route('**/api/aip/logic/logic1/evals', (r) =>
        r.fulfill(
            ok({
                name: '归因',
                version: 2,
                release: 1,
                audit,
                cases: [
                    {
                        name: '摘要',
                        inputs: { query: '投诉' },
                        matchMode: 'ROUGE1',
                        threshold: 0.8,
                        block: 'answer',
                        expected: '周期',
                    },
                ],
                runs: [
                    run,
                    { ...run, id: 'old', version: 1, results: [failed] },
                    {
                        ...run,
                        id: 'success',
                        release: 2,
                        results: [
                            {
                                ...failed,
                                status: 'PASSED',
                                answerMatched: true,
                                score: 1,
                            },
                        ],
                    },
                ],
            })
        )
    )
    if (withoutModel)
        await page.route('**/api/access/current-permission/list', (r) =>
            r.fulfill(ok(['aip:logic:read', 'aip:logic:execute']))
        )
    await page.goto('/aip/logic?kind=AI_LOGIC&id=logic1&release=1&run=failed')
    const editor = page.getByRole('dialog', { name: '函数评估' })
    await editor.getByText('失败分析', { exact: true }).click()
    const analysis = editor.getByRole('region', { name: '失败分析' })

    return { editor, analysis }
}
test('失败分析按错误码和输出条件归类，调试指定迭代，不混用旧修订', async ({
    page,
}) => {
    const { editor, analysis } = await openFailureAnalysis(page)
    await expect(analysis).toContainText('实测 0.4')
    await expect(analysis).toContainText('步骤 answer')
    await analysis.getByRole('button', { name: /MODEL_TIMEOUT/ }).click()
    await expect(analysis).not.toContainText('实测 0.4')
    await shot(page, 'logic-failures')
    await button(page, '调试失败用例 1 第 2 次').click()
    await expect(
        page.getByRole('dialog', { name: '调试测试用例' })
    ).toContainText('case-2')
    await button(page, '返回运行结果').click()
    const history = editor.getByRole('navigation', { name: '查看运行' })
    await history.getByRole('button', { name: /评估集 V1/ }).click()
    await expect(analysis).toContainText('旧修订未保留用例内容')
    await expect(analysis).not.toContainText('0.8')
    await history.getByRole('button', { name: /函数 V2/ }).click()
    await expect(analysis).toContainText('本次运行没有未通过或出错的迭代')
})

test('选择历史函数发布版时使用修订版本，不误取最新版本', async ({ page }) => {
    await workspace(page)
    await evaluation(page)
    await page.route('**/api/aip/agent/list?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    await page.route('**/api/aip/logic/logic1/versions?*', (r) =>
        r.fulfill(
            ok({
                items: [
                    { ...summary, version: 4, release: 4 },
                    { ...summary, release: 4 },
                ],
                total: 2,
            })
        )
    )
    await page.goto('/aip/evals')
    await page
        .getByRole('radiogroup', { name: '评估目标类型' })
        .getByText('AIP Logic', { exact: true })
        .click()
    await button(page, '选择版本').click()
    const detail = page.waitForRequest(
        '**/api/aip/logic/logic1/detail?version=*'
    )
    await button(page, '评估 V1').click()
    expect(new URL((await detail).url()).searchParams.get('version')).toBe('1')
    await expect(page.getByRole('dialog', { name: '函数评估' })).toContainText(
        '发布版 V1'
    )
})

test('血缘按运行标识查询近期窗口之外的结果，支持下载安全指标', async ({
    page,
}) => {
    await workspace(page)
    await evaluation(page)
    await page.route('**/api/aip/logic/logic1/evals/runs?*', (r) => {
        expect(new URL(r.request().url()).searchParams.get('runId')).toBe('old')
        return r.fulfill(
            ok({
                total: 1,
                items: [
                    {
                        id: 'old',
                        version: 7,
                        release: 1,
                        startedAt: audit.createTime,
                        pricePerCall: 0,
                        audit,
                        fullSuite: true,
                        results: [
                            {
                                caseNumber: 1,
                                iteration: 1,
                                elapsedMs: 25,
                                modelCalls: 0,
                                status: 'PASSED',
                                answerMatched: true,
                                toolsMatched: true,
                                citationMatched: true,
                                steps: ['VARIABLE'],
                                requestId: 'sample',
                            },
                        ],
                    },
                ],
            })
        )
    })
    await page.goto('/aip/logic?kind=AI_LOGIC&id=logic1&release=1&run=old')
    await expect(
        page.getByRole('navigation', { name: '查看运行' })
    ).toContainText('评估集 V7')
    const download = page.waitForEvent('download')
    await button(page, '下载结果').click()
    expect((await download).suggestedFilename()).toBe('eval-old.json')
})

test('模型分析需选择模型并确认范围，取消不发送且切换运行清空建议', async ({
    page,
}) => {
    const { editor, analysis } = await openFailureAnalysis(page)
    const sent: unknown[] = []
    await page.route('**/api/aip/logic/logic1/evals/analyze', (r) => {
        sent.push(r.request().postDataJSON())
        return r.fulfill(ok('核对超时设置。<b>只读建议</b>'))
    })
    await button(page, '使用模型分析').click()
    const confirm = page.getByRole('dialog', { name: '分析失败原因' })
    await expect(confirm).toContainText('不会发送业务输入或输出原文')
    await expect(confirm).not.toContainText('投诉')
    await expect(button(page, '确认发送并分析')).toBeDisabled()
    await confirm.getByRole('button', { name: '取消', exact: true }).click()
    expect(sent).toHaveLength(0)
    await button(page, '使用模型分析').click()
    await confirm.getByRole('combobox', { name: '分析模型' }).press('Enter')
    await page.getByRole('option', { name: /测试模型/ }).click()
    await shot(page, 'logic-analysis-confirm')
    await button(page, '确认发送并分析').click()
    await expect(analysis).toContainText('核对超时设置。<b>只读建议</b>')
    expect(sent).toEqual([
        {
            runId: 'failed',
            providerId: 'llm',
            providerVersion: 3,
            model: 'summary',
            confirmed: true,
        },
    ])
    await editor
        .getByRole('navigation', { name: '查看运行' })
        .getByRole('button', { name: /评估集 V1/ })
        .click()
    await expect(analysis).toContainText('旧修订未保留用例内容')
    await expect(analysis).not.toContainText('核对超时设置')
})
test('无模型执行权限时隐藏模型分析', async ({ page }) => {
    const { analysis } = await openFailureAnalysis(page, true)
    await expect(analysis).toContainText('实测 0.4')
    await expect(button(page, '使用模型分析')).toHaveCount(0)
})
