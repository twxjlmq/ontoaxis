import { expect, test, type Page } from './fixtures/browser'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'

const path = '/aip/evals'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })

async function openCatalog(page: Page, editable: boolean, suite = false) {
    await mockWorkspace(page)
    const operations = ['update', 'execute'].map((name, sortOrder) => ({
        name,
        sortOrder,
        operationTypeId: name,
        operationCode: name,
        enabled: true,
        permissionCode: 'aip:agent:' + name,
    }))
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'aip:agent:read',
                ...(editable
                    ? [
                          'system:llm-provider:execute',
                          ...operations.map((o) => o.permissionCode),
                      ]
                    : []),
            ])
        )
    )
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'aip',
                        name: 'AIP',
                        parentId: null,
                        menuType: 'APPLICATION',
                        icon: 'lucide:bot',
                        enabled: true,
                        sortOrder: 0,
                    },
                    {
                        id: 'evals',
                        name: 'AIP Evals',
                        parentId: 'aip',
                        menuType: 'PAGE',
                        routePath: path,
                        accessPermissionCode: 'aip:agent:read',
                        icon: 'lucide:flask-conical',
                        enabled: true,
                        sortOrder: 1,
                        operations,
                    },
                ])
            )
        )
    )
    const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
    const target = {
        id: 'order',
        name: '订单助手',
        avatar: '📦',
        description: '提供履约建议',
        note: '新增配送时效检查',
        version: 3,
        release: 3,
        changed: false,
        audit,
    }
    const requests: URLSearchParams[] = []
    await page.route('**/api/aip/agent/list?*', (r) => {
        const params = new URL(r.request().url()).searchParams
        requests.push(params)
        const other = { ...target, id: 'other', name: '采购助手' }
        const hit = params.get('page') === '2' || params.get('q') === '订单'
        return r.fulfill(
            ok({
                items: [hit ? target : other],
                total: params.get('q') ? 1 : 21,
            })
        )
    })
    await page.route('**/api/aip/agent/order/versions?*', (r) =>
        r.fulfill(
            ok({
                items: [
                    target,
                    { ...target, version: 2, release: 0, note: '中间稿' },
                    { ...target, version: 1, release: 1, note: '首版' },
                ],
                total: 3,
            })
        )
    )
    await page.route('**/api/aip/agent/order/evals', (r) =>
        r.fulfill(
            ok({ name: '交期核对', version: 1, cases: [], runs: [], audit })
        )
    )
    await page.route('**/api/aip/agent/order/function?release=1', (r) =>
        r.fulfill(ok({ release: 1, enabled: true, inputs: [] }))
    )
    await page.route('**/api/aip/evals/suites/list?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    await page.goto(path)
    if (suite) return requests
    await page
        .locator('.el-segmented')
        .getByText('助手', { exact: true })
        .click()
    await expect(page.getByText(/采购助手/)).toBeVisible()
    return requests
}

test('AI 生成只发送列和要求，勾选编辑后才加入草稿并保留原用例', async ({
    page,
}) => {
    await openCatalog(page, true, true)
    const calls: unknown[] = []
    let writes = 0
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(
            ok([
                {
                    id: 'registered',
                    version: 3,
                    name: '本地模型',
                    models: ['chat'],
                },
            ])
        )
    )
    await page.route('**/api/aip/evals/suites/**', (r) => {
        if (!r.request().url().endsWith('/suggest')) {
            if (r.request().method() === 'POST') writes++
            return r.fallback()
        }
        calls.push(r.request().postDataJSON())
        return r.fulfill(
            ok({
                cases: [
                    {
                        name: '好评',
                        values: { input: '服务很快', expected: '正向' },
                    },
                    {
                        name: '负向测试',
                        values: { input: '等待时间太久', expected: '负向' },
                    },
                ],
                metrics: [
                    {
                        name: '分类准确',
                        block: '',
                        matchMode: 'EXACT',
                        expectedColumn: 'expected',
                        ignoreCase: false,
                        ignoreWhitespace: false,
                    },
                ],
            })
        )
    })
    await button(page, '新建评估集').click()
    await page.getByLabel('用例 1 · input').fill('不发送的原文')
    await button(page, 'AI 生成').click()
    await expect(button(page, '确认发送并生成')).toBeDisabled()
    await page.getByRole('dialog').getByRole('combobox').first().click()
    await page.getByRole('option', { name: '本地模型 · chat · V3' }).click()
    await page.getByLabel('生成要求').fill('情感分析')
    expect(calls).toHaveLength(0)
    await button(page, '确认发送并生成').click()
    await expect(
        page.getByRole('dialog', { name: '审核生成建议' })
    ).toBeVisible()
    expect(calls).toEqual([
        {
            model: {
                providerId: 'registered',
                providerVersion: 3,
                model: 'chat',
            },
            instructions: '情感分析',
            columns: ['input', 'expected'],
            expectedColumns: ['expected'],
            caseCount: 2,
            metricCount: 1,
            confirmed: true,
        },
    ])
    await page.getByLabel('建议用例名称 1').fill('已修改案例')
    await page.getByLabel('建议用例 1 · input').fill('服务很及时')
    await page.getByRole('dialog').getByText('用例 2', { exact: true }).click()
    await shot(page, 'eval-suggestions')
    await button(page, '加入草稿（2）').click()
    await expect(page.getByLabel('已修改案例 · input')).toHaveValue(
        '服务很及时'
    )
    await expect(page.getByLabel('负向测试 · input')).toHaveCount(0)
    await expect(page.getByLabel('用例 1 · input')).toHaveValue('不发送的原文')
    await expect(button(page, '分类准确')).toBeVisible()
    expect(writes).toBe(0)
    expect(calls).toHaveLength(1)
})

test('独立评估入口分页搜索已发布助手，只读用户可查看最新版本', async ({
    page,
}) => {
    const requests = await openCatalog(page, false)
    await page.locator('.el-pagination .btn-next').click()
    await expect(page.getByText(/订单助手/)).toBeVisible()
    expect(requests.at(-1)?.get('page')).toBe('2')
    const query = page.getByLabel('搜索助手', { exact: true })
    await query.fill('订单')
    await query.press('Enter')
    await expect.poll(() => requests.at(-1)?.get('q')).toBe('订单')
    expect(requests.at(-1)?.get('page')).toBe('1')
    expect(
        requests.every((params) => params.get('published') === 'true')
    ).toBeTruthy()
    await button(page, '打开评估集').click()
    await expect(page.getByText(/助手发布版 V3/)).toBeVisible()
    await expect(page.getByLabel('评估集名称')).toHaveValue('交期核对')
    await expect(button(page, '保存评估集')).toHaveCount(0)
    await expect(button(page, '运行评估')).toHaveCount(0)
})

test('选择历史发布版，拒绝草稿并保护未保存的评估用例', async ({ page }) => {
    await openCatalog(page, true)
    await page.getByLabel('搜索助手', { exact: true }).fill('订单')
    await button(page, '搜索').click()
    await expect(page.getByText(/订单助手/)).toBeVisible()
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('eval-catalog.png'),
            animations: 'disabled',
        })
    await button(page, '选择版本').click()
    await expect(page.getByText('V2 · 草稿')).toBeVisible()
    await expect(button(page, '评估 V2')).toHaveCount(0)
    await button(page, '评估 V1').click()
    await expect(page.getByText(/助手发布版 V1/)).toBeVisible()
    await button(page, '添加用例（0/8）').click()
    await page.getByLabel('测试问题').fill('何时发货？')
    expect(
        await page.evaluate(
            () =>
                !window.dispatchEvent(
                    new Event('beforeunload', { cancelable: true })
                )
        )
    ).toBeTruthy()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await button(page, '放弃修改').click()
    await expect(page.getByRole('dialog')).toHaveCount(0)
    expect(
        await page.evaluate(() =>
            window.dispatchEvent(
                new Event('beforeunload', { cancelable: true })
            )
        )
    ).toBeTruthy()
})

async function shot(page: Page, name: string) {
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
test('多评估集添加目标与联合指标，隔离场景独立执行、结果对比和调试', async ({
    page,
}) => {
    await openCatalog(page, true, true)
    const root = '**/api/aip/evals/suites'
    const audit = { creator: '小林', createTime: '2026-12-19T12:00:00+08:00' }
    await page.setViewportSize({ width: 1536, height: 932 })
    await page.route('**/api/aip/agent/*/function?release=3', (r) =>
        r.fulfill(ok({ release: 3, enabled: true, inputs: [] }))
    )
    const saves: unknown[] = [],
        runs: unknown[] = []
    const history: unknown[] = []
    await page.route(root + '/create', (r) => {
        const data = r.request().postDataJSON()
        saves.push(data)
        return r.fulfill(ok({ ...data, id: 'suite1', version: 1, audit }))
    })
    await page.route(root + '/suite1/runs?*', (r) =>
        r.fulfill(ok({ items: history, total: history.length }))
    )
    await page.route(root + '/suite1/run', (r) => {
        const data = r.request().postDataJSON()
        runs.push(data)
        const targets = ['采购助手', '订单助手']
        const run = {
            version: 1,
            id: 'run' + runs.length,
            startedAt: audit.createTime,
            audit,
            results: data.targets.map((n: number) => ({
                target: {
                    kind: 'AGENT',
                    name: targets[n - 1],
                    release: 3,
                    resourceId: n === 1 ? 'other' : 'order',
                    bindings: { question: 'input' },
                },
                caseNumber: 1,
                iteration: 1,
                status: n === 1 ? 'PASSED' : 'FAILED',
                elapsedMs: 230 + n * 15,
                modelCalls: 1,
                requestId: 'request' + n,
                errorCode: '',
                metrics: [
                    { name: '结果检查', status: 'PASSED' },
                    {
                        name: '格式检查',
                        status: n === 1 ? 'PASSED' : 'FAILED',
                        score: n === 1 ? 0 : 6,
                    },
                    { name: '隔离场景', status: 'PASSED' },
                ],
                changes: [
                    {
                        operation: 'EDIT',
                        object: 'Order/1',
                        properties: ['status'],
                    },
                ],
            })),
        }
        history.unshift(run)
        return r.fulfill(ok(run))
    })
    await page.route('**/api/aip/agent/*/runs/*/trace', (r) =>
        r.fulfill(
            ok({
                requestId: r.request().url().split('/').at(-2),
                release: 3,
                status: 'SUCCEEDED',
                elapsedMs: 245,
                spans: [
                    {
                        id: 1,
                        parentId: 0,
                        kind: 'AGENT',
                        name: '采购助手',
                        startMs: 0,
                        elapsedMs: 245,
                        status: 'SUCCEEDED',
                        errorCode: '',
                        inputs: ['question'],
                        output: '操作建议',
                        page: 0,
                    },
                ],
            })
        )
    )
    await button(page, '新建评估集').click()
    await page.getByLabel('评估集名称').fill('订单状态变更回归')
    for (const name of ['采购助手', '订单助手']) {
        await page.getByRole('button', { name: /添加目标函数/ }).click()
        if (name === '订单助手') {
            await page.getByLabel('搜索目标函数').fill('订单')
            await button(page, '查找目标函数').click()
        }
        await button(page, name + ' · V3').click()
        await button(page, '确定').click()
    }
    await button(page, '编辑用例参数').click()
    await button(page, '添加列').click()
    await page.getByLabel('用例列 3').fill('keyword')
    await button(page, '确定').click()
    await page.getByLabel('用例 1 · keyword').fill('已发货')
    for (const name of ['结果检查', '格式检查']) {
        await page.getByRole('button', { name: /添加评估器/ }).click()
        await page.getByLabel('指标名称').fill(name)
        if (name === '结果检查') {
            await page
                .getByRole('combobox', { name: '文本评估器' })
                .press('Enter')
            await page.getByRole('option', { name: '包含文本' }).click()
        } else {
            await page
                .getByRole('combobox', { name: '文本评估器' })
                .press('Enter')
            await page.getByRole('option', { name: '编辑距离' }).click()
            await page.getByRole('combobox', { name: '预期值' }).press('Enter')
            await page
                .getByRole('option', { name: 'expected', exact: true })
                .click()
        }
        await button(page, '确定').click()
    }
    await page
        .getByLabel('用例 1 · expected')
        .fill(
            '[{"operation":"EDIT","object":"Order/1","properties":{"status":"已发货"}}]'
        )
    await button(page, '配置场景').click()
    await page.getByRole('button', { name: /添加准备操作/ }).click()
    for (const label of ['准备操作', '预期变更']) {
        await page.getByLabel(label + '对象').fill('Order/1')
        await page.getByLabel(label + '属性名').fill('status')
        await page
            .getByLabel(label + '属性值')
            .fill(label === '预期变更' ? '已发货' : '待发货')
    }
    await page.getByRole('combobox', { name: '预期变更操作' }).press('Enter')
    await page.getByRole('option', { name: '修改' }).click()
    await page
        .getByRole('dialog')
        .getByRole('combobox', { name: 'input', exact: true })
        .press('Enter')
    await page.getByRole('option', { name: 'Order/1.status' }).click()
    await shot(page, 'suite-scenario')
    await button(page, '应用场景').click()
    await shot(page, 'suite-editor')
    await button(page, '保存并运行').click()
    await expect(button(page, '确认运行')).toBeDisabled()
    expect(saves[0]).toMatchObject({
        version: 0,
        definition: {
            name: '订单状态变更回归',
            columns: ['input', 'expected', 'keyword'],
            targets: [{ resourceId: 'other' }, { resourceId: 'order' }],
            metrics: [{ name: '结果检查' }, { name: '格式检查' }],
            cases: [
                {
                    scenario: {
                        inputs: { input: 'Order/1.status' },
                        expected: [
                            {
                                operation: 'EDIT',
                                object: 'Order/1',
                                properties: { status: '已发货' },
                            },
                        ],
                    },
                },
            ],
        },
    })
    await page.getByText(/确认按所选版本执行/).click()
    await button(page, '确认运行').click()
    await expect(page.getByText('100%')).toBeVisible()
    expect(runs[0]).toMatchObject({
        targets: [1, 2],
        caseNumber: 0,
        version: 1,
        confirmed: true,
    })
    await shot(page, 'suite-results')
    await page.getByText('仅看未通过和错误').click()
    await expect(button(page, '调试')).toHaveCount(1)
    await button(page, '调试').click()
    await page
        .getByRole('dialog')
        .getByText('隔离场景', { exact: true })
        .click()
    await expect(page.getByText(/EDIT · Order\/1 status/)).toBeVisible()
    await button(page, '返回运行结果').click()
    await button(page, '运行评估集').click()
    await page.getByText(/确认按所选版本执行/).click()
    await page
        .getByRole('dialog')
        .getByText(/订单助手 · 助手 V3/)
        .click()
    await expect(button(page, '确认运行')).toBeDisabled()
    await page.getByText(/确认按所选版本执行/).click()
    await button(page, '确认运行').click()
    await expect(page.getByText('0%', { exact: true })).toHaveCount(0)
    await expect(button(page, '调试')).toHaveCount(1)
    expect(runs[1]).toMatchObject({ targets: [1] })
})

async function openSaved(page: Page, editable: boolean) {
    const root = '**/api/aip/evals/suites'
    const audit = { creator: '小林', createTime: '2026-12-19T12:00:00+08:00' }
    const row = {
        id: 'saved',
        name: '每日回归',
        version: 4,
        targetCount: 1,
        metricCount: 1,
        caseCount: 1,
        updatedAt: audit.createTime,
        audit,
    }
    const definition = {
        name: row.name,
        targets: [
            {
                kind: 'AGENT',
                resourceId: 'order',
                name: '订单助手',
                release: 3,
                bindings: { question: 'input' },
            },
        ],
        cases: [
            { name: '下单', values: { expected: '已付款', input: '订单状态' } },
        ],
        metrics: [
            {
                name: '包含状态',
                matchMode: 'CONTAINS',
                expectedColumn: 'expected',
            },
        ],
        columns: ['input', 'expected'],
    }
    await openCatalog(page, editable, true)
    await expect(page.getByText('暂无评估集')).toBeVisible()
    await page.route(root + '/list?*', (r) =>
        r.fulfill(
            ok({
                items: [row, { ...row, id: 'other', name: '订单回归' }],
                total: 2,
            })
        )
    )
    await page.route(root + '/saved', (r) =>
        r.fulfill(ok({ id: 'saved', definition, audit, version: 4 }))
    )
    await button(page, '搜索').click()
    await expect(button(page, '订单回归')).toBeVisible()
    await button(page, row.name).click()
    await expect(page.getByLabel('评估集名称')).toHaveValue(row.name)
    return { root, audit }
}
test('多评估集只读权限和独立历史，禁止运行与修改', async ({ page }) => {
    await page.emulateMedia({ colorScheme: 'dark' })
    const { root } = await openSaved(page, false)
    await expect(button(page, '删除评估集')).toHaveCount(0)
    await expect(button(page, '保存')).toHaveCount(0)
    await expect(button(page, '运行评估集')).toHaveCount(0)
    await expect(page.getByLabel('下单 · input')).toBeDisabled()
    await page.route(root + '/saved/runs?*', (r) =>
        r.fulfill(ok({ items: [], total: 0 }))
    )
    await page.getByRole('tab', { name: '运行结果' }).click()
    await expect(page.getByText('暂无运行结果。')).toBeVisible()
})
test('多评估集编辑列名同步映射并按最新版本删除', async ({ page }) => {
    const { root, audit } = await openSaved(page, true)
    const saves: unknown[] = [],
        removed: unknown[] = []
    await page.route(root + '/saved/update', (r) => {
        const body = r.request().postDataJSON()
        saves.push(body)
        return r.fulfill(ok({ ...body, id: 'saved', version: 5, audit }))
    })
    await page.route(root + '/saved/delete', (r) => {
        removed.push(r.request().postDataJSON())
        return r.fulfill(ok(true))
    })
    await button(page, '编辑用例参数').click()
    await page.getByLabel('用例列 1').fill('question')
    await button(page, '确定').click()
    await expect(page.getByLabel('下单 · question')).toHaveValue('订单状态')
    await button(page, '保存').click()
    await expect(page.getByText('V5', { exact: true })).toBeVisible()
    expect(saves[0]).toMatchObject({
        version: 4,
        definition: {
            targets: [{ bindings: { question: 'question' } }],
            columns: ['question', 'expected'],
        },
    })
    await button(page, '删除评估集').click()
    await page.getByRole('dialog').getByRole('button', { name: '删除' }).click()
    await expect(page.getByLabel('搜索评估集')).toBeVisible()
    expect(removed).toEqual([{ version: 5 }])
})

test('多评估集精确匹配可独立设置布尔目标、大小写和空白', async ({ page }) => {
    const { root, audit } = await openSaved(page, true)
    await page.route(root + '/saved/update', (r) =>
        r.fulfill(
            ok({
                ...r.request().postDataJSON(),
                id: 'saved',
                version: 5,
                audit,
            })
        )
    )
    await button(page, '包含状态').click()
    const dialog = page.getByRole('dialog', { name: '编辑评估器' })
    await dialog.getByRole('combobox', { name: '文本评估器' }).press('Enter')
    await page.getByRole('option', { name: '精确匹配' }).click()
    await dialog.getByText('忽略大小写').click()
    await dialog.getByText('忽略空白').click()
    await dialog.getByText('假', { exact: true }).click()
    await button(page, '确定').click()
    const updated = page.waitForRequest(root + '/saved/update')
    await button(page, '保存').click()
    expect((await updated).postDataJSON().definition.metrics).toMatchObject([
        {
            matchMode: 'EXACT',
            goal: false,
            ignoreCase: true,
            ignoreWhitespace: true,
            expectedColumn: 'expected',
        },
    ])
    await expect(page.getByText('V5', { exact: true })).toBeVisible()
})
