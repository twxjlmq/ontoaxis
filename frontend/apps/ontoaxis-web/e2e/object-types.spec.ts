import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const now = '2026-12-18T01:30:00+08:00'
const summary = {
    id: 'order',
    name: '采购订单',
    code: 'Order',
    status: 'ACTIVE',
    visibility: 'NORMAL',
    icon: 'lucide:box',
    color: '#1974FF',
    description: '已付款',
    owner: '张三',
    version: 1,
    publishedVersion: 1,
    audit: {
        creator: '类型创建者',
        createTime: now,
        updater: '类型编辑者',
        updateTime: now,
    },
}
const definition = {
    ...summary,
    identity: ['orderNo'],
    titleProperty: 'orderNo',
    pluralName: '采购订单',
    datasetId: '',
    revision: 0,
    deprecationDate: '',
    deprecationReason: '',
    replacementId: '',
    properties: [
        {
            name: '订单号',
            code: 'orderNo',
            unit: '',
            scale: 0,
            precision: 0,
            field: '',
            source: 'ACTION',
            required: true,
            indexed: false,
            display: 'TEXT',
            type: 'STRING',
            defaultValue: '',
            description: '',
            options: [],
            referenceTypeId: '',
        },
    ],
}
const ds = {
    id: 'sales',
    name: '销售订单',
    grain: '',
    description: '已付款订单',
    currentVersion: 3,
}
const amount = '9007199254740993.07'
const syncRun = {
    id: 'run-1',
    readId: 'read-1',
    typeId: 'order',
    release: 1,
    datasetId: 'sales',
    revision: 3,
    preview: false,
    retryOf: '',
    cursorField: '',
    cursorValue: '',
    status: 'SUCCEEDED',
    startedAt: now,
    finishedAt: now,
    created: 2,
    updated: 1,
    unchanged: 3,
    missing: 0,
    issues: [],
    audit: summary.audit,
}
const preview = {
    fields: ['orderNo', 'amount'],
    rows: [['00123', amount]],
    issues: [],
    readAt: now,
    truncated: true,
    schema: JSON.stringify({
        type: 'object',
        required: ['orderNo'],
        additionalProperties: false,
        properties: {
            orderNo: {
                title: '订单号',
                type: 'string',
                'x-type': 'STRING',
                'x-display': 'TEXT',
            },
            amount: {
                title: '订单金额',
                type: 'number',
                'x-type': 'DECIMAL',
                'x-display': 'NUMBER',
                'x-unit': '元',
                'x-precision': 18,
                'x-scale': 2,
            },
        },
    }),
}

type ExpectedDefinition = {
    name: string
    pluralName?: string
    code: string
}

async function workspace(
    page: Page,
    source: 'standalone' | 'dataset' | 'readonly',
    entry = '/object/types',
    alternatives = [ds],
    expected: ExpectedDefinition = {
        name: 'Contract',
        pluralName: '合同',
        code: 'Contract',
    },
    syncing = false
) {
    const context = page.context()
    await configurationWorkspace(context, source === 'readonly')
    await context.route('**/api/dataset/definition/**', (route) => {
        const url = new URL(route.request().url())
        expect(source).toBe('dataset')
        const listing = url.pathname.endsWith('/list')
        const amountColumn = url.pathname.includes('/different/')
            ? 'total'
            : 'amount'
        if (!listing) expect(url.searchParams.get('revision')).toBe('3')
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: listing
                    ? { items: alternatives, total: alternatives.length }
                    : {
                          summary: ds,
                          ...ds,
                          name:
                              alternatives.find((d) =>
                                  url.pathname.includes('/' + d.id + '/')
                              )?.name ?? ds.name,
                          revision: 3,
                          versions: [{ revision: 3 }],
                          fields: [
                              {
                                  name: 'orderNo',
                                  meaning: '订单号',
                                  unit: '',
                                  required: true,
                                  unique: true,
                              },
                              {
                                  name: amountColumn,
                                  meaning: '订单金额',
                                  unit: '元',
                                  required: false,
                                  unique: false,
                              },
                          ],
                          plan: {
                              fields: [
                                  { name: 'orderNo', type: 'varchar' },
                                  { name: amountColumn, type: 'decimal(18,2)' },
                              ],
                          },
                      },
            },
        })
    })
    let savedDetail:
        { summary: Record<string, unknown>; definition: unknown } | undefined
    await context.route('**/api/object/type/**', (route) => {
        const request = route.request(),
            path = new URL(request.url()).pathname.split('/type/')[1]
        let data: unknown
        if (path === 'list')
            data = { items: [{ ...summary, syncing }], total: 1 }
        else if (path === 'order/detail')
            data = savedDetail
                ? {
                      ...savedDetail,
                      versions: [],
                      references: [],
                      release: 1,
                  }
                : {
                      summary: { ...summary, syncing },
                      definition,
                      versions: [],
                      references: [],
                      release: 1,
                  }
        else {
            expect(request.method()).toBe('POST')
            const body = request.postDataJSON()
            expect(body).toMatchObject({
                version: 0,
                definition: {
                    name: expected.name,
                    pluralName: expected.pluralName ?? expected.name,
                    code: expected.code,
                    identity: ['orderNo'],
                    titleProperty: 'orderNo',
                },
            })
            expect(body.definition).not.toHaveProperty('rows')
            if (source === 'dataset') {
                expect(['preview', 'create']).toContain(path)
                expect(body.definition).toMatchObject({
                    datasetId: ds.id,
                    revision: 3,
                    properties: [
                        {
                            code: 'orderNo',
                            field: 'orderNo',
                            source: 'DATASET',
                            required: true,
                        },
                        {
                            code: 'amount',
                            type: 'DECIMAL',
                            precision: 18,
                            scale: 2,
                        },
                    ],
                })
            } else {
                expect(source).toBe('standalone')
                expect(path).toBe('standalone/create')
                expect(body.definition).toMatchObject({
                    datasetId: '',
                    revision: 0,
                    properties: [
                        { code: 'orderNo', source: 'ACTION', required: true },
                    ],
                })
            }
            if (path === 'preview') data = preview
            else {
                savedDetail = {
                    summary: {
                        ...summary,
                        name: expected.pluralName ?? expected.name,
                        code: expected.code,
                        syncing: false,
                    },
                    definition: body.definition,
                }
                data = {
                    ...savedDetail,
                    versions: [],
                    references: [],
                    release: 1,
                }
            }
        }
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await context.route('**/api/object/sync/**', (route) => {
        const request = route.request()
        const path = new URL(request.url()).pathname
        if (path.endsWith('/run')) {
            const body = request.postDataJSON()
            return route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: {
                        ...syncRun,
                        id: body.runId,
                        release: body.release,
                        preview: body.preview,
                        retryOf: body.retryOf,
                        cursorField: body.cursorField,
                    },
                },
            })
        }
        return route.fulfill({
            json: { code: 200, msg: '成功', data: { items: [], total: 0 } },
        })
    })
    await page.goto(entry)
}

test('更换数据集时按同构列名自动映射，结构变化则提示重新匹配', async ({
    page,
}) => {
    await workspace(
        page,
        'dataset',
        '/object/types?datasetId=sales&revision=3',
        [
            { ...ds, id: 'equivalent', name: '销售订单副本' },
            { ...ds, id: 'different', name: '订单汇总' },
        ]
    )
    const panel = page.getByRole('tabpanel', { name: '数据来源' })
    await expect(panel.getByText('销售订单 · V3')).toBeVisible()
    async function switchSource(name: string, notice: RegExp) {
        await panel.getByRole('button', { name: '更换数据集' }).click()
        await page
            .getByRole('row')
            .filter({ hasText: name })
            .getByRole('button', { name: '选择' })
            .click()
        await expect(page.getByText(notice)).toBeVisible()
        await page.getByRole('button', { name: '确定', exact: true }).click()
        await expect(panel.getByText(name + ' · V3')).toBeVisible()
    }
    await switchSource('销售订单副本', /按列名自动匹配/)
    await expect(panel.getByText('所有字段均已映射')).toBeVisible()
    await switchSource('订单汇总', /请重新匹配字段/)
    await expect(panel.getByText('请选择字段', { exact: true })).toHaveCount(2)
})

test('从逻辑数据集进入时带入所选版本，修改属性 API 名称同步更新主键及标题键', async ({
    page,
}) => {
    await workspace(page, 'dataset', '/object/types?datasetId=sales&revision=3')
    await expect(
        page
            .getByRole('tabpanel', { name: '数据来源' })
            .getByText('销售订单 · V3')
    ).toBeVisible()
    await page.getByRole('tab', { name: /属性/ }).click()
    await page
        .getByRole('row')
        .filter({ hasText: '订单号' })
        .getByRole('button', { name: '编辑' })
        .click()
    await page.getByRole('textbox', { name: '属性 API 名称' }).fill('orderId')
    await page.getByRole('button', { name: '应用', exact: true }).click()
    await page.getByRole('tab', { name: '主键与标题键' }).click()
    await expect(
        page
            .getByRole('tabpanel', { name: '主键与标题键' })
            .getByText('订单号 · orderId', { exact: true })
    ).toHaveCount(2)
})

test('仅有查看和删除权限时可暂存删除、放弃及确认，不能编辑属性', async ({
    page,
}) => {
    await configurationWorkspace(page)
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: ['object:type:read', 'object:type:delete'],
            },
        })
    )
    let deleted = false
    const item = { ...summary, status: 'EXPERIMENTAL' }
    await page.route('**/api/object/type/**', (route) => {
        const path = new URL(route.request().url()).pathname.split('/type/')[1]
        let data: unknown
        if (path === 'list')
            data = deleted
                ? { items: [], total: 0 }
                : { items: [item], total: 1 }
        else if (path === 'order/detail')
            data = {
                summary: item,
                definition: { ...definition, status: item.status },
                release: 1,
                versions: [],
                references: [],
            }
        else {
            expect(path).toBe('order/delete')
            expect(route.request().postDataJSON()).toEqual({ version: 1 })
            deleted = true
        }
        return route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/object/types')
    await expect(
        page.getByRole('columnheader', { name: '对象类型' })
    ).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: 'API 名称' })
    ).toBeVisible()
    const row = page.getByRole('row').filter({ hasText: '采购订单' })
    await expect(
        row.getByRole('button', { name: '采购订单', exact: true })
    ).toBeVisible()
    await expect(
        row.getByRole('cell', { name: 'Order', exact: true })
    ).toBeVisible()
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await button('采购订单').click()
    await expect(page.getByRole('textbox', { name: '显示名称' })).toBeDisabled()
    async function stage() {
        await button('更多操作').click()
        await page.getByRole('menuitem', { name: '删除对象类型' }).click()
        await button('暂存删除').click()
    }
    await stage()
    await button('放弃更改').click()
    await button('确认放弃').click()
    await expect(button('查看更改')).toHaveCount(0)
    await stage()
    await button('查看更改').click()
    expect(deleted).toBeFalsy()
    await button('保存至本体').click()
    await expect(page.getByText('尚未创建对象类型')).toBeVisible()
})

async function create(page: Page) {
    await page.getByRole('button', { name: '新建对象类型' }).click()
    await expect(page.getByText('复数名称')).toHaveCount(0)
    await expect(page.getByText('显示名称', { exact: true })).toBeVisible()
    const apiItem = page
        .locator('.el-form-item')
        .filter({ has: page.getByRole('textbox', { name: 'API 名称' }) })
    await expect(apiItem).not.toHaveClass(/is-required/)
    await page
        .getByPlaceholder('英文名称，如 Order', { exact: true })
        .fill('Contract')
    await expect(page.getByRole('textbox', { name: 'API 名称' })).toHaveValue(
        'Contract'
    )
    await page.getByPlaceholder('如订单', { exact: true }).fill('合同')
}

async function save(page: Page, fromLastStep = false) {
    const popupPromise = page.context().waitForEvent('page')
    if (fromLastStep)
        await page
            .locator('footer')
            .getByRole('button', { name: '保存至本体' })
            .click()
    else await page.getByRole('button', { name: '查看更改' }).click()
    const review = page.getByRole('dialog', { name: '查看更改' })
    await expect(review.getByText(/新增属性 · 订单号/)).toBeVisible()
    await review.getByRole('button', { name: '保存至本体' }).click()
    const detail = await popupPromise
    await detail.waitForURL(/\/object\/types\?id=order/)
    await expect(detail.locator('.ont-heading strong')).toHaveText('合同')
    return detail
}

test('API 名称默认跟随英文名称，手动修改后保持自定义值', async ({ page }) => {
    await workspace(page, 'standalone', '/object/types', [ds], {
        name: 'Order Item',
        code: 'CustomOrder',
        pluralName: '订单项',
    })
    await page.getByRole('button', { name: '新建对象类型' }).click()
    const name = page.getByPlaceholder('英文名称，如 Order', {
        exact: true,
    })
    const code = page.getByRole('textbox', { name: 'API 名称' })
    await name.fill('Order Item')
    await expect(code).toHaveValue('Order_Item')
    await code.fill('CustomOrder')
    await name.fill('Order Item 2')
    await expect(code).toHaveValue('CustomOrder')
})

test('从固定数据集生成属性，预览列表、详情和表单，查看更改后一键保存', async ({
    page,
}) => {
    await workspace(page, 'dataset')
    await create(page)
    await page.getByRole('tab', { name: '数据来源' }).click()
    await page.getByRole('button', { name: '选择数据集' }).click()
    await page.getByRole('button', { name: '选择', exact: true }).click()
    await expect(
        page
            .getByRole('tabpanel', { name: '数据来源' })
            .getByText('销售订单 · V3')
    ).toBeVisible()
    await page.getByRole('tab', { name: /属性/ }).click()
    const table = page.locator('.ont-property-table')
    await expect(table).toBeVisible()
    await expect(table).not.toHaveClass(/el-table--fluid-height/)
    await expect(table.locator('.el-table__body-wrapper')).not.toHaveCSS(
        'overflow-y',
        'auto'
    )
    await page.getByRole('tab', { name: '预览' }).click()
    await page.getByRole('button', { name: '预览映射' }).click()
    await expect(page.getByText(/样例已截断/)).toBeVisible()
    await expect(page.getByRole('cell', { name: amount })).toBeVisible()
    await page.getByRole('button', { name: '00123' }).click()
    await expect(page.getByText(amount, { exact: true })).toBeVisible()
    await page.getByText('表单', { exact: true }).click()
    await expect(page.getByRole('textbox', { name: /订单金额/ })).toHaveValue(
        amount
    )
    const detail = await save(page, true)
    await expect(detail.getByText(/已自动同步对象数据/)).toBeVisible()
})

test('无数据来源时创建动作属性并指定单个主键和标题键', async ({ page }) => {
    await workspace(page, 'standalone')
    await create(page)
    await page.getByRole('tab', { name: /属性/ }).click()
    await page.getByRole('button', { name: '添加属性' }).click()
    await page.getByRole('textbox', { name: '属性名称' }).fill('订单号')
    await page.getByRole('textbox', { name: '属性 API 名称' }).fill('orderNo')
    await page.getByRole('button', { name: '应用', exact: true }).click()
    await page.getByRole('tab', { name: '主键与标题键' }).click()
    for (const name of ['主键', '标题键']) {
        await page.getByRole('combobox', { name, exact: true }).click()
        await page
            .getByRole('listbox', { name, exact: true })
            .getByRole('option', { name: /订单号/ })
            .click()
    }
    const detail = await save(page)
    await expect(detail.getByRole('textbox', { name: '显示名称' })).toHaveValue(
        '合同'
    )
    await expect(
        detail.getByRole('status', { name: '正在同步对象数据' })
    ).toHaveCount(0)
})

test('窄屏深色模式只读访问对象定义和属性', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await workspace(page, 'readonly')
    await page.getByRole('button', { name: '详情' }).click()
    await expect(page.getByText('类型创建者')).toBeVisible()
    await expect(page.getByText('类型编辑者')).toBeVisible()
    await expect(page.getByRole('textbox', { name: '显示名称' })).toBeDisabled()
    await expect(
        page.getByRole('button', { name: /查看更改|放弃更改/ })
    ).toHaveCount(0)
    expect(
        await page.evaluate(() => document.body.scrollWidth)
    ).toBeLessThanOrEqual(390)
    await page.getByRole('tab', { name: /属性/ }).click()
    await expect(page.getByRole('cell', { name: /订单号/ })).toBeVisible()
    await expect(
        page.getByRole('button', { name: /添加属性|移除/ })
    ).toHaveCount(0)
})

test('对象类型同步中在图标旁显示 loading', async ({ page }) => {
    await workspace(
        page,
        'readonly',
        '/object/types',
        [ds],
        { name: 'Contract', pluralName: '合同', code: 'Contract' },
        true
    )
    const row = page.getByRole('row').filter({ hasText: '采购订单' })
    await expect(row.locator('.type-icon')).toBeVisible()
    await expect(
        row
            .locator('.type-glyph')
            .getByRole('status', { name: '正在同步对象数据' })
    ).toBeVisible()
})

test('创建绑定数据集的对象类型后在新页面自动同步并显示 loading', async ({
    page,
}) => {
    await workspace(page, 'dataset')
    let syncStarted!: () => void
    let finishSync!: () => void
    const started = new Promise<void>((resolve) => (syncStarted = resolve))
    const finished = new Promise<void>((resolve) => (finishSync = resolve))
    await page
        .context()
        .route('**/api/object/sync/order/run', async (route) => {
            const body = route.request().postDataJSON()
            expect(body).toMatchObject({
                release: 1,
                preview: false,
                retryOf: '',
                cursorField: '',
            })
            expect(body.runId).toBeTruthy()
            syncStarted()
            await finished
            return route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: {
                        ...syncRun,
                        id: body.runId,
                        created: 12,
                        updated: 3,
                        unchanged: 7,
                        missing: 1,
                    },
                },
            })
        })
    await create(page)
    await page.getByRole('tab', { name: '数据来源' }).click()
    await page.getByRole('button', { name: '选择数据集' }).click()
    await page.getByRole('button', { name: '选择', exact: true }).click()
    const popupPromise = page.context().waitForEvent('page')
    await page.getByRole('button', { name: '查看更改' }).click()
    const review = page.getByRole('dialog', { name: '查看更改' })
    await review.getByRole('button', { name: '保存至本体' }).click()
    const detail = await popupPromise
    await detail.waitForURL(/\/object\/types\?id=order/)
    await started
    await expect(
        detail
            .locator('header .ont-symbol-group')
            .getByRole('status', { name: '正在同步对象数据' })
    ).toBeVisible()
    await expect
        .poll(() => new URL(detail.url()).searchParams.get('sync'))
        .toBeNull()
    await expect
        .poll(() => new URL(detail.url()).searchParams.get('id'))
        .toBe('order')
    finishSync()
    await expect(
        detail.getByText(
            '已自动同步对象数据：新增 12、更新 3、未变化 7、待删除 1'
        )
    ).toBeVisible()
    await expect(
        detail.getByRole('status', { name: '正在同步对象数据' })
    ).toHaveCount(0)
})
