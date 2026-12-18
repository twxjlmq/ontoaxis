import { openDesignerTab } from './fixtures/designer'
import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const audit = { creator: '小林', createTime: '2026-12-18T03:00:00Z' }
const rule = {
    name: '延期订单',
    description: '检查订单风险',
    triggerType: 'OBJECT',
    sourceId: 'type',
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
async function open(page: Page, readOnly = false) {
    await configurationWorkspace(page.context(), readOnly, true)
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
            id: 'type',
            name: '订单',
            code: 'Order',
            publishedVersion: 1,
        },
        logic = { id: 'fn', name: '计算风险', code: 'Risk', release: 2 },
        action = {
            id: 'act',
            version: 2,
            typeName: '订单',
            definition: {
                name: '更新风险',
                typeId: 'type',
                effect: 'EDIT',
                parameters: ['risk'],
                required: ['risk'],
                defaults: {},
                reviewer: 'reviewer',
            },
        }
    const dataset = { id: 'ds', name: '订单明细', currentVersion: 1 }
    const options = [
        {
            prefix: 'object/type',
            item: source,
            detail: {
                summary: source,
                definition: {
                    properties: [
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
                    inputs: [{ name: 'days', type: 'NUMBER' }],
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
                        data: route.request().url().includes('/list?')
                            ? { items: [resource.item], total: 1 }
                            : resource.detail,
                    },
                })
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
            sourceId: 'type',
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
