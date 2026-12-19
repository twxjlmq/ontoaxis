import { expect, test, type Page } from '@playwright/test'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
const audit = { creator: '林', createTime: '2026-12-19T11:00:00+08:00' }
async function setup(page: Page, { canPublish = true, numeric = false } = {}) {
    const prompt = numeric
        ? '两个数字相等得 1 分，否则为 0 分'
        : '比较两段文本是否相等'
    const inputType = numeric ? 'NUMBER' : 'STRING'
    const outputType = numeric ? 'NUMBER' : 'BOOLEAN'
    const draft = {
        name: '对比答案',
        code: 'CompareAnswer',
        description: prompt,
        inputs: ['actual', 'expected'].map((name) => ({
            name,
            type: inputType,
            description: '',
        })),
        outputType,
        blocks: [
            {
                name: 'same',
                operator: 'EQ',
                arguments: ['actual', 'expected'].map((value) => ({
                    kind: 'REF',
                    value,
                })),
            },
        ],
        tests: [
            {
                name: '相同',
                inputs: { actual: '1', expected: '1' },
                expected: numeric ? '1' : 'true',
            },
        ],
    }
    if (numeric)
        draft.blocks.push({
            name: 'score',
            operator: 'IF',
            arguments: [
                { kind: 'REF', value: 'same' },
                { kind: 'NUMBER', value: '1' },
                { kind: 'NUMBER', value: '0' },
            ],
        })
    const ctx = page.context()
    await mockWorkspace(ctx)
    const modules = [
        {
            id: 'evals',
            name: 'AIP Evals',
            routePath: '/aip/evals',
            accessPermissionCode: 'aip:agent:read',
            ops: ['update', 'execute'],
        },
        {
            id: 'functions',
            name: 'Logic',
            routePath: '/logic/functions',
            accessPermissionCode: 'logic:function:read',
            ops: [
                'create',
                'update',
                'execute',
                ...(canPublish ? ['publish'] : []),
            ],
        },
    ].map(({ ops, ...m }, index) => ({
        ...m,
        parentId: 'aip',
        menuType: 'PAGE',
        icon: 'lucide:flask-conical',
        enabled: true,
        sortOrder: index + 1,
        operations: ops.map((op, k) => ({
            name: op,
            sortOrder: k,
            operationTypeId: op,
            operationCode: op,
            enabled: true,
            permissionCode: m.accessPermissionCode.replace(/read$/, op),
        })),
    }))
    await ctx.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'system:llm-provider:execute',
                ...modules.flatMap((m) => [
                    m.accessPermissionCode,
                    ...m.operations.map((op) => op.permissionCode),
                ]),
            ])
        )
    )
    await ctx.route('**/api/system/navigation/list', (r) =>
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
                    ...modules,
                ])
            )
        )
    )
    await ctx.route('**/api/system/llm-provider/models', (r) =>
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
    const suite = '**/api/aip/evals/suites'
    const definition = {
        name: '状态回归',
        columns: ['input', 'expected'],
        targets: [
            {
                kind: 'AGENT',
                resourceId: 'order',
                release: 3,
                name: '订单助手',
                bindings: { question: 'input' },
            },
        ],
        cases: [
            {
                name: '下单',
                values: { input: '原文不能外发', expected: '已付款' },
            },
        ],
        metrics: [],
    }
    await page.route(suite + '/list?*', (r) =>
        r.fulfill(
            ok({
                items: [
                    {
                        id: 'saved',
                        version: 4,
                        name: definition.name,
                        targetCount: 1,
                        metricCount: 0,
                        caseCount: 1,
                        updatedAt: audit.createTime,
                        audit,
                    },
                ],
                total: 1,
            })
        )
    )
    await page.route(suite + '/saved', (r) =>
        r.fulfill(ok({ id: 'saved', version: 4, definition, audit }))
    )
    await page.route(suite + '/saved/update', (r) =>
        r.fulfill(
            ok({
                ...r.request().postDataJSON(),
                version: 5,
                id: 'saved',
                audit,
            })
        )
    )
    const requests: unknown[] = [],
        writes: unknown[] = []
    await page.route(suite + '/suggest-function', (r) => {
        requests.push(r.request().postDataJSON())
        return r.fulfill(ok(draft))
    })
    const root = '**/api/logic/function'
    const summary = {
        id: 'f',
        version: 1,
        release: 0,
        owner: '林',
        name: draft.name,
        code: draft.code,
        description: draft.description,
        changed: true,
        audit,
    }
    let saved = draft
    let valid = true,
        signature = true
    await page.route(root + '/create', (r) => {
        const body = r.request().postDataJSON()
        writes.push(body)
        saved = body.definition
        summary.name = saved.name
        return r.fulfill(ok({ summary, definition: saved }))
    })
    await ctx.route(root + '/f/detail?*', (r) =>
        r.fulfill(
            ok({
                summary,
                definition:
                    signature ||
                    new URL(r.request().url()).searchParams.get('release') ===
                        '0'
                        ? saved
                        : { ...saved, inputs: [] },
            })
        )
    )
    await page.route(root + '/f/test', (r) => {
        writes.push(r.request().postDataJSON())
        return r.fulfill(
            ok({
                value: '',
                run: {
                    id: 'test',
                    functionId: 'f',
                    version: 1,
                    release: 0,
                    mode: 'TEST',
                    caller: 'LOGIC',
                    status: valid ? 'SUCCEEDED' : 'FAILED',
                    message: '',
                    elapsedUs: 25,
                    audit,
                },
                steps: [],
                assertions: [
                    {
                        name: '相同',
                        passed: valid,
                        actual: valid ? draft.tests[0].expected : 'false',
                        message: '',
                    },
                ],
            })
        )
    })
    await page.route(root + '/f/publish', (r) => {
        writes.push(r.request().postDataJSON())
        Object.assign(summary, { version: 2, release: 1, changed: false })
        return r.fulfill(ok({ summary, definition: saved }))
    })
    await page.goto('/aip/evals')
    await button(page, '状态回归').click()
    await button(page, '＋ 添加评估器').click()
    await button(page, 'AI 生成评估函数').click()
    await expect(button(page, '确认发送并生成')).toBeDisabled()
    await page.getByRole('combobox', { name: '生成模型' }).click()
    await page.getByRole('option', { name: '本地模型 · chat · V3' }).click()
    await page.getByLabel('评估要求').fill(prompt)
    if (numeric) {
        await page.getByText('数字', { exact: true }).click()
        await page.getByText('数值评分', { exact: true }).click()
    }
    expect(requests).toHaveLength(0)
    await button(page, '确认发送并生成').click()
    const dialog = page.getByRole('dialog', { name: '审核评估函数' })
    await expect(dialog).toContainText('same = 等于(actual, expected)')
    expect(requests).toEqual([
        {
            model: {
                providerId: 'registered',
                providerVersion: 3,
                model: 'chat',
            },
            instructions: prompt,
            inputType,
            outputType,
            confirmed: true,
        },
    ])
    expect(writes).toHaveLength(0)
    await dialog.getByLabel('函数名称', { exact: true }).fill('订单一致性')
    await button(page, '保存为 Logic 草稿').click()
    await expect(button(page, '运行单元测试')).toBeEnabled()
    expect(writes).toEqual([
        { version: 0, definition: { ...draft, name: '订单一致性' } },
    ])
    return {
        writes,
        dialog,
        setValid: (v: boolean) => (valid = v),
        setSignature: (v: boolean) => (signature = v),
    }
}

test('AI 自定义评估函数只在审核后保存，测试、发布、绑定逐步确认', async ({
    page,
}) => {
    const { writes, dialog, setValid, setSignature } = await setup(page)
    await expect(button(page, '发布函数')).toBeDisabled()
    setValid(false)
    await button(page, '运行单元测试').click()
    await expect(dialog).toContainText('未全部通过')
    await expect(button(page, '发布函数')).toBeDisabled()
    setValid(true)
    await button(page, '运行单元测试').click()
    await expect(dialog.getByText('全部通过', { exact: true })).toBeVisible()
    await button(page, '发布函数').click()
    await page
        .getByRole('dialog', { name: '发布评估函数' })
        .getByRole('button', { name: '取消' })
        .click()
    expect(writes).toHaveLength(3)
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('grader-review.png'),
            animations: 'disabled',
        })
    await button(page, '发布函数').click()
    await button(page, '确认发布').click()
    await expect(button(page, '使用 V1 作为评估器')).toBeVisible()
    expect(writes[3]).toEqual({ version: 1 })
    setSignature(false)
    await button(page, '使用 V1 作为评估器').click()
    await expect(dialog).toContainText('发布版本或签名已变化')
    setSignature(true)
    await button(page, '使用 V1 作为评估器').click()
    await expect(
        page.getByRole('dialog', { name: '添加评估器' })
    ).toContainText('订单一致性 · V1')
    await button(page, '确定').click()
    const saving = page.waitForRequest('**/evals/suites/saved/update')
    await button(page, '保存').click()
    expect((await saving).postDataJSON().definition.metrics[0]).toMatchObject({
        name: '订单一致性',
        matchMode: 'FUNCTION',
        expectedColumn: 'expected',
        grader: {
            resourceId: 'f',
            version: 1,
            bindings: { actual: 'actual', expected: 'expected' },
        },
    })
})

test('数字评估函数可设置评分阈值后应用到评估器', async ({ page }) => {
    const { dialog } = await setup(page, { numeric: true })
    await expect(dialog).toContainText('score = 如果…则…否则(same, 1, 0)')
    await button(page, '运行单元测试').click()
    await button(page, '发布函数').click()
    await button(page, '确认发布').click()
    await button(page, '使用 V1 作为评估器').click()
    const score = page
        .getByRole('dialog', { name: '添加评估器' })
        .getByRole('spinbutton')
    await score.fill('0.8')
    await score.blur()
    await button(page, '确定').click()
    const saving = page.waitForRequest('**/evals/suites/saved/update')
    await button(page, '保存').click()
    expect((await saving).postDataJSON().definition.metrics[0]).toMatchObject({
        threshold: 0.8,
        matchMode: 'FUNCTION',
        grader: { direction: 'MIN', version: 1, resourceId: 'f' },
    })
})

test('无发布授权仍可保存、在新标签打开 Logic 设计器并保留原编辑页', async ({
    page,
}) => {
    await page.emulateMedia({ colorScheme: 'dark' })
    const { writes, dialog } = await setup(page, { canPublish: false })
    await expect(page.locator('html')).toHaveClass(/dark/)
    await page.setViewportSize({ width: 420, height: 760 })
    await expect
        .poll(() => dialog.evaluate((el) => el.scrollWidth <= el.clientWidth))
        .toBe(true)
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('grader-dark.png'),
            animations: 'disabled',
        })
    await page.setViewportSize({ width: 1280, height: 720 })
    await expect(button(page, '发布函数')).toHaveCount(0)
    const opening = page.waitForEvent('popup')
    await button(page, '在 Logic 中打开').click()
    const editor = await opening
    await expect(editor).toHaveURL(/\/logic\/functions\/design\/f$/)
    await expect(
        editor.getByRole('heading', { name: '订单一致性' })
    ).toBeVisible()
    await editor.close()
    await page.evaluate(() => {
        window.open = () => null
    })
    await button(page, '在 Logic 中打开').click()
    await expect(page.getByText(/浏览器阻止了新标签页/)).toBeVisible()
    await expect(dialog).toBeVisible()
    expect(writes).toHaveLength(1)
})
