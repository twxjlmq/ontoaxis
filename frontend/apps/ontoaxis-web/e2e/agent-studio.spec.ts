import {
    ticketType,
    objectSamples,
    chooseMapping,
} from './fixtures/eval-source'
import { test, expect, type Page } from './fixtures/browser'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
const path = '/aip/agents'
async function shot(page: Page, name: string) {
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
            fullPage: true,
        })
}
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
const definition = {
    name: '支持助手',
    avatar: '🤖',
    description: '咨询客户问题',
    instructions: '谨慎回答',
    placeholder: '询问订单',
    temperature: 0,
    providerId: 'p',
    providerVersion: 3,
    model: 'assistant',
    references: [],
    starters: ['如何退货？'],
    variables: [
        {
            kind: 'STRING',
            name: '客户',
            description: '',
            value: '李先生',
            visible: true,
            objectTypeId: '',
            setId: '',
            setVersion: 0,
        },
        {
            kind: 'STRING',
            name: '隐藏',
            description: '',
            value: '不可外发',
            visible: false,
            objectTypeId: '',
            setId: '',
            setVersion: 0,
        },
    ],
    tools: [],
}
async function workspace(page: Page, viewer = false) {
    await mockWorkspace(page)
    const operations = ['create', 'update', 'publish', 'execute', 'delete'].map(
        (name, sortOrder) => ({
            name,
            sortOrder,
            operationTypeId: name,
            operationCode: name,
            enabled: true,
            permissionCode: 'aip:agent:' + name,
        })
    )
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'aip:agent:read',
                'system:llm-provider:execute',
                ...(viewer
                    ? []
                    : [
                          'object:action:read',
                          'object:action:execute',
                          'object:type:read',
                          'object:instance:read',
                          'object:set:read',
                          'object:link:read',
                          'wiki:article:read',
                          'aip:chat:read',
                          'aip:chat:execute',
                          'aip:chat:create',
                      ]),
                ...operations
                    .filter((o) => !viewer || o.name === 'execute')
                    .map((o) => o.permissionCode),
            ])
        )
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
                        icon: 'lucide:bot',
                        sortOrder: 1,
                        enabled: true,
                    },
                    {
                        id: 'agents',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: 'AIP Chatbot Studio',
                        icon: 'lucide:bot',
                        sortOrder: 1,
                        enabled: true,
                        routePath: path,
                        operations,
                        accessPermissionCode: 'aip:agent:read',
                    },
                    {
                        id: 'chat',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: '智能助手',
                        icon: 'lucide:bot',
                        sortOrder: 2,
                        enabled: true,
                        routePath: '/aip/chat',
                        operations: operations
                            .filter((o) =>
                                ['create', 'execute'].includes(o.name)
                            )
                            .map((o) => ({
                                ...o,
                                permissionCode: 'aip:chat:' + o.name,
                            })),
                        accessPermissionCode: 'aip:chat:read',
                    },
                ])
            )
        )
    )
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(
            ok([
                {
                    name: '演示模型',
                    id: 'p',
                    version: 3,
                    models: ['assistant'],
                },
            ])
        )
    )
    const initial = {
        id: 'agent',
        name: definition.name,
        description: definition.description,
        avatar: definition.avatar,
        version: 1,
        release: 1,
        changed: false,
        note: '首版',
        audit,
    }
    let summary = { ...initial },
        draft = { ...definition }
    const runs: unknown[] = []
    await page.route('**/api/aip/agent/**', (r) => {
        const url = new URL(r.request().url())
        const body =
            r.request().method() === 'POST' ? r.request().postDataJSON() : null
        switch (url.pathname.split('/').pop()) {
            case 'list':
                return r.fulfill(ok({ items: [summary], total: 1 }))
            case 'open':
                return r.fulfill(ok(null))
            case 'create':
            case 'update':
                draft = body.definition
                summary = {
                    ...summary,
                    version: body.version + 1,
                    name: draft.name,
                    changed: true,
                    note: body.note,
                }
                return r.fulfill(ok({ summary, definition: draft }))
            case 'versions':
                return r.fulfill(ok({ items: [summary, initial], total: 2 }))
            case 'detail':
                return r.fulfill(
                    ok(
                        url.searchParams.get('version') === '1'
                            ? { summary: initial, definition }
                            : { summary, definition: draft }
                    )
                )
            case 'publish':
                summary = { ...summary, changed: false, release: body.version }
                return r.fulfill(ok({ summary, definition: draft }))
            case 'runs':
                return r.fulfill(ok({ items: [], total: 0 }))
            case 'metrics':
                return r.fulfill(
                    ok({
                        sessions: 3,
                        users: 1,
                        positive: 1,
                        negative: 0,
                        runs: 7,
                        failed: 0,
                        elapsedMs: 91,
                        usage: [{ release: summary.release, runs: 7 }],
                    })
                )
            case 'feedback':
                return r.fulfill(ok(null))
            case 'run':
                runs.push(body)
                return r.fulfill(
                    ok({
                        requestId: body.requestId,
                        answer: '请查看订单页面',
                        steps: [{ kind: 'MODEL', name: '模型', elapsedMs: 18 }],
                        references: [],
                        variables: {},
                        actionId: '',
                        actionVersion: 0,
                        objectCitations: [],
                        parameters: {},
                    })
                )
            default:
                return r.abort()
        }
    })
    await page.goto(path)
    return runs
}
test('工作稿试聊、保存说明、发布、查看旧版与监控', async ({ page }) => {
    const runs = await workspace(page)
    await expect(button(page, '打开')).toBeVisible()
    await shot(page, 'studio-home')
    await button(page, '打开').click()
    await page.getByLabel('系统指令').fill('按订单回答')
    await shot(page, 'studio-editor')
    await expect(button(page, '发布')).toBeDisabled()
    await button(page, '如何退货？').click()
    await button(page, '发送').click()
    await expect(page.getByRole('dialog')).not.toContainText('不可外发')
    await shot(page, 'studio-confirm')
    expect(runs).toHaveLength(0)
    await button(page, '确认发送').click()
    await expect(page.getByText('请查看订单页面')).toBeVisible()
    expect(runs[0]).toMatchObject({
        confirmed: true,
        definition: { instructions: '按订单回答' },
        variables: { 客户: '李先生' },
        release: 0,
    })
    expect((runs[0] as { variables: object }).variables).toEqual({
        客户: '李先生',
    })
    await button(page, '保存').click()
    await page.getByLabel('版本说明').fill('订单指令')
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '保存', exact: true })
        .click()
    await button(page, '发布').click()
    await button(page, '确认发布').click()
    await expect(button(page, '发布')).toBeDisabled()
    await button(page, '查看版本').click()
    await button(page, '查看 V1').click()
    await expect(page.getByLabel('系统指令')).toHaveValue('谨慎回答')
    await expect(button(page, '发送')).toBeDisabled()
    await button(page, '返回工作稿').click()
    await expect(page.getByLabel('系统指令')).toHaveValue('按订单回答')
    await button(page, '监控').click()
    await expect(page.getByText('91 ms')).toBeVisible()
    await shot(page, 'studio-monitor')
    await button(page, '使用情况').click()
    await expect(page.getByText('发布版 V2 · 7 次')).toBeVisible()
})
test('正式对话固定发布版，不携带工作配置，查看者不能试聊', async ({ page }) => {
    const runs = await workspace(page, true)
    await expect(button(page, '新建助手')).toHaveCount(0)
    await button(page, '打开').click()
    await button(page, '如何退货？').click()
    await expect(button(page, '发送')).toBeDisabled()
    await button(page, '返回助手列表').click()
    await button(page, '开始对话').click()
    await button(page, '如何退货？').click()
    await button(page, '发送').click()
    await button(page, '确认发送').click()
    await expect(page.getByText('请查看订单页面')).toBeVisible()
    expect(runs[0]).toMatchObject({ release: 1, confirmed: true })
    expect(runs[0]).not.toHaveProperty('definition')
    await button(page, '有用').click()
})
test('新建助手，起始问题实时预览，离开前确认', async ({ page }) => {
    await workspace(page)
    await button(page, '新建助手').click()
    await page.getByPlaceholder('例如，客户支持助手').fill('工单客服')
    await button(page, '创建助手').click()
    await button(page, '会话设置').click()
    await button(page, '添加起始问题').click()
    await page.getByPlaceholder('输入示例问题').fill('提交工单？')
    await expect(button(page, '提交工单？')).toBeVisible()
    await shot(page, 'studio-starters')
    await button(page, '返回助手列表').click()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '放弃更改' })
        .click()
    await expect(button(page, '打开')).toBeVisible()
})
test('流式回答必须有最终结果，失败后保留问题供重试', async ({ page }) => {
    await workspace(page)
    let complete = false
    await page.route('**/api/aip/agent/agent/stream', (r) => {
        const request = r.request().postDataJSON()
        const result = {
            requestId: request.requestId,
            answer: '完整回答',
            steps: [],
            references: [],
            variables: {},
            actionId: '',
            actionVersion: 0,
            objectCitations: [],
            parameters: {},
        }
        return r.fulfill({
            contentType: 'application/x-ndjson',
            body:
                JSON.stringify({ delta: '中间内容' }) +
                '\n' +
                (complete ? JSON.stringify({ result }) + '\n' : ''),
        })
    })
    await button(page, '开始对话').click()
    await button(page, '运行设置').click()
    await page.getByText('流式回答', { exact: true }).click()
    await button(page, '完成').click()
    await button(page, '如何退货？').click()
    await button(page, '发送').click()
    await button(page, '确认发送').click()
    await expect(page.getByText(/操作未完成/)).toBeVisible()
    await expect(page.getByLabel('当前问题')).toHaveValue('如何退货？')
    complete = true
    await button(page, '发送').click()
    await button(page, '确认发送').click()
    await expect(page.getByText('完整回答')).toBeVisible()
})
test('添加可见变量和追问工具后通过斜线插入引用', async ({ page }) => {
    await workspace(page)
    await button(page, '打开').click()
    await button(page, '添加变量').click()
    await page.getByLabel('变量名称').fill('地区')
    await page.getByLabel('默认值').fill('南京')
    await page.getByText('将值提供给模型', { exact: true }).click()
    await button(page, '确定').click()
    await button(page, '添加工具').click()
    await page.getByLabel('工具名称').fill('澄清')
    await button(page, '确定').click()
    await page.getByLabel('系统指令').fill('请确认 /')
    await button(page, '地区 · 变量').click()
    await expect(page.getByLabel('系统指令')).toHaveValue('请确认 /地区 ')
    await expect(button(page, '澄清')).toBeVisible()
})
const published = {
    id: 'agent',
    avatar: '🤖',
    name: '工单助手',
    description: '',
    version: 1,
    release: 1,
    note: '',
    changed: false,
    audit,
}
test('可选保留正文，恢复后默认不重发，清除个人问答保留统计', async ({
    page,
}) => {
    const runs = await workspace(page)
    await page.route('**/api/aip/agent/agent/detail?*', (r) =>
        r.fulfill(
            ok({
                summary: published,
                definition: { ...definition, variables: [] },
            })
        )
    )
    let cleared = false
    const session = {
        sessionId: 'old',
        lastTime: '2026-12-19T09:00:00+08:00',
        release: 1,
        runs: 2,
        retained: 1,
    }
    await page.route('**/api/aip/agent/agent/sessions?*', (r) =>
        r.fulfill(
            ok({ total: 1, items: [{ ...session, retained: cleared ? 0 : 1 }] })
        )
    )
    await page.route('**/api/aip/agent/agent/sessions/old?*', (r) =>
        r.fulfill(
            ok({
                total: 2,
                items: [
                    {
                        requestId: 'r1',
                        status: 'SUCCEEDED',
                        retained: true,
                        question: '如何提交？',
                        answer: '在工单中心',
                        helpful: null,
                        createdAt: session.lastTime,
                    },
                    {
                        requestId: 'r2',
                        status: 'FAILED',
                        retained: false,
                        question: '',
                        answer: '',
                        helpful: null,
                        createdAt: session.lastTime,
                    },
                ],
            })
        )
    )
    await page.route('**/api/aip/agent/agent/forget', (r) => {
        expect(r.request().postDataJSON()).toEqual({
            sessionId: 'old',
            release: 1,
        })
        cleared = true
        return r.fulfill(ok(null))
    })
    await button(page, '开始对话').click()
    await button(page, '历史会话').click()
    await page.getByRole('dialog').getByRole('button', { name: /2026/ }).click()
    await expect(page.getByText('正文未保留或已不可用')).toBeVisible()
    await button(page, '恢复最近对话').click()
    await expect(page.getByText('在工单中心')).toBeVisible()
    await page.getByLabel('当前问题').fill('何时办结？')
    await button(page, '发送').click()
    await page.getByText('保留本轮问答正文', { exact: true }).click()
    await button(page, '确认发送').click()
    await expect(page.getByText('请查看订单页面')).toBeVisible()
    expect(runs[0]).toMatchObject({
        keepHistory: true,
        sessionId: 'old',
        history: [],
    })
    await button(page, '历史会话').click()
    await button(page, '清除正文').click()
    await button(page, '确认清除').click()
    await expect(page.getByText(/已保留 0 轮/)).toBeVisible()
})
test('正式答复转入智能助手，锁定建议动作和依据，参数只在内存传递', async ({
    page,
}) => {
    await workspace(page)
    const references = [{ id: 'rule', release: 2 }]
    const tools = [
        {
            name: '工单',
            kind: 'ACTION',
            refId: 'create',
            version: 2,
            description: '',
        },
    ]
    await page.route('**/api/aip/agent/agent/detail?*', (r) =>
        r.fulfill(
            ok({
                summary: published,
                definition: { ...definition, references, tools },
            })
        )
    )
    await page.route('**/api/wiki/article/rule/detail?*', (r) =>
        r.fulfill(ok({ summary: { title: '工单规则' } }))
    )
    await page.route('**/api/aip/agent/agent/run', (r) =>
        r.fulfill(
            ok({
                requestId: r.request().postDataJSON().requestId,
                answer: '请核对工单',
                steps: [],
                references,
                variables: {},
                actionId: 'create',
                actionVersion: 2,
                objectCitations: [],
                parameters: { number: 'ABC' },
            })
        )
    )
    const chat = { id: 'session', title: '工单核对', audit, version: 1 }
    await page.route('**/api/aip/agent/agent/handoff', (r) =>
        r.fulfill(ok({ summary: chat, messages: [] }))
    )
    await page.route('**/api/aip/chat/list?*', (r) =>
        r.fulfill(ok({ total: 1, items: [chat] }))
    )
    const action = {
        id: 'create',
        typeName: '工单',
        version: 2,
        audit,
        definition: {
            effect: 'CREATE',
            name: '新建工单',
            code: 'create',
            description: '',
            status: 'ACTIVE',
            typeId: 'ticket',
            linkTypeId: '',
            parameters: ['number'],
            required: ['number'],
            defaults: {},
            conditionField: '',
            conditionValue: '',
            reviewer: '',
        },
    }
    await page.route('**/api/object/action/create/available?release=2', (r) =>
        r.fulfill(ok(action))
    )
    await button(page, '开始对话').click()
    await button(page, '如何退货？').click()
    await button(page, '发送').click()
    await button(page, '确认发送').click()
    await button(page, '在智能助手中核对').click()
    await expect(page).toHaveURL(/\/aip\/chat$/)
    await expect(page.getByRole('dialog')).toContainText('工单规则 · V2')
    await expect(page.getByRole('dialog')).toContainText('新建工单')
    await expect(button(page, '添加依据')).toHaveCount(0)
    await expect(button(page, '填写参数')).toBeEnabled()
})
test('窄屏可收起配置栏，通过键盘发起试聊并取消', async ({ page }) => {
    await page.setViewportSize({ width: 940, height: 760 })
    const runs = await workspace(page)
    await button(page, '打开').click()
    await button(page, '收起侧栏').click()
    const question = page.getByLabel('当前问题')
    await question.fill('如何申请？')
    await question.press('Control+Enter')
    await expect(button(page, '确认发送')).toBeVisible()
    await button(page, '取消').click()
    await expect(question).toHaveValue('如何申请？')
    await shot(page, 'studio-narrow')
    expect(runs).toHaveLength(0)
})
test('按发布版本开启、显式调用和停用助手函数', async ({ page }) => {
    await workspace(page)
    let enabled = false
    const calls: unknown[] = []
    const config = () => ({ enabled, release: 1, inputs: ['客户'] })
    await page.route('**/api/aip/agent/agent/function?release=1', (r) =>
        r.fulfill(ok(config()))
    )
    await page.route('**/api/aip/agent/agent/function/configure', (r) => {
        const body = r.request().postDataJSON()
        expect(body.release).toBe(1)
        enabled = body.enabled
        return r.fulfill(ok(config()))
    })
    await page.route('**/api/aip/agent/agent/function/call', (r) => {
        const body = r.request().postDataJSON()
        calls.push(body)
        return r.fulfill(
            ok({
                requestId: body.requestId,
                answer: '函数返回结果',
                steps: [],
                references: [],
                objectCitations: [],
                variables: {},
                actionId: '',
                actionVersion: 0,
                parameters: {},
            })
        )
    })
    await button(page, '打开').click()
    await button(page, '作为函数发布').click()
    await button(page, '启用函数').click()
    await button(page, '确定').click()
    const dialog = page.getByRole('dialog', { name: '作为函数发布' })
    await dialog.getByRole('button', { name: '如何退货？' }).click()
    await dialog.getByRole('button', { name: '发送' }).click()
    expect(calls).toHaveLength(0)
    await button(page, '确认调用').click()
    await expect(dialog).toContainText('函数返回结果')
    expect(calls[0]).toMatchObject({
        release: 1,
        keepHistory: false,
        confirmed: true,
        variables: { 客户: '李先生' },
    })
    expect(calls[0]).not.toHaveProperty('definition')
    await button(page, '停用函数').click()
    await button(page, '确定').click()
    await expect(dialog).toContainText('未启用')
})
test('集合用例只保存属性映射，变更配置需重新预览，并在外发前列出映射', async ({
    page,
}) => {
    await workspace(page)
    const { set, source, previews } = await objectSamples(page, 'question')
    await page.route('**/api/aip/agent/agent/function?release=1', (r) =>
        r.fulfill(ok({ enabled: true, release: 1, inputs: [] }))
    )
    const writes: unknown[] = []
    await page.route('**/api/aip/agent/agent/evals', (r) => {
        if (r.request().method() === 'GET')
            return r.fulfill(
                ok({ name: '工单回归', version: 1, runs: [], cases: [], audit })
            )
        const body = r.request().postDataJSON()
        writes.push(body)
        return r.fulfill(ok({ ...body, version: 2, runs: [], audit }))
    })
    await button(page, '打开').click()
    await button(page, '评估').click()
    await chooseMapping(page, 'question')
    await button(page, '预览样本').click()
    await expect(button(page, '添加 1 条用例')).toBeVisible()
    const limit = page.getByRole('spinbutton', { name: '最多生成用例数' })
    await limit.fill('2')
    await limit.blur()
    await expect(button(page, '添加 1 条用例')).toHaveCount(0)
    await button(page, '预览样本').click()
    await button(page, '添加 1 条用例').click()
    expect(previews.at(-1)).toEqual({
        setId: set.id,
        setVersion: 2,
        bindings: source.bindings,
        expectedProperty: 'result',
        limit: 2,
    })
    await expect(page.getByLabel('测试问题')).toHaveCount(0)
    await expect(page.getByLabel('预期包含的文本')).toHaveCount(0)
    await button(page, '保存评估集').click()
    await expect(button(page, '运行评估')).toBeEnabled()
    expect(writes[0]).toMatchObject({
        cases: [{ source, question: '集合样本 1', expected: '' }],
    })
    await button(page, '运行评估').click()
    const dialog = page.getByRole('dialog', { name: '确认评估范围' })
    await expect(dialog).toContainText('question ← number')
    await expect(dialog).toContainText('预期输出 ← result')
    await expect(dialog).not.toContainText(source.fingerprint)
})

test('本轮显式选择可见的对象属性，核对检索到的对象详情', async ({ page }) => {
    await workspace(page)
    const tools = [
        {
            kind: 'OBJECT',
            refId: 'ticket',
            name: '工单查询',
            version: 0,
            description: '',
        },
    ]
    await page.route('**/api/aip/agent/agent/detail?*', (r) =>
        r.fulfill(
            ok({
                summary: published,
                definition: {
                    ...definition,
                    tools,
                    variables: [
                        ...definition.variables,
                        {
                            name: '已选工单',
                            kind: 'OBJECT_SET',
                            objectTypeId: 'ticket',
                            setId: 'tickets',
                            setVersion: 2,
                            description: '',
                            value: '',
                            visible: false,
                            outputFrom: '工单查询',
                            citationFrom: '工单查询',
                        },
                    ],
                },
            })
        )
    )
    const model = await ticketType(page)
    await page.route('**/api/object/instance/ticket/ticket1/detail', (r) =>
        r.fulfill(
            ok({
                instance: {
                    id: 'ticket1',
                    title: '工单一',
                    businessKey: 'A001',
                    properties: { number: '查看结果', secret: '不可显示' },
                    release: 1,
                    version: 2,
                    runId: '',
                    deletionCandidate: false,
                    audit,
                },
                definition: model,
                datasetId: '',
                revision: 0,
                readId: '',
                events: [],
            })
        )
    )
    const selections: unknown[] = []
    const fields: unknown[] = []
    await page.route('**/api/aip/agent/agent/run', (r) => {
        const body = r.request().postDataJSON()
        fields.push(body.objectFields)
        selections.push(body.objectSets)
        return r.fulfill(
            ok({
                requestId: body.requestId,
                answer:
                    selections.length === 1
                        ? '找到了两条工单，点击下方引用可以核对详情。'
                        : '本轮未选中工单。',
                objectSets: {
                    已选工单:
                        selections.length === 1 ? ['ticket1', 'ticket2'] : [],
                },
                steps: [],
                references: [],
                objectCitations:
                    selections.length === 1
                        ? [
                              {
                                  id: 'ticket1',
                                  typeId: 'ticket',
                                  kind: 'OBJECT',
                                  name: '工单查询',
                                  targets: ['已选工单'],
                                  title: '工单一',
                                  total: 2,
                              },
                              {
                                  id: 'ticket2',
                                  typeId: 'ticket',
                                  kind: 'OBJECT',
                                  name: '工单查询',
                                  targets: ['已选工单'],
                                  title: '工单二',
                                  total: 2,
                              },
                          ]
                        : [],
                variables: {},
                actionId: '',
                actionVersion: 0,
                parameters: {},
            })
        )
    })
    await button(page, '开始对话').click()
    await button(page, '如何退货？').click()
    await button(page, '发送').click()
    const combo = page.getByRole('dialog').getByRole('combobox')
    await expect(combo).toBeEnabled()
    await combo.press('ArrowDown')
    await expect(page.getByRole('option', { name: /私密/ })).toHaveCount(0)
    await page.getByRole('option', { name: /单号/ }).click()
    await combo.press('Escape')
    await button(page, '确认发送').click()
    await expect(page.getByText('已选工单 · 已选 2 个对象')).toBeVisible()
    await shot(page, 'object-selection')
    await button(page, '工单一').click()
    expect(fields).toEqual([{ 工单查询: ['number'] }])
    await expect(page.getByRole('dialog')).toContainText('查看结果')
    await expect(page.getByRole('dialog')).not.toContainText('不可显示')
    await expect(page.getByText('已选工单 · 已选 1 个对象')).toBeVisible()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    const ask = async (prompt: string) => {
        await page.getByLabel('当前问题').fill(prompt)
        await button(page, '发送').click()
        await button(page, '确认发送').click()
        await expect(page.getByText('已选工单 · 已选 0 个对象')).toBeVisible()
    }
    await ask('再次查询')
    await ask('空集合不应回退')
    await button(page, '清空对话').click()
    await ask('重置')
    expect(selections).toEqual([
        undefined,
        { 已选工单: ['ticket1'] },
        { 已选工单: [] },
        undefined,
    ])
})

test('保存助手评估集，核对并确认外发后对比同一评估集版本的两次运行', async ({
    page,
}) => {
    await workspace(page)
    const writes: unknown[] = []
    const check = {
        question: '如何申请退货？',
        expected: '提交申请',
        requiredTool: '查询规则',
        forbiddenTool: '办理退货',
        requireCitation: true,
    }
    const result = {
        status: 'PASSED',
        answerMatched: true,
        toolsMatched: true,
        citationMatched: true,
        elapsedMs: 120,
        modelCalls: 2,
        steps: ['OBJECT', 'MODEL'],
    }
    const run = {
        id: 'current',
        release: 1,
        version: 2,
        startedAt: audit.createTime,
        pricePerCall: 0.25,
        results: [result],
        audit,
    }
    const saved = {
        name: '售后入口',
        version: 2,
        cases: [check],
        runs: [],
        audit,
    }
    await page.route('**/api/aip/agent/agent/function?release=1', (r) =>
        r.fulfill(ok({ enabled: true, release: 1, inputs: [] }))
    )
    await page.route('**/api/aip/agent/agent/evals', (r) => {
        if (r.request().method() === 'GET')
            return r.fulfill(ok({ ...saved, version: 1, cases: [] }))
        writes.push(r.request().postDataJSON())
        return r.fulfill(ok(saved))
    })
    await page.route('**/api/aip/agent/agent/evals/run', (r) => {
        writes.push(r.request().postDataJSON())
        return r.fulfill(
            ok({
                ...saved,
                runs: [
                    run,
                    {
                        ...run,
                        release: 2,
                        id: 'previous',
                        results: [
                            {
                                ...result,
                                status: 'FAILED',
                                citationMatched: false,
                            },
                        ],
                    },
                    { ...run, release: 3, id: 'stale', version: 1 },
                ],
            })
        )
    })
    await button(page, '打开').click()
    await button(page, '评估').click()
    await button(page, '添加用例（0/8）').click()
    await page.getByLabel('测试问题').fill(check.question)
    await page.getByLabel('预期包含的文本').fill(check.expected)
    await page.getByLabel('必须调用的工具').fill(check.requiredTool)
    await page.getByLabel('禁止调用的工具').fill(check.forbiddenTool)
    await page.getByText('必须含引用').click()
    await expect(button(page, '运行评估')).toBeDisabled()
    await button(page, '保存评估集').click()
    await expect(button(page, '运行评估')).toBeEnabled()
    await page.getByLabel('每次模型调用的估算单价').fill('0.25')
    await button(page, '运行评估').click()
    const dialog = page.getByRole('dialog', { name: '确认评估范围' })
    await expect(dialog.getByText(check.question)).toBeVisible()
    await expect(dialog).not.toContainText('不可外发')
    expect(writes).toEqual([{ name: saved.name, version: 1, cases: [check] }])
    await button(page, '确认发送并运行').click()
    await expect(page.getByText('100%', { exact: true })).toBeVisible()
    expect(writes[1]).toEqual({
        version: 2,
        release: 1,
        confirmed: true,
        pricePerCall: 0.25,
    })
    await expect(
        page
            .getByRole('dialog', { name: '评估', exact: true })
            .getByText('0.5', { exact: true })
    ).toBeVisible()
    await page.getByRole('combobox', { name: '对照运行' }).press('Enter')
    await expect(page.getByRole('option', { name: /助手 V3/ })).toHaveCount(0)
    await page.getByRole('option', { name: /助手 V2/ }).click()
    await expect(page.getByText('引用条件 ×')).toBeVisible()
    await expect(page.getByText('0%', { exact: true })).toBeVisible()
    await page.getByText('引用条件 ×').hover()
    await expect(button(page, '调试对照用例 1 第 1 次')).toHaveCSS(
        'opacity',
        '1'
    )
    await shot(page, 'eval-compare')
    await page.getByText('指标面板', { exact: true }).click()
    await expect(page.getByText('各用例通过率')).toBeVisible()
    await shot(page, 'eval-metrics')
    await page
        .getByRole('button', { name: /对照用例 1 第 1 次 · 未通过/ })
        .click()
    await expect(
        page.getByRole('dialog', { name: '调试测试用例' })
    ).toContainText('此历史记录未保留执行链路')
})
test('只读访问助手评估时无法保存，未启用函数时不能运行', async ({ page }) => {
    await workspace(page, true)
    await page.route('**/api/aip/agent/agent/function?release=1', (r) =>
        r.fulfill(ok({ release: 1, enabled: false, inputs: [] }))
    )
    await page.route('**/api/aip/agent/agent/evals', (r) =>
        r.fulfill(
            ok({ version: 0, name: '', cases: [], runs: [], audit: null })
        )
    )
    await button(page, '打开').click()
    await button(page, '评估').click()
    await expect(page.getByText(/请先将此发布版启用/)).toBeVisible()
    await expect(button(page, '保存评估集')).toHaveCount(0)
    await expect(button(page, '运行评估')).toBeDisabled()
})

test('窄屏编辑助手评估集时保留未保存内容并阻止矛盾工具条件', async ({
    page,
}) => {
    await page.setViewportSize({ width: 980, height: 730 })
    await workspace(page)
    await page.route('**/api/aip/agent/agent/function?release=1', (r) =>
        r.fulfill(ok({ release: 1, enabled: true, inputs: [] }))
    )
    await page.route('**/api/aip/agent/agent/evals', (r) =>
        r.fulfill(
            ok({ version: 0, name: '', cases: [], runs: [], audit: null })
        )
    )
    await button(page, '打开').click()
    await button(page, '评估').click()
    await button(page, '添加用例（0/8）').click()
    await page.getByLabel('评估集名称').fill('用途检查')
    await page.getByLabel('测试问题').fill('能否退货？')
    await page.getByLabel('预期包含的文本').fill('可以')
    await page.getByLabel('必须调用的工具').fill('查询订单')
    await page.getByLabel('禁止调用的工具').fill('查询订单')
    await expect(button(page, '保存评估集')).toBeDisabled()
    await expect(page.getByText(/同一工具不能同时/)).toBeVisible()
    const modal = page.getByRole('dialog', { name: '评估', exact: true })
    await modal.getByRole('button', { name: '关闭此对话框' }).click()
    await page
        .getByRole('dialog', { name: '放弃修改' })
        .getByRole('button', { name: '取消' })
        .click()
    await expect(modal).toBeVisible()
    await expect(page.getByLabel('测试问题')).toHaveValue('能否退货？')
    await page.getByLabel('禁止调用的工具').fill('提交退货')
    await expect(button(page, '保存评估集')).toBeEnabled()
    await expect(button(page, '运行评估')).toBeDisabled()
})

test('批量录入后单例迭代，按用例序号与迭代调试，筛选保留且旧修订不显示当前问题', async ({
    page,
}) => {
    await workspace(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    const testCases = [
        {
            question: '能否换货？',
            expected: '可以',
            matchMode: 'EXACT',
            ignoreCase: true,
        },
        {
            question: '订单需要什么凭证？',
            expected: '发票',
            matchMode: 'ROUGE1',
            threshold: 0.8,
            toolOrder: ['查询凭证', '查询规则'],
        },
    ]
    const requestId = '85ee9962-9f21-4563-bc6c-5b55a2844991'
    const base = {
        requestId,
        caseNumber: 2,
        iteration: 1,
        status: 'FAILED',
        answerMatched: false,
        toolsMatched: true,
        citationMatched: true,
        elapsedMs: 350,
        modelCalls: 1,
        steps: ['MODEL'],
        score: 0.5,
    }
    const current = {
        id: 'new',
        release: 1,
        version: 2,
        startedAt: audit.createTime,
        audit,
        pricePerCall: 0,
        results: [
            base,
            {
                ...base,
                requestId: 'error',
                iteration: 2,
                status: 'ERROR',
                score: null,
                errorCode: 'MODEL_UNAVAILABLE',
            },
        ],
    }
    const saved = {
        name: '售后',
        version: 2,
        audit,
        cases: testCases,
        runs: [],
    }
    let submitted: unknown, execution: unknown
    await page.route('**/api/aip/agent/agent/function?release=1', (r) =>
        r.fulfill(ok({ enabled: true, release: 1, inputs: [] }))
    )
    await page.route('**/api/aip/agent/agent/evals', (r) => {
        if (r.request().method() === 'GET')
            return r.fulfill(ok({ ...saved, version: 1, cases: [] }))
        submitted = r.request().postDataJSON()
        return r.fulfill(ok(saved))
    })
    await page.route('**/api/aip/agent/agent/evals/run', (r) => {
        execution = r.request().postDataJSON()
        return r.fulfill(
            ok({
                ...saved,
                runs: [
                    current,
                    {
                        ...current,
                        id: 'compare',
                        release: 3,
                        results: [
                            { ...base, caseNumber: 1, score: 0.12 },
                            {
                                ...base,
                                caseNumber: 1,
                                iteration: 2,
                                elapsedMs: 450,
                                status: 'PASSED',
                                answerMatched: true,
                                score: null,
                            },
                            {
                                ...base,
                                iteration: 2,
                                score: 0.93,
                                status: 'PASSED',
                                answerMatched: true,
                            },
                        ],
                    },
                    { ...current, id: 'old', release: 2, version: 1 },
                ],
            })
        )
    })
    await page.route(
        '**/api/aip/agent/agent/runs/' + requestId + '/trace',
        (r) =>
            r.fulfill(
                ok({
                    requestId,
                    release: 1,
                    status: 'SUCCEEDED',
                    elapsedMs: 350,
                    spans: [
                        {
                            id: 1,
                            parentId: 0,
                            name: '工单助手',
                            kind: 'AGENT',
                            startMs: 0,
                            elapsedMs: 350,
                            status: 'SUCCEEDED',
                            errorCode: '',
                            inputs: ['question'],
                            output: '答复 2 字',
                            page: 0,
                        },
                        {
                            id: 2,
                            parentId: 1,
                            name: '模型处理凭证',
                            kind: 'MODEL',
                            startMs: 20,
                            elapsedMs: 310,
                            status: 'SUCCEEDED',
                            errorCode: '',
                            inputs: ['question'],
                            output: '答复 2 字',
                            page: 0,
                            inputTokens: 25,
                            outputTokens: 2,
                        },
                    ],
                })
            )
    )
    await button(page, '打开').click()
    await button(page, '评估').click()
    await button(page, '批量录入').click()
    await page.getByLabel('测试用例 JSON').fill('[]')
    await button(page, '追加用例').click()
    await expect(page.getByText(/请输入 1 至 8 条/)).toBeVisible()
    await page.getByLabel('测试用例 JSON').fill(JSON.stringify(testCases))
    await button(page, '追加用例').click()
    await expect(page.getByLabel('测试问题')).toHaveValue(testCases[0].question)
    await page.getByRole('button', { name: /用例 2.*订单需要/ }).click()
    await expect(page.getByLabel('完整调用顺序')).toHaveValue(
        '查询凭证\n查询规则'
    )
    await button(page, '保存评估集').click()
    await expect(button(page, '运行此用例')).toBeEnabled()
    expect(submitted).toMatchObject({ cases: testCases })
    const count = page.getByRole('spinbutton', { name: '每个用例运行次数' })
    await count.fill('2')
    await count.blur()
    await shot(page, 'eval-suite')
    await button(page, '运行此用例').click()
    const confirm = page.getByRole('dialog', { name: '确认评估范围' })
    await expect(confirm).toContainText(testCases[1].question)
    await expect(confirm).not.toContainText(testCases[0].question)
    await button(page, '确认发送并运行').click()
    await expect(page.getByText('MODEL_UNAVAILABLE')).toBeVisible()
    expect(execution).toMatchObject({
        caseNumber: 2,
        iterations: 2,
        version: 2,
        release: 1,
    })
    await page.getByRole('combobox', { name: '对照运行' }).press('Enter')
    await page.getByRole('option', { name: /助手 V3/ }).click()
    await expect(page.getByText('本次未运行')).toBeVisible()
    await expect(page.getByText('实测 0.93')).toBeVisible()
    await expect(page.getByText('实测 0.12')).toHaveCount(0)
    await expect(page.getByText('50%', { exact: true })).toBeVisible()
    const missing = page.getByText(/仅在对照中执行的 2 条/)
    await expect(missing).toBeVisible()
    await page.getByText('指标面板', { exact: true }).click()
    await expect(missing).toHaveCount(0)
    const dashboard = page.getByRole('region', { name: '指标面板' })
    await expect(dashboard.getByText('50%', { exact: true })).toBeVisible()
    await expect(dashboard).toContainText('1 / 2 通过 · 350–450 ms')
    await page.getByText('测试用例', { exact: true }).click()
    await expect(missing).toBeVisible()
    await page.getByText('未通过 1', { exact: true }).click()
    await expect(page.getByText('MODEL_UNAVAILABLE')).toHaveCount(0)
    await page.getByText('用例 2 · 第 1 次', { exact: true }).dblclick()
    const debug = page.getByRole('dialog', { name: '调试测试用例' })
    await expect(
        debug.getByText('模型处理凭证', { exact: true }).first()
    ).toBeVisible()
    await shot(page, 'eval-trace')
    await debug.getByText('评估器', { exact: true }).click()
    await expect(debug).toContainText('F1 ≥ 0.8')
    await expect(debug).toContainText('实测值 0.5')
    await expect(debug).toContainText('查询凭证 → 查询规则')
    await shot(page, 'eval-evaluator')
    await debug.getByText('测试函数', { exact: true }).click()
    await expect(debug).toContainText(testCases[1].question)
    await debug.getByText('执行链路', { exact: true }).click()
    await expect(
        debug.getByText('模型处理凭证', { exact: true }).first()
    ).toBeVisible()
    await button(page, '返回运行结果').click()
    await expect(page.getByText('MODEL_UNAVAILABLE')).toHaveCount(0)
    await page.getByRole('button', { name: /助手 V2.*评估集 V1/ }).click()
    await expect(page.getByText('旧修订未保留问题').first()).toBeVisible()
    await expect(page.getByText(testCases[1].question)).toHaveCount(0)
    await expect(page.getByText('工具条件 ✓')).toHaveCount(0)
    let sent = 0
    await page.route('**/api/aip/agent/agent/evals/run', (r) => {
        sent++
        return r.fulfill({ status: 504 })
    })
    await button(page, '运行评估').click()
    await button(page, '确认发送并运行').click()
    await expect(page.getByText(/请先刷新运行历史/)).toBeVisible()
    await button(page, '刷新运行历史').click()
    await expect(page.getByText(/暂无运行。请先启用/)).toBeVisible()
    expect(sent).toBe(1)
})

test('只检查工具和指定知识页，变更引用时清除页码', async ({ page }) => {
    await workspace(page)
    const refId = '8853b222-59c3-49ae-93b4-eb2775a55671'
    await page.route('**/api/aip/agent/agent/function?release=1', (r) =>
        r.fulfill(ok({ release: 1, enabled: true, inputs: [] }))
    )
    const blank = { name: '知识引用', version: 1, cases: [], runs: [], audit }
    let saved: unknown
    await page.route('**/api/aip/agent/agent/evals', (r) => {
        if (r.request().method() === 'GET') return r.fulfill(ok(blank))
        const body = r.request().postDataJSON()
        saved = body
        return r.fulfill(ok({ ...blank, version: 2, cases: body.cases }))
    })
    await page.route('**/api/aip/agent/agent/detail?*', (r) =>
        r.fulfill(
            ok({
                summary: {
                    id: 'agent',
                    name: definition.name,
                    description: '',
                    avatar: '',
                    version: 1,
                    release: 1,
                    changed: false,
                    note: '',
                    audit,
                },
                definition: {
                    ...definition,
                    references: [{ id: refId, release: 5 }],
                },
            })
        )
    )
    await page.route('**/api/wiki/article/' + refId + '/detail?*', (r) =>
        r.fulfill(ok({ summary: { title: '退货条例' } }))
    )
    await button(page, '打开').click()
    await button(page, '评估').click()
    await button(page, '添加用例（0/8）').click()
    await page.getByLabel('测试问题').fill('退货期限？')
    await page.getByRole('combobox', { name: '文本评估器' }).press('Enter')
    await page.getByRole('option', { name: '仅检查工具或引用' }).click()
    await expect(button(page, '保存评估集')).toBeDisabled()
    await page.getByText('必须含引用').click()
    await page.getByRole('combobox', { name: '指定知识' }).press('Enter')
    await page.getByRole('option', { name: /退货条例/ }).click()
    await page.getByRole('spinbutton', { name: /PDF 页码/ }).fill('12')
    await page.getByText('必须含引用').click()
    await expect(button(page, '保存评估集')).toBeDisabled()
    await page.getByText('必须含引用').click()
    await page.getByRole('combobox', { name: '指定知识' }).press('Enter')
    await page.getByRole('option', { name: /退货条例/ }).click()
    await expect(
        page.getByRole('spinbutton', { name: /PDF 页码/ })
    ).toHaveValue('0')
    await page.getByRole('spinbutton', { name: /PDF 页码/ }).fill('4')
    await button(page, '保存评估集').click()
    await expect(button(page, '运行评估')).toBeEnabled()
    expect(saved).toMatchObject({
        cases: [
            {
                question: '退货期限？',
                expected: '',
                matchMode: 'NONE',
                requireCitation: true,
                citationId: refId,
                citationPage: 4,
            },
        ],
    })
})

test('运行监控按需加载 Trace，定位失败、检索、耗时和旧运行', async ({
    page,
}) => {
    await workspace(page)
    let reads = 0
    const run = {
        requestId: 'run-a',
        release: 1,
        status: 'FAILED',
        elapsedMs: 1423,
        steps: [],
        audit,
    }
    await page.route('**/api/aip/agent/agent/runs?*', (r) =>
        r.fulfill(ok({ items: [run], total: 1 }))
    )
    const span = (
        id: number,
        parentId: number,
        kind: string,
        name: string,
        startMs: number,
        elapsedMs: number,
        failed = false
    ) => ({
        id,
        parentId,
        kind,
        name,
        startMs,
        elapsedMs,
        status: failed ? 'FAILED' : 'SUCCEEDED',
        errorCode: failed ? 'AGENT_REPLY' : '',
        page: 0,
        inputs: [],
        output: '',
    })
    const spans = [
        span(1, 0, 'AGENT', '助手调用', 0, 1423, true),
        span(2, 1, 'CONTEXT', '准备上下文', 1, 31),
        {
            ...span(3, 2, 'WIKI', '知识 1', 3, 25),
            page: 8,
            inputs: ['question'],
            output: '版本 3，摘录 628 字符',
        },
        span(4, 1, 'MODEL_SETUP', '准备模型连接', 35, 2),
        span(5, 1, 'ROUND', '第 1 轮', 37, 869),
        span(6, 5, 'CHECK', '外发前复核', 37, 0),
        {
            ...span(7, 5, 'MODEL', '订单分类模型', 39, 783),
            inputTokens: 420,
            outputTokens: 37,
            inputs: ['question', 'knowledge1'],
            output: '工具请求',
        },
        span(8, 5, 'OBJECT', '查询订单', 822, 83),
        span(9, 1, 'ROUND', '第 2 轮', 906, 517, true),
        span(10, 9, 'CHECK', '外发前复核', 906, 2),
        {
            ...span(11, 9, 'MODEL', '订单分类模型', 908, 515, true),
            inputs: ['question', 'knowledge1', 'result1'],
            inputTokens: 602,
            outputTokens: 13,
        },
    ]
    await page.route('**/api/aip/agent/agent/runs/run-a/trace', (r) => {
        reads++
        if (reads === 2)
            return r.fulfill({
                status: 503,
                json: { code: 503, msg: '读取失败' },
            })
        if (reads === 4)
            return r.fulfill({
                status: 403,
                json: { code: 403, msg: '无权限' },
            })
        return r.fulfill(ok({ ...run, spans: reads === 1 ? spans : [] }))
    })
    await button(page, '打开').click()
    await button(page, '监控').click()
    await page.locator('summary').filter({ hasText: '1423 ms' }).click()
    expect(reads).toBe(0)
    await button(page, '查看执行链路').click()
    const dialog = page.getByRole('dialog', { name: '执行链路', exact: true })
    const detail = dialog.getByLabel('执行段详情')
    await expect(detail).toContainText('AGENT_REPLY')
    await expect(detail).toContainText('602')
    await expect(dialog.getByText('1,022')).toBeVisible()
    await page.setViewportSize({ width: 1440, height: 960 })
    await shot(page, 'trace-waterfall')
    await button(page, '最慢步骤').click()
    await expect(detail).toContainText('783 ms')
    await dialog.getByLabel('搜索执行段').fill('知识')
    await expect(detail).toContainText('第 8 页')
    await detail.getByRole('button', { name: /准备上下文/ }).click()
    await expect(detail).toContainText('执行段详情 · #2')
    await dialog.getByText('仅失败').click()
    await expect(dialog.getByRole('button', { name: /查询订单/ })).toHaveCount(
        0
    )
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(detail).toContainText('AGENT_REPLY')
    await shot(page, 'trace-narrow')
    await dialog.getByRole('button', { name: '刷新' }).click()
    await expect(
        dialog.getByRole('button', { name: '重试', exact: true })
    ).toBeVisible()
    await expect(detail).toHaveCount(0)
    await button(page, '重试').click()
    await expect(dialog.getByText(/没有可用的执行链路/)).toBeVisible()
    await dialog.getByRole('button', { name: '刷新' }).click()
    await expect(dialog).toHaveCount(0)
    await expect(button(page, '打开')).toBeVisible()
})
