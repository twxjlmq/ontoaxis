import { openDesignerTab } from './fixtures/designer'
import { test, expect, type Page } from './fixtures/browser'
import { configurationWorkspace } from './fixtures/configuration'

const audit = { creator: '小林', createTime: '2026-12-18T03:00:00Z' }
const orderType = '4b5c6392-131e-41f4-a414-fc0776087bb0'
const customerType = '8cf23052-9aa3-463e-9c5c-94a0c189df40'
const rule = {
    name: '延期订单',
    description: '检查订单风险',
    triggerType: 'OBJECT',
    sourceId: orderType,
    eventKind: 'CREATE',
    matchMode: 'EVERY',
    operator: 'ALWAYS',
    field: '',
    expected: '',
    functionId: 'fn',
    functionRelease: 1,
    inputs: { days: '$field.days' },
    requireTrue: false,
    actionId: 'act',
    actionVersion: 1,
    parameters: { risk: '$result' },
    notification: '订单已处理',
}
async function open(
    page: Page,
    readOnly = false,
    setInput = false,
    effect: 'EDIT' | 'LINK' | 'UNLINK' = 'EDIT'
) {
    const relation = effect !== 'EDIT'
    await configurationWorkspace(page.context(), readOnly, true, setInput)
    const summary = {
        id: 'rule',
        name: rule.name,
        description: rule.description,
        version: 1,
        release: 0,
        changed: true,
        enabled: false,
        owner: '小林',
        audit,
    }
    const run = {
        id: 'run',
        ruleId: 'rule',
        release: 1,
        eventId: 'object',
        eventVersion: 2,
        kind: 'CREATE',
        status: 'DEAD',
        message: '通知失败',
        attempts: 3,
        functionStatus: 'SUCCEEDED',
        actionStatus: 'SUCCEEDED',
        notificationStatus: 'FAILED',
        audit,
    }
    const source = {
            id: orderType,
            name: '订单',
            code: 'Order',
            publishedVersion: 1,
        },
        logic = { id: 'fn', name: '计算风险', code: 'Risk', release: 2 },
        action = {
            id: 'act',
            version: 2,
            typeName: '订单',
            forwardName: relation ? '所属客户' : '',
            targetTypeId: relation ? customerType : '',
            definition: {
                name: relation ? '更新订单客户' : '更新风险',
                typeId: orderType,
                effect,
                parameters: relation ? [] : ['risk'],
                required: relation ? [] : ['risk'],
                defaults: {},
                reviewer: 'reviewer',
            },
        }
    const dataset = { id: 'ds', name: '订单明细', currentVersion: 1 }
    const options = [
        {
            prefix: 'object/instance',
            item: source,
            detail: {
                summary: source,
                searchable: relation
                    ? ['customerId', 'days']
                    : ['days', 'risk', 'created'],
                operations: relation ? [effect] : [],
                editable: [],
                protectedType: relation,
                masked: relation ? ['risk'] : [],
                definition: {
                    properties: [
                        ...(relation
                            ? [
                                  {
                                      name: '客户标识',
                                      code: 'customerId',
                                      type: 'STRING',
                                  },
                              ]
                            : []),
                        { name: '延期天数', code: 'days', type: 'INTEGER' },
                        { name: '风险等级', code: 'risk', type: 'STRING' },
                        { name: '订单日期', code: 'created', type: 'DATE' },
                    ],
                },
            },
        },
        { prefix: 'object/action', item: action, detail: action },
        {
            prefix: 'dataset/definition',
            item: dataset,
            detail: { summary: dataset },
        },
        {
            prefix: 'logic/function',
            item: logic,
            detail: {
                summary: logic,
                definition: {
                    name: '计算风险',
                    inputs: setInput
                        ? [
                              {
                                  name: 'orders',
                                  type: 'OBJECT_SET',
                                  typeId: orderType,
                                  description: '统计需要核查的订单',
                              },
                              {
                                  name: 'customers',
                                  type: 'OBJECT_SET',
                                  typeId: customerType,
                              },
                              { name: 'days', type: 'NUMBER' },
                          ]
                        : [{ name: 'days', type: 'NUMBER' }],
                    outputType: 'STRING',
                },
            },
        },
    ]
    for (const resource of options) {
        await page
            .context()
            .route('**/api/' + resource.prefix + '/**', (route) =>
                route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data:
                            route.request().url().includes('/list?') ||
                            route
                                .request()
                                .url()
                                .includes('/instance/types?') ||
                            route.request().url().includes('/action/available?')
                                ? { items: [resource.item], total: 1 }
                                : resource.detail,
                    },
                })
            )
    }
    if (setInput) {
        const detail = (data: unknown) => ({
            json: { code: 200, msg: '成功', data },
        })
        await page
            .context()
            .route(
                '**/api/object/instance/' + customerType + '/schema?*',
                (route) =>
                    route.fulfill(
                        detail({
                            summary: { name: '客户', publishedVersion: 1 },
                        })
                    )
            )
        await page
            .context()
            .route('**/api/logic/function/fn/detail?release=1', (route) =>
                route.fulfill(
                    detail({
                        summary: logic,
                        definition: {
                            name: logic.name,
                            inputs: [{ name: 'orders', type: 'STRING' }],
                            outputType: 'STRING',
                        },
                    })
                )
            )
    }
    await page
        .context()
        .route('**/api/automation/approval/reviewers?*', (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: [
                        { subject: 'r1', name: '主管' },
                        { subject: 'r2', name: '经理' },
                    ],
                },
            })
        )
    const writes = new Map<string, unknown>()
    let definition: unknown = rule,
        deleted = false
    await page.context().route('**/api/automation/rule/**', (route) => {
        const req = route.request(),
            url = new URL(req.url()),
            verb = url.pathname.split('/').at(-1) ?? ''
        const ok = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        if (req.method() === 'POST') writes.set(verb, req.postDataJSON())
        switch (verb) {
            case 'list':
                return ok({
                    items: deleted ? [] : [summary],
                    total: deleted ? 0 : 1,
                })
            case 'detail':
                return ok({ summary, definition })
            case 'update':
            case 'create':
                definition = req.postDataJSON().definition
                summary.name = req.postDataJSON().definition.name
                return ok({ summary, definition })
            case 'preview':
                return ok({
                    matched: true,
                    message: '预检通过',
                    kind: 'CREATE',
                    eventId: 'obj',
                    eventVersion: 2,
                    result: '高风险',
                })
            case 'publish':
                summary.enabled = true
                summary.release++
                summary.changed = false
                return ok({ summary, definition })
            case 'disable':
                summary.enabled = false
                return ok({ summary, definition })
            case 'runs':
                return ok({ items: [run], total: 1 })
            case 'retry':
                run.status = 'QUEUED'
                return ok(run)
            case 'delete':
                deleted = true
                return ok(null)
            default:
                return route.abort()
        }
    })
    await page.goto('/automation/rules')
    await expect(button(page, '延期订单')).toBeVisible()
    return writes
}
function button(page: Page, name: string) {
    return page.getByRole('button', { name, exact: true })
}
async function select(page: Page, label: string, option: string) {
    await page
        .getByRole('combobox', { name: label, exact: true })
        .press('Enter')
    await page.getByRole('option', { name: option }).first().click()
}
async function capture(page: Page, name: string) {
    if (process.env.ONTOAXIS_AUTOMATE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
test('配置对象条件、函数输入和动作结果绑定', async ({ page }) => {
    const writes = await open(page)
    await capture(page, 'list')
    page = await openDesignerTab(page, '新建自动化')
    await select(page, '对象类型', '订单 · Order')
    await select(page, '属性条件', '大于或等于')
    await select(page, '对象属性', '延期天数')
    await page.getByPlaceholder('输入十进制数').fill('7')
    await page.getByText('从不满足变为满足').click()
    await expect(page.getByText('正在读取已选项…')).toHaveCount(0)
    await capture(page, 'condition')
    await button(page, '下一步').click()
    await button(page, '添加运行 Logic 函数').click()
    await select(page, 'Logic 函数', '计算风险')
    await select(page, 'days 参数来源', '对象属性')
    await select(page, 'days 来源属性', '延期天数')
    await button(page, '添加提交动作').click()
    await select(page, '动作类型', '更新风险')
    await select(page, '风险等级 参数来源', 'Logic 函数结果')
    await expect(page.getByText('正在读取已选项…')).toHaveCount(0)
    await capture(page, 'effects')
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('订单风险自动化')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        version: 0,
        definition: {
            triggerType: 'OBJECT',
            field: 'days',
            operator: 'GTE',
            expected: '7',
            matchMode: 'ENTER',
            steps: [
                {
                    kind: 'FUNCTION',
                    key: 'step1',
                    refId: 'fn',
                    version: 2,
                    bindings: { days: '$field.days' },
                },
                {
                    kind: 'ACTION',
                    refId: 'act',
                    version: 2,
                    bindings: { risk: '$step.step1' },
                },
            ],
        },
    })
})
test('数据集更新通知、草稿离开保护与删除', async ({ page }) => {
    const list = page
    const writes = await open(page)
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('数据集更新', { exact: true }).click()
    await select(page, '数据集', '订单明细')
    await button(page, '下一步').click()
    await button(page, '添加发送站内通知').click()
    await page
        .getByPlaceholder('输入发送给执行人的站内通知')
        .fill('数据集已更新')
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('数据集通知')
    await button(page, '返回自动化列表').click()
    await page.getByRole('dialog').getByText('取消', { exact: true }).click()
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            triggerType: 'DATASET',
            sourceId: 'ds',
            eventKind: 'PUBLISH',
            steps: [{ kind: 'NOTIFY', text: '数据集已更新' }],
        },
    })
    await expect(page).toHaveURL('/automation/rules/design/rule')
    await button(page, '返回自动化列表').click()
    await expect.poll(() => page.isClosed()).toBe(true)
    page = list
    await button(page, '删除').click()
    await button(page, '确认删除').click()
    await expect(page.getByText('暂无匹配的自动化')).toBeVisible()
})
test('测试、发布、停用与死信重试', async ({ page }) => {
    const writes = await open(page)
    page = await openDesignerTab(page, '延期订单')
    await expect(page.getByText('更新风险 · V1')).toBeVisible()
    await capture(page, 'summary')
    await button(page, '预览草稿').click()
    await expect(page.getByText('Logic 函数结果 · 高风险')).toBeVisible()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await button(page, '发布并启用').click()
    await button(page, '确认发布').click()
    await button(page, '停用').click()
    await button(page, '确认停用').click()
    await select(page, '查看版本', '已发布 V1')
    await expect(button(page, '发布并启用')).toHaveCount(0)
    await page.getByRole('tab', { name: '历史' }).click()
    await page.getByText('死信', { exact: true }).first().click()
    await button(page, '创建对象 · V2').click()
    await expect(page.getByText('站内通知 · 失败')).toBeVisible()
    await capture(page, 'history')
    await button(page, '重新排队').click()
    await expect(page.getByText('已排队', { exact: true })).toBeVisible()
    expect(writes.has('retry')).toBeTruthy()
})
test('编辑旧版本可固定新版本，保留同名绑定', async ({ page }) => {
    const writes = await open(page)
    page = await openDesignerTab(page, '延期订单')
    await button(page, '编辑草稿').click()
    await expect(page.getByText('订单', { exact: true }).first()).toBeVisible()
    await button(page, '下一步').click()
    await select(page, '函数版本', 'V2')
    await select(page, '动作版本', 'V2 · 当前版本')
    await expect(
        page.getByText('修改对象 · 订单 · V2', { exact: false })
    ).toBeVisible()
    await button(page, '下一步').click()
    await button(page, '保存草稿').click()
    await expect(button(page, '编辑草稿')).toBeVisible()
    expect(writes.get('update')).toMatchObject({
        definition: {
            functionId: '',
            actionId: '',
            notification: '',
            steps: [
                {
                    kind: 'FUNCTION',
                    key: 'logic',
                    version: 2,
                    bindings: { days: '$field.days' },
                },
                {
                    kind: 'ACTION',
                    version: 2,
                    bindings: { risk: '$step.logic' },
                },
                { kind: 'NOTIFY', text: '订单已处理' },
            ],
        },
    })
})
test('窄屏暗色与只读访问', async ({ page }) => {
    await page.setViewportSize({ width: 720, height: 880 })
    await open(page, true)
    await expect(button(page, '新建自动化')).toHaveCount(0)
    page = await openDesignerTab(page, '延期订单')
    await page.emulateMedia({ colorScheme: 'dark' })
    await expect(page.getByText('计算风险 · V1')).toBeVisible()
    await expect(button(page, '编辑草稿')).toHaveCount(0)
    await expect(button(page, '预览草稿')).toHaveCount(0)
    await capture(page, 'dark')
})
test('按周定时与冷却，分级审批和步骤重排', async ({ page }) => {
    const writes = await open(page)
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('定时触发', { exact: true }).click()
    await page.getByText('每周', { exact: true }).click()
    await select(page, '星期', '星期五')
    await select(page, '时区', 'UTC')
    await page.getByText('跳过错过的时间点').click()
    await page.getByRole('switch', { name: '启用冷却窗口' }).press('Space')
    await capture(page, 'weekly')
    await button(page, '下一步').click()
    await button(page, '添加发送站内通知').click()
    await page.getByPlaceholder('输入发送给执行人的站内通知').fill('审批已通过')
    await button(page, '添加请求审批').click()
    await select(page, '添加审批人', '经理')
    await select(page, '添加审批人', '主管')
    await button(page, '上移第 2 级').click()
    await button(page, '上移步骤 2').click()
    await capture(page, 'approvals')
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('周五审批')
    await button(page, '保存草稿').click()
    await expect(page).toHaveURL('/automation/rules/design/rule')
    await expect(page.getByText('冷却窗口 · 3600 秒')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            triggerType: 'TIME',
            eventKind: 'TIME',
            sourceId: '',
            cooldownSeconds: 3600,
            schedule: {
                frequency: 'WEEKLY',
                weekday: 5,
                time: '09:00',
                zone: 'UTC',
                missed: 'SKIP',
            },
            steps: [
                { kind: 'APPROVAL', reviewers: ['r1', 'r2'] },
                { kind: 'NOTIFY', text: '审批已通过' },
            ],
        },
    })
})
test('对象集合计数、条件执行和重复效果', async ({ page }) => {
    const writes = await open(page)
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('对象集合', { exact: true }).click()
    await select(page, '对象类型', '订单 · Order')
    await select(page, '属性条件', '等于')
    await select(page, '对象属性', '风险等级')
    await page.getByPlaceholder('输入比较文本').fill('高风险')
    await page.getByText('从不满足变为满足').click()
    await capture(page, 'object-set')
    await button(page, '下一步').click()
    await button(page, '添加运行 Logic 函数').click()
    await select(page, 'Logic 函数', '计算风险')
    await select(page, 'days 参数来源', '满足条件的对象数量')
    await button(page, '添加发送站内通知').click()
    await select(page, '执行条件', '运行 Logic 函数 返回值等于')
    await page.getByPlaceholder('不相等则跳过此步骤').fill('关注')
    await page.getByPlaceholder('输入发送给执行人的站内通知').fill('需关注')
    await button(page, '上移步骤 2').click()
    await expect(
        page.getByText('被引用的函数必须排在使用其结果的步骤之前')
    ).toBeVisible()
    await button(page, '添加发送站内通知').click()
    await page
        .getByPlaceholder('输入发送给执行人的站内通知')
        .last()
        .fill('检查完成')
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('集合风险')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    await capture(page, 'set-summary')
    expect(writes.get('create')).toMatchObject({
        definition: {
            triggerType: 'OBJECT_SET',
            sourceId: orderType,
            eventKind: 'OBJECT_SET',
            matchMode: 'ENTER',
            schedule: {
                frequency: 'INTERVAL',
                thresholdOperator: 'GTE',
                threshold: 1,
            },
            steps: [
                {
                    key: 'step1',
                    kind: 'FUNCTION',
                    bindings: { days: '$count' },
                },
                {
                    kind: 'NOTIFY',
                    condition: 'step1',
                    expected: '关注',
                    text: '需关注',
                },
                { kind: 'NOTIFY', text: '检查完成' },
            ],
        },
    })
})

test('集合日期比较、拖动重排和审批拒绝历史', async ({ page }) => {
    const writes = await open(page)
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('对象集合', { exact: true }).click()
    await select(page, '对象类型', '订单 · Order')
    await select(page, '属性条件', '大于或等于')
    await select(page, '对象属性', '订单日期')
    await page.locator('input[type=date]').fill('2026-12-01')
    await button(page, '下一步').click()
    await button(page, '添加请求审批').click()
    await select(page, '添加审批人', '主管')
    await button(page, '添加发送站内通知').click()
    await page.getByPlaceholder('输入发送给执行人的站内通知').fill('即将审批')
    await button(page, '1. 请求审批').click()
    await button(page, '2. 发送站内通知').click()
    const handles = page.getByTitle('拖动调整顺序')
    await handles.last().dragTo(handles.first())
    await expect(button(page, '1. 发送站内通知')).toBeVisible()
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('订单日期提醒')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            field: 'created',
            expected: '2026-12-01',
            operator: 'GTE',
            steps: [{ kind: 'NOTIFY' }, { kind: 'APPROVAL' }],
        },
    })
    await page.context().route('**/api/automation/rule/rule/runs?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    total: 1,
                    items: [
                        {
                            id: 'approval',
                            ruleId: 'rule',
                            release: 1,
                            eventId: 'ev',
                            eventVersion: 29130000,
                            kind: 'OBJECT_SET',
                            status: 'DEAD',
                            message: '审批未通过',
                            attempts: 1,
                            functionStatus: 'NONE',
                            actionStatus: 'NONE',
                            notificationStatus: 'SENT',
                            audit,
                            steps: [
                                {
                                    kind: 'NOTIFY',
                                    position: 1,
                                    name: '提醒',
                                    status: 'SENT',
                                    message: '已通知负责人',
                                },
                                {
                                    kind: 'APPROVAL',
                                    position: 2,
                                    name: '主管审核',
                                    status: 'REJECTED',
                                    message: '第 1 级审批拒绝',
                                },
                            ],
                        },
                    ],
                },
            },
        })
    )
    await page.getByRole('tab', { name: '历史' }).click()
    await page.getByRole('button', { name: /评估对象集合/ }).click()
    await expect(page.getByText('第 1 级审批拒绝')).toBeVisible()
    await expect(button(page, '重新排队')).toHaveCount(0)
})

test('函数按入参类型绑定筛选集合和独立集合，保留首次计数并回填', async ({
    page,
}) => {
    const writes = await open(page, false, true)
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('对象集合', { exact: true }).click()
    await select(page, '对象类型', '订单 · Order')
    await select(page, '属性条件', '等于')
    await select(page, '对象属性', '风险等级')
    await page.getByPlaceholder('输入比较文本').fill('高风险')
    await button(page, '下一步').click()
    await button(page, '添加运行 Logic 函数').click()
    await select(page, 'Logic 函数', '计算风险')
    await expect(page.getByText('统计需要核查的订单')).toBeVisible()
    await button(page, '下一步').click()
    await expect(page.getByText(/请为 orders 选择匹配的对象集合/)).toBeVisible()
    await select(page, 'orders 参数来源', '满足条件的对象集合 · 订单')
    await expect(page.getByText(/订单 · 风险等级 等于 高风险/)).toBeVisible()
    await page
        .getByRole('combobox', { name: 'customers 参数来源' })
        .press('Enter')
    await expect(
        page.getByRole('option', { name: '满足条件的对象集合' })
    ).toHaveCount(0)
    await page.getByRole('option', { name: '全部可见对象 · 客户' }).click()
    await select(page, 'days 参数来源', '满足条件的对象数量')
    await capture(page, 'function-sets')
    await button(page, '下一步').click()
    await expect(
        page.getByText(
            /orders ← 满足条件的对象集合 · 订单 · 风险等级 等于 高风险/
        )
    ).toBeVisible()
    await page.getByLabel('自动化名称').fill('集合风险')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            steps: [
                {
                    bindings: {
                        orders: '$set',
                        customers: '$all.' + customerType,
                        days: '$count',
                    },
                },
            ],
        },
    })
    await page.reload()
    await expect(
        page.getByText(/customers ← 全部可见对象 · 客户/)
    ).toBeVisible()
    await button(page, '编辑草稿').click()
    await button(page, '下一步').click()
    await expect(
        page.getByText('满足条件的对象集合 · 订单', { exact: true }).first()
    ).toBeVisible()
    await button(page, '上一步').click()
    await page.getByText('定时触发', { exact: true }).click()
    await button(page, '下一步').click()
    await button(page, '下一步').click()
    await expect(page.getByText(/请为 orders 选择匹配的对象集合/)).toBeVisible()
    await select(page, 'orders 参数来源', '全部可见对象 · 订单')
    await select(page, 'days 参数来源', '常量')
    await page.getByLabel('days 常量').fill('5')
    await button(page, '下一步').click()
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('update')).toMatchObject({
        definition: {
            triggerType: 'TIME',
            steps: [
                {
                    bindings: {
                        orders: '$all.' + orderType,
                        customers: '$all.' + customerType,
                        days: '5',
                    },
                },
            ],
        },
    })
})

test('对象变更绑定触发对象，同名参数切换类型不继承原绑定', async ({ page }) => {
    const writes = await open(page, false, true)
    page = await openDesignerTab(page, '新建自动化')
    await page.route(
        '**/api/object/instance/' + customerType + '/schema?*',
        (route) =>
            route.fulfill({
                status: 404,
                json: { code: 404, msg: '没有该类型' },
            }),
        { times: 1 }
    )
    await page.setViewportSize({ width: 720, height: 920 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await select(page, '对象类型', '订单 · Order')
    await button(page, '下一步').click()
    await button(page, '添加运行 Logic 函数').click()
    await select(page, 'Logic 函数', '计算风险')
    await select(page, 'orders 参数来源', '触发事件的对象 · 订单')
    await expect(page.getByText(/集合参数 customers ·/)).toBeVisible()
    const customers = page.getByRole('combobox', { name: 'customers 参数来源' })
    await expect(customers).toBeDisabled()
    await button(page, '重试').click()
    await expect(customers).toBeEnabled()
    await select(page, '函数版本', 'V1')
    await expect(page.getByLabel('orders 常量')).toHaveValue('')
    await page.getByLabel('orders 常量').fill('$set')
    await select(page, '函数版本', 'V2')
    await expect(page.getByText('统计需要核查的订单')).toBeVisible()
    await button(page, '下一步').click()
    await expect(page.getByText(/请为 orders 选择匹配的对象集合/)).toBeVisible()
    await select(page, 'orders 参数来源', '触发事件的对象 · 订单')
    await select(page, 'customers 参数来源', '全部可见对象 · 客户')
    await page.getByLabel('days 常量').fill('1')
    const bounds = await customers.boundingBox()
    expect(bounds).not.toBeNull()
    if (bounds) expect(bounds.x + bounds.width).toBeLessThanOrEqual(720)
    await capture(page, 'function-trigger-object')
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('订单风险')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            steps: [
                {
                    bindings: {
                        orders: '$object',
                        customers: '$all.' + customerType,
                        days: '1',
                    },
                },
            ],
        },
    })
})

test('使用固定版本的已保存集合，逐个处理新加入的对象', async ({ page }) => {
    const writes = await open(page, false, true)
    const summary = {
        id: 'saved',
        name: '风险订单',
        kind: 'DYNAMIC',
        description: '',
        typeId: orderType,
        version: 2,
        audit,
    }
    const query = {
        search: '风险',
        filters: [],
        sort: '',
        descending: false,
        page: 1,
        pageSize: 20,
    }
    const response = (data: unknown) => ({
        json: { code: 200, msg: '成功', data },
    })
    await page
        .context()
        .route('**/api/object/set/list?*', (route) =>
            route.fulfill(response({ items: [summary], total: 1 }))
        )
    await page.context().route('**/api/object/set/saved/history?*', (route) =>
        route.fulfill(
            response({
                items: [summary, { ...summary, version: 1 }],
                total: 2,
            })
        )
    )
    let fail = false
    await page
        .context()
        .route('**/api/object/set/saved/detail?version=*', (route) => {
            const version = Number(
                new URL(route.request().url()).searchParams.get('version')
            )
            return fail
                ? route.abort()
                : route.fulfill(
                      response({
                          summary: { ...summary, version },
                          query,
                          ids: [],
                      })
                  )
        })
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('对象集合', { exact: true }).click()
    await select(page, '对象类型', '订单 · Order')
    await select(page, '属性条件', '等于')
    await select(page, '对象属性', '风险等级')
    await page.getByPlaceholder('输入比较文本').fill('高风险')
    await page.getByText('已保存的对象集合', { exact: true }).click()
    await page.getByText('对象加入集合', { exact: true }).click()
    await expect(page.getByRole('combobox', { name: '属性条件' })).toHaveCount(
        0
    )
    await expect(page.getByLabel('阈值')).toHaveCount(0)
    await button(page, '下一步').click()
    await expect(page.getByText('请选择可用的对象集合及版本')).toBeVisible()
    await select(page, '选择对象集合', '风险订单 · 动态集合')
    await expect(page.getByText('正在读取集合…')).toHaveCount(0)
    fail = true
    await select(page, '集合版本', 'V1 · 风险订单')
    await expect(button(page, '重新读取')).toBeVisible()
    await button(page, '下一步').click()
    await expect(page.getByText('请选择可用的对象集合及版本')).toBeVisible()
    fail = false
    await button(page, '重新读取').click()
    await expect(page.getByText('正在读取集合…')).toHaveCount(0)
    await button(page, '下一步').click()
    await button(page, '添加运行 Logic 函数').click()
    await select(page, 'Logic 函数', '计算风险')
    await select(page, 'orders 参数来源', '当前触发对象 · 订单')
    await select(page, 'customers 参数来源', '全部可见对象 · 客户')
    await page.getByRole('combobox', { name: 'days 参数来源' }).press('Enter')
    await expect(
        page.getByRole('option', { name: /满足条件的对象数量/ })
    ).toHaveCount(0)
    await page.getByRole('option', { name: '对象版本' }).click()
    await button(page, '下一步').click()
    await expect(page.getByText('风险订单 · V1')).toBeVisible()
    await page.getByLabel('自动化名称').fill('新加入的风险订单')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            triggerType: 'OBJECT_SET',
            sourceId: orderType,
            operator: 'ALWAYS',
            field: '',
            expected: '',
            matchMode: 'EVERY',
            schedule: {
                memberMode: 'ENTER',
                setId: 'saved',
                setVersion: 1,
                threshold: 0,
                thresholdOperator: 'GTE',
            },
            steps: [
                {
                    bindings: {
                        orders: '$object',
                        customers: '$all.' + customerType,
                        days: '$version',
                    },
                },
            ],
        },
    })
    await page.reload()
    await expect(page.getByText('风险订单 · V1')).toBeVisible()
    await expect(page.getByText('对象加入集合 · 逐对象执行')).toBeVisible()
})

test('逐对象绑定来源属性，禁止在离开集合时更新对象', async ({ page }) => {
    const writes = await open(page)
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('对象集合', { exact: true }).click()
    await select(page, '对象类型', '订单 · Order')
    await page.getByText('对象离开集合', { exact: true }).click()
    await page.getByRole('switch', { name: '启用冷却窗口' }).press('Space')
    await expect(page.getByText(/每个对象单独计时/)).toBeVisible()
    await button(page, '下一步').click()
    await button(page, '添加提交动作').click()
    await select(page, '动作类型', '更新风险')
    await select(page, '风险等级 参数来源', '对象属性')
    await select(page, '风险等级 来源属性', '风险等级')
    await button(page, '下一步').click()
    await expect(
        page.getByText(/对象离开集合时不能修改或删除对象/)
    ).toBeVisible()
    await button(page, '上一步').click()
    await page.getByText('集合中的每个对象', { exact: true }).click()
    await button(page, '下一步').click()
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('逐单核查')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            triggerType: 'OBJECT_SET',
            cooldownSeconds: 3600,
            schedule: {
                memberMode: 'EACH',
                threshold: 0,
                setId: '',
                setVersion: 0,
            },
            steps: [{ kind: 'ACTION', bindings: { risk: '$field.risk' } }],
        },
    })
})
test('数据集质量告警或失败可以触发自动化，切回对象后不复用质量事件', async ({
    page,
}) => {
    const writes = await open(page)
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('数据集更新', { exact: true }).click()
    await select(page, '数据集事件', '质量告警或失败')
    await expect(page.getByText(/不追溯历史报告/)).toBeVisible()
    await page.getByText('对象变更', { exact: true }).click()
    await page
        .getByRole('combobox', { name: '事件', exact: true })
        .press('Enter')
    await expect(
        page.getByRole('option', { name: '质量告警或失败' })
    ).toHaveCount(0)
    await page.keyboard.press('Escape')
    await page.getByText('数据集更新', { exact: true }).click()
    await select(page, '数据集', '订单明细')
    await select(page, '数据集事件', '质量告警或失败')
    await button(page, '下一步').click()
    await button(page, '添加发送站内通知').click()
    await page
        .getByPlaceholder('输入发送给执行人的站内通知')
        .fill('请查看检查报告')
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('查看质量报告')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            sourceId: 'ds',
            triggerType: 'DATASET',
            eventKind: 'QUALITY',
        },
    })
    await expect(
        page.getByText(/订单明细 · 质量告警或失败/).first()
    ).toBeVisible()
})
test('数据集事件标识与检查读取号按触发场景区分，版本始终对应修订号', async ({
    page,
}) => {
    const writes = await open(page)
    await page.context().route('**/api/logic/function/fn/detail?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    summary: { name: '计算风险', release: 2 },
                    definition: {
                        name: '计算风险',
                        inputs: [
                            { name: 'target', type: 'STRING' },
                            { name: 'revision', type: 'NUMBER' },
                        ],
                        outputType: 'STRING',
                    },
                },
            },
        })
    )
    page = await openDesignerTab(page, '新建自动化')
    await page.getByText('数据集更新', { exact: true }).click()
    await select(page, '数据集', '订单明细')
    await button(page, '下一步').click()
    await button(page, '添加运行 Logic 函数').click()
    await select(page, 'Logic 函数', '计算风险')
    await select(page, 'target 参数来源', '数据集标识')
    const revision = page.getByRole('combobox', { name: 'revision 参数来源' })
    await revision.press('Enter')
    await expect(
        page.getByRole('option', { name: '数据集修订号' }).last()
    ).toBeVisible()
    await page
        .getByRole('option', { name: '数据集修订号' })
        .last()
        .click({ timeout: 2000 })
    await button(page, '上一步').click()
    await select(page, '数据集事件', '质量告警或失败')
    await expect(page.getByText(/切换事件后请重新核对/)).toBeVisible()
    await button(page, '下一步').click()
    await expect(
        page.locator('#app').getByText('检查读取号', { exact: true })
    ).toBeVisible()
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('检查触发')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            eventKind: 'QUALITY',
            steps: [{ bindings: { target: '$id', revision: '$version' } }],
        },
    })
})

test('固定助手版本并复核每个无人值守输入，预览不会直接调用助手', async ({
    page,
}) => {
    const writes = await open(page)
    const summary = {
        id: 'agent',
        name: '风险核对',
        version: 2,
        release: 2,
        note: '启用',
    }
    await page.context().route('**/api/aip/agent/**', (route) => {
        const url = route.request().url()
        const ok = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        if (url.includes('/list?') || url.includes('/versions?'))
            return ok({ items: [summary], total: 1 })
        if (url.includes('/function?release=2'))
            return ok({ inputs: ['天数'], enabled: true, release: 2 })
        if (url.includes('/detail?release=2'))
            return ok({
                summary,
                definition: {
                    name: '风险核对',
                    model: '演示模型',
                    references: [],
                    tools: [],
                },
            })
        return route.abort()
    })
    page = await openDesignerTab(page, '新建自动化')
    await select(page, '对象类型', '订单 · Order')
    await button(page, '下一步').click()
    await button(page, '添加调用助手函数').click()
    await select(page, 'AIP 助手', '风险核对')
    await page.getByLabel('消息 常量').fill('判断风险')
    const consent = page.getByRole('checkbox', {
        name: '允许无人值守调用此版本',
    })
    await page.getByText('允许无人值守调用此版本').click()
    await select(page, '天数 参数来源', '对象属性')
    await select(page, '天数 来源属性', '延期天数')
    await expect(consent).not.toBeChecked()
    await button(page, '下一步').click()
    await expect(page.getByText(/请确认无人值守调用助手/)).toBeVisible()
    await page.getByText('允许无人值守调用此版本').click()
    await capture(page, 'automation-agent')
    await button(page, '下一步').click()
    await page.getByLabel('自动化名称').fill('检查风险')
    await button(page, '保存草稿').click()
    await expect(button(page, '预览草稿')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        definition: {
            steps: [
                {
                    kind: 'AGENT',
                    refId: 'agent',
                    version: 2,
                    agentConfirmed: true,
                    bindings: {
                        question: '判断风险',
                        'var.天数': '$field.days',
                    },
                },
            ],
        },
    })
})

for (const effect of ['LINK', 'UNLINK'] as const) {
    test(
        '关联动作 ' +
            effect +
            ' 校验目标和关系版本，只允许常量和可读的事件属性',
        async ({ page }) => {
            const writes = await open(page, false, false, effect)
            page = await openDesignerTab(page, '新建自动化')
            await select(page, '对象类型', '订单 · Order')
            await button(page, '下一步').click()
            await button(page, '添加提交动作').click()
            await select(page, '动作类型', '更新订单客户')
            await expect(page.getByText(/所属客户 · 来源对象/)).toBeVisible()
            await page
                .getByRole('combobox', { name: '目标对象标识 参数来源' })
                .press('Enter')
            await expect(page.getByRole('option')).toHaveCount(2)
            await page.getByRole('option', { name: '对象属性' }).click()
            await page
                .getByRole('combobox', { name: '目标对象标识 来源属性' })
                .press('Enter')
            await expect(
                page.getByRole('option', { name: /风险等级/ })
            ).toHaveCount(0)
            await page.getByRole('option', { name: /客户标识/ }).click()
            await page.getByLabel('目标对象版本 常量').fill('0')
            const id = 'c1df8757-63a5-4356-ab13-20d07b8a468e'
            if (effect === 'UNLINK') {
                await page.getByLabel('关联实例标识 常量').fill(id)
                await page.getByLabel('关联实例版本 常量').fill('5')
            } else
                await expect(page.getByLabel('关联实例标识 常量')).toHaveCount(
                    0
                )
            await button(page, '下一步').click()
            await expect(
                page.getByText(/目标对象版本必须为有效正整数/)
            ).toBeVisible()
            await page.getByLabel('目标对象版本 常量').fill('3')
            await button(page, '下一步').click()
            await page.getByLabel('自动化名称').fill('处理订单客户')
            await button(page, '保存草稿').click()
            await expect(button(page, '预览草稿')).toBeVisible()
            expect(writes.get('create')).toMatchObject({
                definition: {
                    steps: [
                        {
                            kind: 'ACTION',
                            refId: 'act',
                            version: 2,
                            bindings: {
                                $targetId: '$field.customerId',
                                $targetVersion: '3',
                                ...(effect === 'UNLINK'
                                    ? { $linkId: id, $linkVersion: '5' }
                                    : {}),
                            },
                        },
                    ],
                },
            })
        }
    )
}
