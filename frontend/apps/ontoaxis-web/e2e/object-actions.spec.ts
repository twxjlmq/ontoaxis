import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

async function capture(page: Page, name: string) {
    if (process.env.ONTOAXIS_ACTION_SCREENSHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
const audit = { creator: '小林', createTime: '2026-12-18T02:00:00Z' }
const summary = {
    name: '工单',
    code: 'Ticket',
    status: 'ACTIVE',
    visibility: 'NORMAL',
    id: 'ticket',
    icon: 'lucide:box',
    color: '#2463EB',
    description: '',
    owner: '小林',
    version: 1,
    publishedVersion: 1,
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
    properties: [
        field,
        {
            ...field,
            name: '进度',
            code: 'status',
            type: 'ENUM',
            options: ['待处理', '已完成'],
        },
    ],
}
const item = {
    id: 'ticket1',
    businessKey: '单号123',
    title: '单号123',
    properties: { number: '单号123', status: '待处理' },
    release: 1,
    version: 3,
    runId: '',
    deletionCandidate: false,
    audit,
}
const actions = ['EDIT', 'CREATE', 'DELETE', 'LINK', 'UNLINK'].map(
    (effect, i) => ({
        id: 'a' + i,
        typeName: '工单',
        version: 2,
        audit,
        definition: {
            effect,
            name: [
                '完成工单',
                '新建工单',
                '删除工单',
                '建立相关工单',
                '解除相关工单',
            ][i],
            code: effect,
            description: '',
            status: 'ACTIVE',
            typeId: 'ticket',
            linkTypeId: i >= 3 ? 'link1' : '',
            parameters:
                i === 0 ? ['status'] : i === 1 ? ['number', 'status'] : [],
            required:
                i === 0 ? ['status'] : i === 1 ? ['number', 'status'] : [],
            defaults: i === 1 ? { status: '待处理' } : {},
            conditionField: '',
            conditionValue: '',
            reviewer: i === 2 ? 'reviewer' : '',
        },
    })
)
async function workspace(page: Page, readOnly = false) {
    await configurationWorkspace(page, readOnly, true)
    const writes: string[] = []
    const result = {
        objectId: 'ticket1',
        objectVersion: 4,
        linkId: '',
        before: { status: '待处理' },
        after: { status: '已完成' },
    }
    const run = {
        id: 'r1',
        name: '完成工单',
        actionId: 'a0',
        version: 2,
        status: 'SUCCEEDED',
        message: '操作成功',
        result,
        audit,
    }
    const review = {
        id: 'r1',
        name: '完成工单',
        applicant: '李明',
        executionMessage: '',
        status: 'PENDING',
        comment: '',
        createTime: audit.createTime,
        summary: '工单进度变更',
        canDecide: true,
        executionStatus: 'PENDING',
    }
    await page.route('**/api/{object,automation}/**', async (route) => {
        const request = route.request()
        const routePath = new URL(request.url()).pathname.slice('/api/'.length)
        const reply = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        const list = (items: unknown[]) =>
            reply({ items, total: items.length, page: 1, pageSize: 20 })
        if (request.method() === 'POST')
            writes.push(routePath + ' ' + request.postData())
        switch (routePath) {
            case 'object/type/list':
            case 'object/instance/types':
                return list([summary])
            case 'object/instance/ticket/schema':
                return reply({
                    summary,
                    definition,
                    operations: [],
                    editable: [],
                    protectedType: false,
                    searchable: definition.properties.map((p) => p.code),
                    masked: [],
                })
            case 'object/type/ticket/detail':
                return reply({
                    summary,
                    definition,
                    release: 1,
                    references: [],
                    versions: [],
                })
            case 'object/instance/ticket/query':
                return list([item])
            case 'object/instance/ticket/ticket1/detail':
                return reply({
                    instance: item,
                    definition,
                    datasetId: '',
                    revision: 0,
                    readId: '',
                    events: [],
                })
            case 'object/action/available':
            case 'object/action/list':
                return list(actions)
            case 'object/action/create':
                return reply({
                    ...actions[0],
                    definition: request.postDataJSON().definition,
                })
            case 'object/action/a0/detail':
                return reply(actions[0])
            case 'object/action/runs':
                return list([run])
            case 'object/link/link1/detail':
                return reply({
                    id: 'link1',
                    version: 1,
                    audit,
                    sourceTypeName: '工单',
                    targetTypeName: '工单',
                    definition: {
                        code: 'Similar',
                        forwardName: '相关工单',
                        reverseName: '相关工单',
                        description: '',
                        sourceTypeId: 'ticket',
                        targetTypeId: 'ticket',
                        cardinality: 'MANY_TO_MANY',
                        mode: 'DATASET',
                        sourceField: 'from',
                        targetField: 'to',
                        datasetId: 'x',
                        revision: 1,
                        attributes: {},
                    },
                })
            case 'object/link/instances':
                return list([
                    {
                        id: 'edge',
                        version: 7,
                        sourceId: item.id,
                        targetId: item.id,
                        sourceTypeId: 'ticket',
                        targetTypeId: 'ticket',
                        sourceTitle: item.title,
                        targetTitle: item.title,
                        typeId: 'link1',
                        forwardName: '相关工单',
                        reverseName: '相关工单',
                        release: 1,
                        runId: '',
                        properties: {},
                        validFrom: audit.createTime,
                        audit,
                    },
                ])
            case 'automation/action-review/list':
                return list([review])
            case 'automation/action-review/r1/decide':
                review.status = 'APPROVED'
                review.executionStatus = 'FAILED'
                review.canDecide = false
                return reply(null)
            default:
                if (routePath.endsWith('/preview')) return reply(result)
                if (routePath.endsWith('/execute'))
                    return reply({
                        ...run,
                        status: routePath.includes('a2')
                            ? 'PENDING'
                            : 'SUCCEEDED',
                    })
                return route.fulfill({ status: 404, json: {} })
        }
    })
    return writes
}
test('动作向导映射参数并保存', async ({ page }) => {
    const writes = await workspace(page)
    await page.goto('/object/actions')
    await page.getByRole('button', { name: '新建动作类型' }).click()
    await page.getByRole('combobox', { name: '搜索对象类型' }).click()
    await page.getByRole('option', { name: '工单' }).click()
    const next = page.getByRole('button', { name: '下一步' })
    await next.click()
    await page.getByText('选择要写入的属性').click()
    await page.getByRole('option', { name: /进度/ }).click()
    await page.keyboard.press('Escape')
    await next.click()
    await page.getByLabel('动作名称').fill('更新进度')
    await page.getByLabel('API 名称').fill('UpdateStatus')
    await next.click()
    await capture(page, 'wizard')
    await page.getByRole('button', { name: '查看更改' }).click()
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('tab', { name: '概述' })).toBeVisible()
    expect(writes.find((x) => x.startsWith('object/action/create'))).toContain(
        '"parameters":["status"]'
    )
})
test('编辑状态迁移规则，固定值不允许执行者覆盖', async ({ page }) => {
    const writes = await workspace(page)
    const fixed = {
        ...actions[0],
        definition: {
            ...actions[0].definition,
            parameters: [],
            required: [],
            defaults: { status: '已完成' },
            conditionField: 'status',
            conditionValue: '待处理',
        },
    }
    await page.route('**/api/object/action/a0/update', async (route) => {
        const body = route.request().postDataJSON()
        writes.push('update ' + JSON.stringify(body.definition))
        await route.fulfill({ json: { code: 200, msg: '成功', data: fixed } })
    })
    await page.goto('/object/actions')
    await page.getByRole('button', { name: '完成工单' }).click()
    await page.getByRole('button', { name: '编辑', exact: true }).click()
    const next = page.getByRole('button', { name: '下一步' })
    await next.click()
    await page.getByText('固定值', { exact: true }).click()
    await next.click()
    await expect(page.getByText('请填写所有固定值')).toBeVisible()
    await page.getByText('请选择', { exact: true }).click()
    await page.getByRole('option', { name: '已完成' }).click()
    await capture(page, 'fixed')
    await next.click()
    await next.click()
    await page.getByText('不限制当前属性值').click()
    await page.getByRole('option', { name: '进度' }).click()
    await page.getByText('请选择', { exact: true }).click()
    await page.getByRole('option', { name: '待处理' }).click()
    await page.getByRole('button', { name: '查看更改' }).click()
    await expect(page.getByText(/进度 · 固定值 已完成/)).toBeVisible()
    await page.getByRole('button', { name: '保存' }).click()
    await expect(page.getByRole('tab', { name: '概述' })).toBeVisible()
    const update = writes.find((s) => s.startsWith('update '))
    expect(update).toContain('"defaults":{"status":"已完成"}')
    expect(update).toContain('"parameters":[]')
    expect(update).toContain('"conditionValue":"待处理"')
    await page.route('**/api/object/action/available?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items: [fixed], total: 1 },
            },
        })
    )
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: item.title }).click()
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /完成工单/ }).click()
    await expect(page.getByText('进度 · 固定值')).toBeVisible()
    await expect(page.getByRole('dialog').getByRole('combobox')).toHaveCount(0)
    await page.getByRole('button', { name: '预览变更' }).click()
    await page.getByRole('button', { name: '确认执行' }).click()
    await expect(page.getByText('操作成功')).toBeVisible()
    expect(writes.find((x) => x.includes('/execute'))).toContain('"values":{}')
})
test('对象动作回填并预览，按原请求和版本执行', async ({ page }) => {
    const writes = await workspace(page)
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: item.title }).click()
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /完成工单/ }).click()
    await page.getByRole('dialog').getByText('待处理', { exact: true }).click()
    await page.getByRole('option', { name: '已完成' }).click()
    await page.getByRole('button', { name: '预览变更' }).click()
    await expect(page.getByText('变更预览')).toBeVisible()
    await capture(page, 'preview')
    await page.getByRole('button', { name: '确认执行' }).click()
    await expect(page.getByText('操作成功')).toBeVisible()
    const [pre, exec] = writes.filter((x) => x.startsWith('object/action/a0/'))
    expect(pre).toContain('"objectVersion":3')
    expect(pre).toContain('"status":"已完成"')
    expect(exec).toBe(pre.replace('/preview', '/execute'))
})
test('创建工单自动使用参数默认值', async ({ page }) => {
    const writes = await workspace(page)
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /新建工单/ }).click()
    await page
        .getByRole('dialog')
        .getByRole('textbox', { name: '编号' })
        .fill('新工单')
    await page.getByRole('button', { name: '预览变更' }).click()
    await page.getByRole('button', { name: '确认执行' }).click()
    await expect(page.getByText('操作成功')).toBeVisible()
    const request = writes.find((x) => x.includes('/execute'))
    expect(request).toContain('"status":"待处理"')
    expect(request).toContain('"objectVersion":0')
})
test('建立关联时选择目标并显示执行超时后的真实结论', async ({ page }) => {
    const writes = await workspace(page)
    await page.route('**/api/object/action/a3/execute', (route) =>
        route.abort()
    )
    await page.route('**/api/object/action/runs/*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    id: route.request().url().split('/').at(-1),
                    actionId: 'a3',
                    name: '建立相关工单',
                    version: 2,
                    status: 'FAILED',
                    message: '对象版本已变化',
                    audit,
                },
            },
        })
    )
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: item.title }).click()
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /建立相关工单/ }).click()
    await page.getByRole('combobox', { name: '选择目标对象' }).click()
    await page.getByRole('option', { name: item.title }).click()
    await page.getByRole('button', { name: '预览变更' }).click()
    await page.getByRole('button', { name: '确认执行' }).click()
    await expect(page.getByText('对象版本已变化')).toBeVisible()
    expect(writes.find((x) => x.includes('a3/preview'))).toContain(
        '"targetVersion":3'
    )
})
test('窄屏展示对象规则和参数', async ({ page }) => {
    await workspace(page)
    await page.setViewportSize({ width: 690, height: 800 })
    await page.goto('/object/actions')
    await page.getByRole('button', { name: '完成工单' }).click()
    await page.getByRole('tab', { name: '规则与参数' }).click()
    await expect(page.getByText('属性映射与参数')).toBeVisible()
    await expect(page.getByText('status · 枚举')).toBeVisible()
    await capture(page, 'narrow')
})
test('解除关联绑定关系和目标版本', async ({ page }) => {
    const writes = await workspace(page)
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: item.title }).click()
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /解除相关工单/ }).click()
    await page.getByText('选择要解除的关联', { exact: true }).click()
    await page.getByRole('option', { name: item.title }).click()
    await page.getByRole('button', { name: '预览变更' }).click()
    await page.getByRole('button', { name: '确认执行' }).click()
    await expect(page.getByText('操作成功')).toBeVisible()
    const request = writes.find((x) => x.includes('/execute'))
    expect(request).toContain('"linkVersion":7')
    expect(request).toContain('"targetVersion":3')
})
test('删除需要提交审批，审批状态与执行状态分开', async ({ page }) => {
    await workspace(page)
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: item.title }).click()
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /删除工单/ }).click()
    await page.getByRole('button', { name: '预览变更' }).click()
    await page.getByRole('button', { name: '提交审批' }).click()
    await expect(page.getByText('等待审批或执行')).toBeVisible()
    await page.goto('/automation/approvals')
    await page.getByRole('button', { name: '处理', exact: true }).click()
    await capture(page, 'approval')
    await page.getByRole('button', { name: '通过', exact: true }).click()
    await expect(page.getByText('已通过')).toBeVisible()
    await expect(page.getByText('执行失败')).toBeVisible()
})
test('只读成员没有新建和执行按钮', async ({ page }) => {
    await workspace(page, true)
    await page.goto('/object/actions')
    await expect(page.getByRole('button', { name: '完成工单' })).toBeVisible()
    await expect(
        page.getByRole('button', { name: '新建动作类型' })
    ).toHaveCount(0)
    await page.goto('/object/explorer')
    await expect(page.getByRole('button', { name: item.title })).toBeVisible()
    await expect(
        page.getByRole('button', { name: '动作', exact: true })
    ).toHaveCount(0)
})

async function protectedTicket(
    page: Page,
    operations: string[],
    hiddenMetadata?: 'ENUM' | 'REFERENCE'
) {
    const requests = await workspace(page)
    const safe = {
        ...definition,
        identity: [],
        titleProperty: 'number',
        properties: definition.properties.map((p) =>
            p.code === 'status' && hiddenMetadata
                ? {
                      ...p,
                      type: hiddenMetadata,
                      options: [],
                      referenceTypeId: '',
                  }
                : p
        ),
    }
    const respond = (data: unknown) => ({
        json: { code: 200, msg: '成功', data },
    })
    await page.route('**/api/object/instance/ticket/schema?*', (route) =>
        route.fulfill(
            respond({
                summary,
                definition: safe,
                protectedType: true,
                searchable: ['number'],
                masked: ['status'],
                operations,
                editable: operations.includes('CREATE')
                    ? ['number', 'status']
                    : ['status'],
            })
        )
    )
    await page.route('**/api/object/instance/ticket/ticket1/detail', (route) =>
        route.fulfill(
            respond({
                instance: {
                    ...item,
                    businessKey: '',
                    properties: { number: '单号123', status: '******' },
                    audit: {},
                },
                definition: safe,
                revision: 0,
                datasetId: '',
                readId: '',
                events: [],
            })
        )
    )
    const admin: string[] = []
    await page.route('**/api/object/action/list?*', (route) => {
        admin.push('list')
        return route.abort()
    })
    await page.route('**/api/object/action/available?*', (route) =>
        route.fulfill(
            respond({
                items: actions.map((a) => ({
                    ...a,
                    audit: {},
                    targetTypeId: a.definition.linkTypeId
                        ? 'ticket'
                        : undefined,
                    forwardName: a.definition.linkTypeId
                        ? '相关工单'
                        : undefined,
                    definition: {
                        ...a.definition,
                        conditionField: 'secret',
                        conditionValue: '条件内部值',
                        defaults: { number: '模板固定值' },
                    },
                })),
                total: actions.length,
            })
        )
    )
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: item.title }).click()
    return { requests, admin }
}
test('受限对象只显示获准操作，脱敏值、固定值和提交条件不会回填给执行者', async ({
    page,
}) => {
    const { requests, admin } = await protectedTicket(page, ['EDIT'])
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await expect(
        page.getByRole('button', { name: /删除工单|建立相关工单/ })
    ).toHaveCount(0)
    await page.getByRole('button', { name: /完成工单/ }).click()
    const dialog = page.getByRole('dialog')
    await expect(
        dialog.getByText(/条件内部值|模板固定值|\*\*\*\*\*\*/)
    ).toHaveCount(0)
    await dialog.getByText('请选择', { exact: true }).click()
    await page.getByRole('option', { name: '已完成' }).click()
    await dialog.getByRole('button', { name: '预览变更' }).click()
    await expect(dialog.getByText('变更预览')).toBeVisible()
    await dialog.getByRole('button', { name: '确认执行' }).click()
    await expect(dialog.getByText('操作成功')).toBeVisible()
    const [before, after] = requests.filter((x) =>
        x.startsWith('object/action/a0/')
    )
    expect(before).toContain('"values":{"status":"已完成"}')
    expect(after).toBe(before.replace('/preview', '/execute'))
    expect(admin).toEqual([])
})
test('受限对象行级预检拒绝后不能直接提交', async ({ page }) => {
    const { requests } = await protectedTicket(page, ['DELETE'])
    await page.route('**/api/object/action/a2/preview', (route) =>
        route.fulfill({ status: 403, json: { code: 403, msg: '无对象权限' } })
    )
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /删除工单/ }).click()
    await page.getByRole('button', { name: '预览变更' }).click()
    await expect(
        page.locator('.el-message').getByText(/权限预检未通过/)
    ).toBeVisible()
    await expect(
        page.getByRole('button', { name: /确认执行|提交审批/ })
    ).toHaveCount(0)
    expect(requests.some((r) => r.includes('/execute'))).toBe(false)
})
test('受限类型仅允许创建时实例无动作入口', async ({ page }) => {
    await protectedTicket(page, ['CREATE'])
    await expect(page.getByRole('heading', { name: '单号123' })).toBeVisible()
    await expect(
        page.getByRole('button', { name: '动作', exact: true })
    ).toHaveCount(0)
    await page.getByRole('tab', { name: '结果' }).click()
    await expect(
        page.getByRole('button', { name: '动作', exact: true })
    ).toBeVisible()
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await expect(page.getByRole('button', { name: /新建工单/ })).toBeVisible()
})
test('受限关联动作使用可用动作提供的目标，不读取关联管理定义', async ({
    page,
}) => {
    const { requests, admin } = await protectedTicket(page, ['UNLINK'])
    await page.route('**/api/object/link/link1/detail*', (route) => {
        admin.push('link')
        return route.abort()
    })
    await page.getByRole('button', { name: '动作', exact: true }).click()
    await page.getByRole('button', { name: /解除相关工单/ }).click()
    await page.getByText('选择要解除的关联', { exact: true }).click()
    await page.getByRole('option', { name: item.title }).click()
    await page.getByRole('button', { name: '预览变更' }).click()
    await expect(page.getByText('变更预览')).toBeVisible()
    expect(requests.find((x) => x.includes('/preview'))).toContain(
        '"linkVersion":7'
    )
    expect(admin).toEqual([])
})

for (const hidden of ['ENUM', 'REFERENCE'] as const) {
    test(
        '受限 ' + hidden + ' 字段缺少选择元数据时可手动填写',
        async ({ page }) => {
            const { requests } = await protectedTicket(page, ['EDIT'], hidden)
            await page
                .getByRole('button', { name: '动作', exact: true })
                .click()
            await page.getByRole('button', { name: /完成工单/ }).click()
            const field = page
                .getByRole('dialog')
                .getByRole('textbox', { name: '进度' })
            await expect(field).toHaveValue('')
            await field.fill('approved')
            await page.getByRole('button', { name: '预览变更' }).click()
            await expect(page.getByText('变更预览')).toBeVisible()
            expect(requests.find((x) => x.includes('/preview'))).toContain(
                '"status":"approved"'
            )
        }
    )
}
