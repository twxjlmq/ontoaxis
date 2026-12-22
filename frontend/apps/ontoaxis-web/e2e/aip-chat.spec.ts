import { test, expect, type Page } from './fixtures/browser'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
async function workspace(
    page: Page,
    readOnly = false,
    answer = '以合同约定为准'
) {
    await mockWorkspace(page.context())
    const path = '/aip/chat'
    const operations = ['create', 'delete', 'execute'].map(
        (name, sortOrder) => ({
            name,
            sortOrder,
            operationTypeId: name,
            operationCode: name,
            enabled: true,
            permissionCode: 'aip:chat:' + name,
        })
    )
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'aip:chat:read',
                'wiki:article:read',
                ...(readOnly
                    ? []
                    : [
                          'system:llm-provider:execute',
                          'wiki:article:create',
                          'object:type:read',
                          'object:instance:read',
                          'object:set:read',
                          'object:link:read',
                          'object:action:read',
                          'object:action:execute',
                          'logic:function:read',
                          'logic:function:execute',
                          ...operations.map((o) => o.permissionCode),
                      ]),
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
                        id: 'sessions',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: '智能助手',
                        icon: 'lucide:message-circle',
                        enabled: true,
                        sortOrder: 1,
                        routePath: path,
                        operations,
                        accessPermissionCode: 'aip:chat:read',
                    },
                    {
                        id: 'wiki',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        name: '知识库',
                        icon: 'lucide:book',
                        enabled: true,
                        sortOrder: 2,
                        routePath: '/wiki/articles',
                        accessPermissionCode: 'wiki:article:read',
                        operations: [
                            {
                                ...operations[0],
                                permissionCode: 'wiki:article:create',
                            },
                        ],
                    },
                ])
            )
        )
    )
    const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
    let summary = { id: 'session', title: '跟进进度', version: 1, audit }
    const source = {
        id: 'term',
        release: 2,
        title: '订单延期',
        source: '履约手册',
        topic: '订单',
    }
    const messages: unknown[] = []
    const asks: unknown[] = []
    let removed = false
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(
            ok([
                {
                    name: '本地演示',
                    id: 'provider',
                    version: 5,
                    models: ['model-v1'],
                },
            ])
        )
    )
    await page.route('**/api/wiki/article/list?*', (r) => {
        expect(new URL(r.request().url()).searchParams.get('published')).toBe(
            'true'
        )
        return r.fulfill(ok({ items: [source], total: 1 }))
    })
    await page.route('**/api/aip/chat/**', (r) => {
        const request = r.request()
        const action = new URL(request.url()).pathname.split('/').at(-1)
        if (action === 'list')
            return r.fulfill(
                ok({ items: removed ? [] : [summary], total: removed ? 0 : 1 })
            )
        if (action === 'create')
            summary = { ...summary, title: request.postDataJSON().title }
        if (action === 'delete') {
            removed = true
            return r.fulfill({ json: { code: 200, msg: '成功' } })
        }
        if (action === 'ask') {
            const input = request.postDataJSON()
            asks.push(input)
            summary = { ...summary, version: summary.version + 1 }
            messages.push({
                id: String(summary.version),
                question: input.question,
                answer: input.model ? '<script>模型文本</script>' : answer,
                model: input.model,
                status: input.model ? 'MODEL' : 'SEARCH',
                citations: [source],
                audit,
            })
        }
        if (readOnly)
            messages.push({
                id: 'removed',
                question: '不应显示',
                answer: '隐藏答案',
                status: 'UNAVAILABLE',
                model: '',
                citations: [],
                audit,
            })
        return r.fulfill(ok({ summary, messages }))
    })
    await page.goto(path)
    return asks
}
function button(page: Page, name: string) {
    return page.getByRole('button', { name, exact: true })
}
async function shot(page: Page, name: string) {
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
            fullPage: true,
        })
}
test('本地检索引用与模型发送确认，取消不执行，删除会话', async ({ page }) => {
    const asks = await workspace(page)
    await button(page, '新建会话').click()
    await page.getByLabel('会话标题').fill('订单风险')
    await button(page, '创建').click()
    await page.getByLabel('问题', { exact: true }).fill('什么是延期')
    await page.getByLabel('知识检索词').fill('延期')
    await button(page, '发送').click()
    await expect(page.getByText('以合同约定为准')).toBeVisible()
    expect(asks).toEqual([
        {
            version: 1,
            keyword: '延期',
            question: '什么是延期',
            model: '',
            providerId: '',
            providerVersion: 0,
            confirmed: false,
            references: [],
        },
    ])
    await page.getByRole('combobox', { name: '回答方式' }).click()
    await page.getByRole('option', { name: /model-v1/ }).click()
    await button(page, '添加知识').click()
    await button(page, '订单 / 订单延期 · V2').click()
    await page.getByLabel('问题', { exact: true }).fill('如何计算延期天数')
    await button(page, '发送').click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('订单延期 · V2')).toBeVisible()
    await shot(page, 'confirm')
    await button(page, '取消').click()
    await expect(dialog).toHaveCount(0)
    expect(asks).toHaveLength(1)
    await button(page, '发送').click()
    await button(page, '确认发送').click()
    await expect(page.getByText('<script>模型文本</script>')).toBeVisible()
    expect(asks[1]).toEqual({
        version: 2,
        keyword: '',
        question: '如何计算延期天数',
        model: 'model-v1',
        providerId: 'provider',
        providerVersion: 5,
        confirmed: true,
        references: [{ id: 'term', release: 2 }],
    })
    await shot(page, 'dialogue')
    const next = page.waitForEvent('popup')
    await button(page, '订单延期 · V2').first().click()
    const popup = await next
    await expect(popup).toHaveURL(/wiki\/articles.*id=term.*release=2/)
    await popup.close()
    await button(page, '删除会话').click()
    await button(page, '确认删除').click()
    await expect(page.getByText('暂无匹配的会话')).toBeVisible()
})
test('窄屏只读会话，失效来源不显示原始问答', async ({ page }) => {
    await page.setViewportSize({ width: 720, height: 920 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await workspace(page, true)
    await page.getByRole('button', { name: /跟进进度/ }).click()
    await expect(page.getByText(/这轮对话暂时不可用/)).toBeVisible()
    await expect(page.getByText('隐藏答案')).toHaveCount(0)
    await expect(button(page, '发送')).toHaveCount(0)
    await expect(button(page, '删除会话')).toHaveCount(0)
    await expect(button(page, '工具')).toHaveCount(0)
    await shot(page, 'readonly')
})
test('会话工具：提取检索词、自关联查询、函数绑定指定范围的对象集合', async ({
    page,
}) => {
    const asks = await workspace(page)
    const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
    const type = {
        id: 'orders',
        name: '订单',
        code: 'orders',
        version: 1,
        publishedVersion: 1,
        status: 'ACTIVE',
        visibility: 'NORMAL',
        description: '',
        owner: '小林',
        color: '',
        icon: '',
        audit,
    }
    const link = {
        id: 'related',
        sourceTypeName: '订单',
        targetTypeName: '订单',
        version: 1,
        audit,
        definition: {
            code: 'related',
            forwardName: '替换',
            reverseName: '被替换',
            description: '',
            sourceTypeId: type.id,
            targetTypeId: type.id,
            cardinality: 'ONE_TO_ONE',
            mode: 'FOREIGN_KEY',
            sourceField: 'id',
            targetField: 'replacement',
            datasetId: '',
            revision: 0,
            attributes: {},
        },
    }
    const summary = {
        id: 'count',
        name: '订单数量',
        code: 'count',
        version: 1,
        release: 1,
        owner: '小林',
        changed: false,
        description: '',
        audit,
    }
    const definition = {
        ...summary,
        inputs: [
            {
                name: 'orders',
                description: '订单',
                type: 'OBJECT_SET',
                typeId: type.id,
            },
            { name: 'region', description: '区域', type: 'STRING' },
        ],
        blocks: [],
        tests: [],
        outputType: 'NUMBER',
    }
    const single = (item: unknown) => ok({ items: [item], total: 1 })
    await page.route('**/api/object/instance/types?*', (r) =>
        r.fulfill(single(type))
    )
    await page.route('**/api/object/link/list?*', (r) =>
        r.fulfill(single(link))
    )
    await page.route('**/api/logic/function/list?*', (r) =>
        r.fulfill(single(summary))
    )
    await page.route('**/api/logic/function/count/detail?release=1', (r) =>
        r.fulfill(ok({ summary, definition }))
    )
    const scope = {
        search: '北京',
        page: 1,
        pageSize: 20,
        sort: '',
        descending: false,
        filters: [],
    }
    const saved = {
        id: 'set1',
        name: '指定订单',
        version: 2,
        typeId: type.id,
        description: '',
        kind: 'STATIC',
        audit,
    }
    const limited = {
        ...scope,
        search: '',
        expression: [
            { operator: 'MATCH', search: '', filters: [], ids: ['order'] },
        ],
        keyword: '',
    }
    await page.route('**/api/object/set/list?*', (r) =>
        r.fulfill(single(saved))
    )
    await page.route('**/api/object/set/set1/detail?version=2', (r) =>
        r.fulfill(ok({ summary: saved, query: limited, ids: ['order'] }))
    )
    let expectedSet: unknown = scope
    await page.route('**/api/aip/chat/session/objects/orders', (r) => {
        expect(r.request().postDataJSON()).toEqual(scope)
        return r.fulfill(
            single({
                id: 'order',
                title: '北京订单',
                businessKey: 'A001',
                properties: { name: '小林' },
            })
        )
    })
    await page.route('**/api/aip/chat/session/links/related', (r) => {
        expect(r.request().postDataJSON()).toEqual({
            objectId: '',
            page: 1,
            pageSize: 20,
        })
        return r.fulfill(
            single({
                id: 'rel',
                sourceTitle: '北京订单',
                targetTitle: '旧订单',
                forwardName: '替换',
                properties: {},
            })
        )
    })
    await page.route('**/api/aip/chat/session/function/count', (r) => {
        expect(r.request().postDataJSON()).toEqual({
            release: 1,
            inputs: { region: '北区' },
            objectSets: { orders: expectedSet },
        })
        return r.fulfill(
            ok({
                value: '124',
                run: { elapsedUs: 100, id: 'logic1', status: 'SUCCEEDED' },
            })
        )
    })
    await page.getByRole('button', { name: /跟进进度/ }).click()
    await button(page, '工具').click()
    await button(page, '订单 · orders').click()
    await page
        .getByPlaceholder('例如，帮我查找包含北京的订单')
        .fill('帮我查找包含北京的订单')
    await expect(page.getByPlaceholder('留空查询全部可见对象')).toHaveValue(
        '北京'
    )
    await button(page, '查询对象').click()
    await page.getByText('北京订单 · A001').click()
    await expect(page.locator('dd').getByText('小林')).toBeVisible()
    await page.getByText('关联查询', { exact: true }).click()
    await button(page, '替换 · 订单 → 订单').click()
    await expect(page.getByText('指定对象（任一端）')).toBeVisible()
    await expect(page.getByText('指定目标对象')).toHaveCount(0)
    await button(page, '查询关联').click()
    await expect(page.getByText('北京订单 → 替换 → 旧订单')).toBeVisible()
    await page.getByText('运行函数', { exact: true }).click()
    await button(page, '订单数量 · count').click()
    await page.getByPlaceholder('输入文本').fill('北区')
    await expect(button(page, '执行函数')).toBeDisabled()
    await page.getByText('关键词筛选').click()
    await page.getByPlaceholder('输入对象检索词').fill('北京')
    await button(page, '执行函数').click()
    await expect(page.locator('pre').getByText('124')).toBeVisible()
    await expect(button(page, '沉淀为知识')).toBeVisible()
    await shot(page, 'tools')
    await page.getByPlaceholder('输入对象检索词').fill('厦门')
    await expect(page.locator('pre').getByText('124')).toHaveCount(0)
    await page.getByText('已保存的集合', { exact: true }).click()
    await expect(button(page, '执行函数')).toBeDisabled()
    await page.getByRole('combobox', { name: '选择对象集合' }).click()
    await page.getByRole('option', { name: '指定订单 · 静态集合' }).click()
    expectedSet = limited
    await button(page, '执行函数').click()
    await expect(page.locator('pre').getByText('124')).toBeVisible()
    expect(asks).toEqual([])
})
test('动作建议只显式填入可编辑字段，修改后重新预览，确认提交原建议并查询审批结果', async ({
    page,
}) => {
    const asks = await workspace(
        page,
        false,
        'number=ABC\nrequestId=ignored\nreviewer=ignored'
    )
    const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
    const summary = {
        id: 'ticket',
        owner: '小林',
        version: 1,
        publishedVersion: 1,
        name: '工单',
        code: 'Ticket',
        description: '',
        status: 'ACTIVE',
        visibility: 'NORMAL',
        icon: '',
        color: '',
        audit,
    }
    const field = {
        code: 'number',
        name: '编号',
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
        ...summary,
        pluralName: '工单',
        identity: ['number'],
        titleProperty: 'number',
        deprecationReason: '',
        deprecationDate: '',
        replacementId: '',
        datasetId: '',
        revision: 0,
        properties: [field],
    }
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
            reviewer: 'reviewer',
        },
    }
    await page.route('**/api/object/instance/ticket/schema?release=0', (r) =>
        r.fulfill(
            ok({
                operations: [],
                editable: [],
                protectedType: false,
                searchable: [],
                masked: [],
                summary,
                definition,
                release: 1,
                versions: [],
                references: [],
            })
        )
    )
    await page.route('**/api/object/action/available?*', (r) =>
        r.fulfill(ok({ items: [action], total: 1 }))
    )
    const changes = (number: string) => ({
        objectId: 'ticket1',
        objectVersion: 1,
        linkId: '',
        before: {},
        after: { number },
    })
    const previews: unknown[] = [],
        confirmations: unknown[] = []
    const run = {
        id: 'run',
        actionId: 'create',
        name: '新建工单',
        version: 2,
        status: 'PENDING',
        message: '待主管审批',
        audit,
    }
    await page.route('**/api/aip/chat/session/action/create/preview', (r) => {
        const proposal = r.request().postDataJSON()
        previews.push(proposal)
        return r.fulfill(
            ok({
                token: 'token-' + previews.length,
                expiresAt: new Date(
                    Date.now() + (previews.length === 1 ? -1000 : 300000)
                ).toISOString(),
                result: changes(proposal.request.values.number),
            })
        )
    })
    await page.route('**/api/aip/chat/session/action/create/confirm', (r) => {
        const payload = r.request().postDataJSON()
        confirmations.push(payload)
        run.id = payload.proposal.request.requestId
        return r.fulfill(ok(run))
    })
    await page.route('**/api/object/action/runs/*', (r) =>
        r.fulfill(
            ok({
                ...run,
                status: 'SUCCEEDED',
                message: '审批通过后执行成功',
                result: changes('ABC-2'),
            })
        )
    )
    await page.getByRole('button', { name: /跟进进度/ }).click()
    await page.getByLabel('问题', { exact: true }).fill('应如何处理延迟？')
    await button(page, '发送').click()
    await button(page, '发起动作建议').click()
    await button(page, '新建工单 · 工单 · V2').click()
    await button(page, '填写参数').click()
    const number = page.getByRole('textbox', { name: '编号' })
    await expect(number).toHaveValue('')
    await button(page, '填入并核对').click()
    await expect(number).toHaveValue('ABC')
    expect(previews).toHaveLength(0)
    await button(page, '预览变更').click()
    await expect(button(page, '提交审批')).toBeDisabled()
    await expect(page.getByText(/预览已失效/)).toBeVisible()
    expect(confirmations).toHaveLength(0)
    await button(page, '上一步').click()
    await number.fill('ABC-2')
    await button(page, '预览变更').click()
    await expect(page.getByText('ABC-2', { exact: true })).toBeVisible()
    expect(previews).toHaveLength(2)
    expect(previews[1]).toMatchObject({
        request: {
            version: 2,
            values: { number: 'ABC-2' },
            requestId: expect.stringMatching(/^[0-9a-f-]{36}$/),
        },
        references: [{ id: 'term', release: 2 }],
    })
    expect(confirmations).toHaveLength(0)
    await shot(page, 'proposal')
    await button(page, '提交审批').click()
    await expect(page.getByText('待主管审批')).toBeVisible()
    expect(confirmations).toEqual([
        { token: 'token-2', confirmed: true, proposal: previews[1] },
    ])
    await button(page, '查询结果').click()
    await expect(page.getByText('审批通过后执行成功')).toBeVisible()
    await expect(
        page.getByRole('dialog').getByRole('button', { name: '沉淀为知识' })
    ).toBeVisible()
    expect(asks).toHaveLength(1)
})
test('从单条答复沉淀知识，只向模型发送核对过的来源', async ({ page }) => {
    await workspace(page)
    const requests: unknown[] = []
    await page.route('**/api/wiki/article/topics', (r) =>
        r.fulfill(ok(['订单']))
    )
    await page.route('**/api/wiki/article/source', (r) => {
        expect(r.request().postDataJSON()).toEqual({
            kind: 'CHAT',
            sourceId: '2',
            text: '',
        })
        return r.fulfill(ok({ excerpt: '核对本轮问答摘录', version: 3 }))
    })
    await page.route('**/api/wiki/article/candidate', (r) => {
        const body = r.request().postDataJSON()
        requests.push(body)
        const { title, topic, category } = body
        return r.fulfill(
            ok({
                duplicate: false,
                article: {
                    summary: {
                        title,
                        topic,
                        category,
                        id: 'new',
                        status: 'DRAFT',
                        version: 1,
                        release: 0,
                        comment: '',
                        audit: {
                            creator: '小林',
                            createTime: '2026-12-19T10:00:00+08:00',
                        },
                    },
                    definition: {
                        title,
                        topic,
                        category,
                        body: '待核对草稿',
                        scope: '',
                        source: '会话答复',
                        validFrom: '',
                        validUntil: '',
                        aliases: [],
                        references: [],
                    },
                },
            })
        )
    })
    await page.getByRole('button', { name: /跟进进度/ }).click()
    await page.getByLabel('问题', { exact: true }).fill('如何跟进订单？')
    await button(page, '发送').click()
    await button(page, '沉淀为知识').click()
    await page.getByRole('dialog').getByRole('combobox').first().click()
    await page.getByRole('option', { name: '订单', exact: true }).click()
    await page.getByRole('combobox', { name: /提炼方式/ }).click()
    await page.getByRole('option', { name: /model-v1/ }).click()
    await button(page, '预览来源').click()
    await expect(page.getByText('核对本轮问答摘录')).toBeVisible()
    expect(requests).toHaveLength(0)
    await button(page, '确认发送并生成草稿').click()
    await expect(page.getByText('待核对草稿')).toBeVisible()
    expect(requests).toEqual([
        {
            kind: 'CHAT',
            sourceId: '2',
            sourceVersion: 3,
            text: '',
            title: '如何跟进订单？',
            category: 'FAQ',
            topic: '订单',
            notes: '',
            providerId: 'provider',
            providerVersion: 5,
            model: 'model-v1',
            confirmed: true,
        },
    ])
})
