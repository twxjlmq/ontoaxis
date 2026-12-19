import { openDesignerTab } from './fixtures/designer'
import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
import { readFile } from 'node:fs/promises'

const now = '2026-12-18T09:30:00+08:00'
const names = ['order_id', 'customer', 'amount', 'status', 'order_date']
const labels = ['订单号', '客户名称', '订单金额', '支付状态', '下单日期']
const plan = {
    flowId: 'orders',
    name: '订单清洗',
    release: 2,
    sql: 'SELECT "order_id" FROM cleaned WHERE "status" = ?',
    fields: names.map((name, i) => ({
        name,
        type: ['varchar', 'varchar', 'decimal(18,2)', 'varchar', 'date'][i],
        origin: 'raw.' + name,
    })),
    inputs: [
        {
            sourceId: 'erp',
            tableId: 'raw',
            fingerprint: 'a'.repeat(64),
            sourceVersion: 2,
        },
    ],
}
const fields = names.map((name, i) => ({
    name,
    meaning: labels[i],
    unit: i === 2 ? '元' : '',
    timeBasis: '',
    required: i === 0,
    unique: i === 0,
}))
async function open(page: Page, readOnly = false, deep = false) {
    await configurationWorkspace(page.context(), readOnly)
    if (readOnly)
        await page
            .context()
            .route('**/api/access/current-permission/list', (route) =>
                route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: ['dataset:definition:read'],
                    },
                })
            )
    const summary = {
        id: 'sales',
        name: '销售明细',
        description: '销售订单的付款状态、金额和客户信息。',
        category: '销售',
        grain: '一笔订单',
        owner: '张三',
        version: 1,
        currentVersion: 2,
        latestVersion: 2,
        audit: {
            creator: '数据集创建者',
            createTime: now,
            updater: '元数据编辑者',
            updateTime: now,
        },
    }
    let deleted = false
    const requests: Record<string, unknown>[] = []
    await page
        .context()
        .route('**/api/dataset/definition/**', async (route) => {
            const req = route.request(),
                url = new URL(req.url()),
                path = url.pathname.split('/definition/')[1]
            let data: unknown
            if (path === 'list') {
                expect(url.searchParams.has('archived')).toBe(false)
                data = {
                    items: deleted ? [] : [summary],
                    total: deleted ? 0 : 1,
                }
            } else if (path === 'outputs') {
                expect(url.searchParams.get('flowId')).toBe(plan.flowId)
                data = [{ ...summary, outputId: 'output' }]
            } else if (path === 'sales/detail' || path === 'sales/logic') {
                if (readOnly) expect(path).toBe('sales/detail')
                const logic = path === 'sales/logic'
                const revision =
                    Number(url.searchParams.get('revision')) ||
                    summary.currentVersion
                data = {
                    ...summary,
                    summary,
                    revision,
                    plan: logic
                        ? plan
                        : {
                              ...plan,
                              sql: '',
                              name: '',
                              flowId: '',
                              inputs: [],
                              fields: plan.fields.map((f) => ({
                                  ...f,
                                  origin: '',
                              })),
                          },
                    fields:
                        revision === 1
                            ? fields.map((f) => ({ ...f, meaning: f.name }))
                            : fields,
                    versions: [summary.currentVersion, 1].map((revision) => ({
                        revision,
                        publishedAt: now,
                        audit: { creator: '版本发布者', createTime: now },
                        flowName: logic ? plan.name : '',
                        release: 2,
                    })),
                }
            } else if (path === 'sales/mappings') {
                data = ['Order V2 · 数据集 V1']
            } else if (path === 'sales/update') {
                const body = req.postDataJSON()
                expect(body).toMatchObject({
                    version: 1,
                    flowId: 'orders',
                    release: 2,
                    fields,
                    description: '新描述',
                })
                expect(body).not.toHaveProperty('sql')
                expect(body).not.toHaveProperty('audit')
                summary.version++
                summary.currentVersion = summary.latestVersion = 3
                summary.description = body.description
                data = summary
            } else if (path === 'sales/preview' || path === 'sales/export') {
                expect(readOnly).toBe(false)
                const body = req.postDataJSON()
                requests.push(body)
                const rows = body.field
                    ? [['=1+1', '远海物流', '1200.00', '已支付', '2026-12-18']]
                    : Array.from({ length: 24 }, (_, i) => [
                          'SO-' + (20031 + i),
                          [
                              '北辰科技',
                              '广源机械',
                              '远海物流',
                              '华新包装',
                              '鑫达制造',
                          ][i % 5],
                          (i + 1) * 1800 + 200 + '.00',
                          ['已支付', '已支付', '待支付', '已退款'][i % 4],
                          '2026-12-' + (18 - (i % 8)),
                      ])
                data = {
                    id: body.requestId,
                    startedAt: now,
                    rows,
                    nullCounts: names.map(() => 0),
                    distinctCounts: names.map(
                        (_, i) => new Set(rows.map((r) => r[i])).size
                    ),
                    issues: [],
                    truncated: false,
                }
            } else if (path === 'sales/runs') {
                data = [
                    {
                        id: 'r',
                        purpose: 'PREVIEW',
                        status: 'SUCCEEDED',
                        audit: { creator: '该次执行者', createTime: now },
                        revision: 2,
                        scope: '等值筛选',
                        startedAt: now,
                        rowCount: 1,
                        truncated: false,
                        report: '质量提示 0 项',
                        retryOf: '',
                    },
                ]
            } else if (path === 'sales/delete') {
                expect(req.postDataJSON()).toEqual({ version: summary.version })
                deleted = true
            } else throw new Error(path)
            await route.fulfill({ json: { code: 200, msg: '成功', data } })
        })
    await page.goto('/dataset/definitions' + (deep ? '?datasetId=sales' : ''))
    return requests
}
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
const item = (page: Page, name: string) =>
    page.getByRole('menuitem', { name, exact: true })
test('预览表列菜单与单元格按全表条件查询，导出使用同一筛选和排序', async ({
    page,
}) => {
    await page.setViewportSize({ width: 1536, height: 980 })
    const requests = await open(page)
    await expect(page.getByText(/归档|回退|发布新版本/)).toHaveCount(0)
    await button(page, '销售明细').click()
    await expect(button(page, 'SO-20031')).toBeVisible()
    await expect(page.getByRole('dialog')).toHaveCount(0)
    await page.getByRole('textbox', { name: '搜索列' }).fill('order_id')
    await expect(button(page, 'amount 列菜单')).toHaveCount(0)
    await page.getByRole('textbox', { name: '搜索列' }).fill('')
    await button(page, 'amount 列菜单').click()
    await item(page, '降序排列').click()
    await expect
        .poll(() => requests.at(-1))
        .toMatchObject({ sortField: 'amount', sortDirection: 'DESC' })
    await button(page, 'SO-20031').click()
    await item(page, '排除此值').click()
    await expect
        .poll(() => requests.at(-1))
        .toMatchObject({ field: 'order_id', value: 'SO-20031', exclude: true })
    await button(page, 'order_id 列菜单').click()
    await item(page, '筛选').click()
    await page.getByRole('textbox', { name: '筛选值' }).fill('A')
    await page.getByText('等于', { exact: true }).click()
    await button(page, '应用').click()
    const expected = {
        revision: 2,
        field: 'order_id',
        value: 'A',
        exclude: false,
        sortField: 'amount',
        sortDirection: 'DESC',
        limit: 50,
    }
    await expect.poll(() => requests.at(-1)).toMatchObject(expected)
    await button(page, '导出 CSV').click()
    const pending = page.waitForEvent('download')
    await button(page, '确认导出').click()
    const download = await pending
    expect(requests.at(-1)).toMatchObject(expected)
    expect(await readFile(await download.path(), 'utf8')).toContain("'=1+1")
})
test('从部署输出打开预览，查看列统计、运行汇总、SQL、对象映射和版本差异', async ({
    page,
}) => {
    await page.setViewportSize({ width: 1536, height: 980 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await open(page, false, true)
    await expect(page.getByText('数据集创建者')).toBeVisible()
    await expect(page.getByText('元数据编辑者')).toBeVisible()
    await button(page, 'customer 列菜单').click()
    await item(page, '查看统计').click()
    await expect(page.getByText('值分布')).toBeVisible()
    await page.getByText('列', { exact: true }).click()
    await expect(page.getByText('空值 0 · 非空去重 5')).toBeVisible()
    await page.getByRole('tab', { name: '历史记录' }).click()
    await expect(page.getByText('运行总数')).toBeVisible()
    await page.getByRole('button', { name: /预览 · 成功/ }).click()
    await expect(page.getByText('质量提示 0 项')).toBeVisible()
    await expect(page.getByText('该次执行者')).toBeVisible()
    await expect(page.getByText('版本发布者').first()).toBeVisible()
    await button(page, 'SQL 预览').click()
    await expect(page.getByText(plan.sql)).toBeVisible()
    await page.getByText('对象映射', { exact: true }).click()
    await expect(page.getByText('Order V2 · 数据集 V1')).toBeVisible()
    await page.getByRole('tab', { name: '比较' }).click()
    await expect(page.getByText('架构比较')).toBeVisible()
    await expect(page.getByRole('cell', { name: /订单号/ })).toBeVisible()
    await button(page, '所有操作').click()
    await expect(item(page, '创建对象类型')).toBeVisible()
    await item(page, '编辑元数据').click()
    await expect(page.getByLabel('order_id 必填')).toBeDisabled()
    await expect(page.getByLabel('amount 单位')).toBeDisabled()
    await page
        .getByRole('textbox', { name: '描述', exact: true })
        .fill('新描述')
    await button(page, '保存').click()
    await expect(
        page.getByRole('cell', { name: '订单号', exact: true })
    ).toBeVisible()
    await button(page, '所有操作').click()
    await item(page, '删除数据集').click()
    await button(page, '确认删除').click()
    await expect(page.getByText('尚无数据集')).toBeVisible()
})
test('从数据集打开来源管道，右键输出返回同一数据集', async ({ page }) => {
    await open(page, false, true)
    await page.context().route('**/api/pipeline/flow/orders/detail*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    id: plan.flowId,
                    name: plan.name,
                    description: '订单清洗',
                    version: 3,
                    publishedVersion: plan.release,
                    nodes: [
                        {
                            id: 'source',
                            kind: 'SOURCE',
                            sourceId: 'erp',
                            tableId: 'raw',
                            label: '订单库',
                            inputs: [],
                            x: 0,
                            y: 0,
                        },
                        {
                            id: 'output',
                            kind: 'OUTPUT',
                            label: '销售明细',
                            inputs: ['source'],
                            x: 300,
                            y: 0,
                        },
                    ],
                },
            },
        })
    )
    page = await openDesignerTab(page, '探索管道')
    await expect(page.getByRole('textbox', { name: '管道名称' })).toHaveValue(
        plan.name
    )
    await page
        .locator('.ont-step[data-kind="OUTPUT"]')
        .click({ button: 'right' })
    await expect(page.getByText('销售明细 · v2')).toBeVisible()
    await button(page, '打开').click()
    await expect(button(page, 'customer 列菜单')).toBeVisible()
})

test('窄屏只读身份可查看架构与历史，无执行和修改入口', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    const requests = await open(page, true)
    await button(page, '打开').click()
    await expect(
        page.getByRole('cell', { name: '订单号', exact: true })
    ).toBeVisible()
    await expect(
        page.getByRole('tab', { name: '预览', exact: true })
    ).toHaveCount(0)
    await expect(
        page.getByRole('button', {
            name: /所有操作|编辑元数据|导出 CSV|探索管道|SQL 预览/,
        })
    ).toHaveCount(0)
    await page.getByRole('tab', { name: '历史记录' }).click()
    await expect(
        page.getByRole('cell', { name: 'V2 · 当前', exact: true })
    ).toBeVisible()
    expect(requests).toHaveLength(0)
    expect(
        await page.evaluate(() => document.body.scrollWidth)
    ).toBeLessThanOrEqual(390)
})
test('上游读取失败后重试原条件，撤销来源权限后移除 SQL 和业务行', async ({
    page,
}) => {
    const requests = await open(page)
    let previous = ''
    await page.context().route(
        '**/api/dataset/definition/sales/preview',
        (route) => {
            previous = route.request().postDataJSON().requestId
            return route.fulfill({
                status: 503,
                json: { code: 503, msg: '来源不可用' },
            })
        },
        { times: 1 }
    )
    await button(page, '销售明细').click()
    await button(page, '按原条件重试').click()
    await expect(button(page, 'SO-20031')).toBeVisible()
    expect(requests[0].retryOf).toEqual(previous)
    await button(page, 'SQL 预览').click()
    await expect(page.getByText(plan.sql)).toBeVisible()
    await page
        .context()
        .route('**/api/access/current-permission/list', (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: ['dataset:definition:read'],
                },
            })
        )
    const reduced = page.waitForResponse((response) =>
        response.url().includes('sales/detail?')
    )
    await button(page, '刷新权限与菜单').click()
    await button(page, '销售明细').click()
    await reduced
    await expect(page.getByText(plan.sql)).toHaveCount(0)
    await expect(button(page, 'SO-20031')).toHaveCount(0)
    await expect(
        page.getByRole('cell', { name: '订单号', exact: true })
    ).toBeVisible()
})
async function quality(page: Page, readOnly = false) {
    const submitted: unknown[] = []
    await page.route('**/api/dataset/definition/sales/quality*', (route) => {
        const req = route.request()
        const body = req.method() === 'POST' ? req.postDataJSON() : undefined
        const revision =
            body?.revision ||
            Number(new URL(req.url()).searchParams.get('revision'))
        if (body) submitted.push(body)
        const rule = body
            ? { ...body, version: 1 }
            : {
                  revision,
                  version: 0,
                  minimumRows: 0,
                  maximumRows: 0,
                  changePercent: 0,
              }
        const reports = ['PASSED', 'WARNING', 'FAILED'].map((status, i) => ({
            status,
            id: '读取-' + revision + '-' + i,
            startedAt: now,
            revision,
            ruleVersion: 0,
            rowCount: i * 10,
            reason: ['无质量问题', '存在质量提示', '达到读取上限'][i],
        }))
        return route.fulfill({
            json: { code: 200, msg: '成功', data: { rule, reports } },
        })
    })
    await open(page, readOnly, true)
    await page.getByRole('tab', { name: '详情' }).click()
    await page.getByText('质量检查', { exact: true }).click()
    await expect(page.getByText('检查报告 · 数据集 V2')).toBeVisible()
    await expect(page.getByText('读取-2-1')).toBeVisible()
    return submitted
}
test('质量检查按版本隔离，历史版本可配置，阈值冲突禁止提交', async ({
    page,
}) => {
    await page.setViewportSize({ width: 1500, height: 870 })
    const writes = await quality(page)
    await expect(page.getByRole('cell', { name: '存在质量提示' })).toBeVisible()
    await page.getByRole('combobox', { name: '查看版本' }).press('Enter')
    await page.getByRole('option', { name: 'V1', exact: true }).click()
    await expect(page.getByText('读取-1-1')).toBeVisible()
    await expect(page.getByText('读取-2-1')).toHaveCount(0)
    await button(page, '配置规则').click()
    await page.getByRole('spinbutton', { name: '最少行数' }).fill('50')
    await page.getByRole('spinbutton', { name: /最多行数/ }).fill('10')
    await page.getByRole('spinbutton', { name: /变化幅度/ }).focus()
    await expect(page.getByText('最多行数不能小于最少行数。')).toBeVisible()
    await expect(button(page, '保存')).toBeDisabled()
    await page.getByRole('spinbutton', { name: /最多行数/ }).fill('500')
    await page.getByRole('spinbutton', { name: /变化幅度/ }).fill('15')
    await page.getByRole('spinbutton', { name: /变化幅度/ }).blur()
    await button(page, '保存').click()
    await expect(page.getByText('± 15%')).toBeVisible()
    expect(writes).toEqual([
        {
            revision: 1,
            version: 0,
            minimumRows: 50,
            maximumRows: 500,
            changePercent: 15,
        },
    ])
    await page.screenshot({
        animations: 'disabled',
        path: test.info().outputPath('quality.png'),
    })
})
test('质量检查仅有数据集读取权限时可看报告，不可改规则', async ({ page }) => {
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.setViewportSize({ width: 970, height: 810 })
    await quality(page, true)
    await expect(button(page, '配置规则')).toHaveCount(0)
    await expect(
        page.getByRole('cell', { name: '失败', exact: true })
    ).toBeVisible()
    await page.screenshot({
        animations: 'disabled',
        path: test.info().outputPath('quality-readonly.png'),
    })
})

test('按字段追溯来源，比较版本并标记依赖不全、路径变化和对象属性影响', async ({
    page,
}) => {
    await page.setViewportSize({ width: 1590, height: 920 })
    const reply = (data: unknown) => ({
        json: { code: 200, msg: '成功', data },
    })
    await page.route(
        '**/api/dataset/definition/sales/field-lineage?*',
        (route) => {
            const revision = Number(
                new URL(route.request().url()).searchParams.get('revision')
            )
            const base = {
                field: 'amount',
                type: 'integer',
                sources: ['raw.amount'],
                nodes: ['source', 'output'],
                complete: true,
            }
            return route.fulfill(
                reply([
                    revision === 1
                        ? base
                        : {
                              ...base,
                              type: 'decimal(18,2)',
                              sources: ['payments.total'],
                              nodes: ['source', 'normalize', 'output'],
                          },
                    {
                        ...base,
                        field: 'customer',
                        complete: false,
                        sources: [],
                    },
                    {
                        ...base,
                        field: revision === 1 ? 'old_code' : 'new_code',
                    },
                    { ...base, field: 'order_id', sources: ['raw.id'] },
                ])
            )
        }
    )
    await page.route('**/api/object/type/field-impact?*', (route) => {
        const params = new URL(route.request().url()).searchParams
        expect(params.get('revision')).toBe('2')
        expect(params.get('datasetId')).toBe('sales')
        return route.fulfill(
            reply([
                {
                    field: 'amount',
                    typeCode: 'Order',
                    release: 5,
                    property: 'totalAmount',
                },
            ])
        )
    })
    await open(page, false, true)
    await page.getByRole('tab', { name: '详情' }).click()
    await page.getByText('字段血缘', { exact: true }).click()
    await expect(page.getByText('Order.totalAmount · V5')).toBeVisible()
    await expect(page.getByText(/部分来源未知/)).toBeVisible()
    await page.getByRole('combobox', { name: '对比血缘版本' }).press('Enter')
    await page.getByRole('option', { name: 'V1', exact: true }).last().click()
    const amount = page.getByRole('row', { name: /类型变化/ })
    await expect(amount).toContainText('来源变化')
    await expect(amount).toContainText('路径变化')
    await expect(amount).toContainText('source → normalize → output')
    await expect(page.getByRole('row', { name: /new_code/ })).toContainText(
        '新增'
    )
    await expect(page.getByRole('row', { name: /old_code/ })).toContainText(
        '移除'
    )
    await page.getByText('仅显示差异', { exact: true }).click()
    await expect(page.getByRole('row', { name: /order_id/ })).toHaveCount(0)
    await expect(page.getByRole('row', { name: /customer/ })).toContainText(
        '来源未知'
    )
    await page.screenshot({
        path: test.info().outputPath('field-lineage.png'),
        animations: 'disabled',
    })
    await page.getByRole('textbox', { name: '搜索列或来源' }).fill('payments')
    await expect(page.getByRole('row', { name: /customer/ })).toHaveCount(0)
    await expect(amount).toBeVisible()
})
test('数据集架构只读且缺少来源许可时不展示字段血缘', async ({ page }) => {
    await open(page, true, true)
    await page.getByRole('tab', { name: '详情' }).click()
    await expect(page.getByText('架构', { exact: true })).toBeVisible()
    await expect(page.getByText('字段血缘', { exact: true })).toHaveCount(0)
})

test('下游映射查询失败仍可读字段来源，重试后提示影响上限', async ({ page }) => {
    await page.setViewportSize({ width: 940, height: 720 })
    await page.route(
        '**/api/dataset/definition/sales/field-lineage?*',
        (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: [
                        {
                            field: 'order_id',
                            type: 'varchar',
                            sources: ['raw.invoice'],
                            nodes: ['import', 'output'],
                            complete: true,
                        },
                    ],
                },
            })
    )
    let attempts = 0
    await page.route('**/api/object/type/field-impact?*', (route) => {
        if (!attempts++)
            return route.fulfill({
                status: 503,
                json: { code: 503, msg: '来源暂时不可用' },
            })
        const data = Array.from({ length: 500 }, (_, i) => ({
            field: 'customer',
            typeCode: 'Customer',
            property: 'account' + i,
            release: 2,
        }))
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await open(page, false, true)
    await page.getByRole('tab', { name: '详情' }).click()
    await page.getByText('字段血缘', { exact: true }).click()
    const failed = page
        .getByRole('alert')
        .filter({ hasText: '对象属性加载失败' })
    await expect(failed).toBeVisible()
    await expect(page.getByText('raw.invoice')).toBeVisible()
    await failed.getByRole('button', { name: '重试' }).click()
    await expect(page.getByText(/已达到 500 条对象属性/)).toBeVisible()
    await expect(page.getByText('无可见映射', { exact: true })).toHaveCount(0)
    await expect(page.getByText('未知', { exact: true })).toBeVisible()
    await page.getByText('架构', { exact: true }).click()
    await page.getByText('字段血缘', { exact: true }).click()
    await expect.poll(() => attempts).toBe(3)
    await expect(page.getByText(/已达到 500 条对象属性/)).toBeVisible()
})
