import { syncDataset, chooseCursor } from './fixtures/sync'
import { expect, test, type Page } from './fixtures/browser'
import { configurationWorkspace } from './fixtures/configuration'

const now = '2026-12-18T08:00:00Z'
const metadata = {
    name: '客户',
    code: 'Customer',
    icon: 'lucide:users',
    color: '#1378CE',
    description: '客户档案',
    status: 'ACTIVE',
    visibility: 'PROMINENT',
}
const audit = { creator: '张三', createTime: now }
const summary = {
    ...metadata,
    id: 'people',
    owner: '张三',
    version: 1,
    publishedVersion: 1,
    audit,
}
const name = {
    name: '客户名称',
    code: 'name',
    type: 'STRING',
    field: 'full_name',
    display: 'TEXT',
    source: 'DATASET',
    required: true,
    indexed: false,
    options: [],
    defaultValue: '',
    description: '',
    unit: '',
    precision: 0,
    scale: 0,
    referenceTypeId: '',
}
const definition = {
    ...metadata,
    identity: ['name'],
    titleProperty: 'name',
    pluralName: '客户',
    deprecationReason: '',
    deprecationDate: '',
    replacementId: '',
    datasetId: 'customers',
    revision: 2,
    properties: [
        name,
        {
            ...name,
            name: '销售金额',
            code: 'sales',
            field: 'sales',
            type: 'DECIMAL',
            display: 'NUMBER',
        },
    ],
}
const instance = {
    id: 'first',
    title: '星辰科技',
    businessKey: '星辰科技',
    properties: { name: '星辰科技', sales: '9007199254740993.13' },
    runId: 'sync-id',
    release: 1,
    version: 1,
    deletionCandidate: false,
    audit,
}
const run = {
    id: 'sync-id',
    typeId: 'people',
    release: 1,
    readId: 'read-id',
    datasetId: 'customers',
    revision: 2,
    preview: true,
    retryOf: '',
    cursorField: '',
    cursorValue: '',
    status: 'SUCCEEDED',
    startedAt: now,
    finishedAt: now,
    created: 5,
    updated: 1,
    unchanged: 3,
    missing: 2,
    issues: [],
    audit,
}

async function workspace(page: Page, readOnly = false, withSets = false) {
    page.setDefaultTimeout(5000)
    await configurationWorkspace(page, readOnly, false, withSets)
    await syncDataset(page)
    const queries: string[] = []
    const runs: (typeof run)[] = []
    let schedule = {
        version: 0,
        release: 1,
        intervalMinutes: 0,
        lastResult: '',
    }
    await page.route('**/api/object/**', async (route) => {
        const request = route.request()
        const path = new URL(request.url()).pathname.slice(
            '/api/object/'.length
        )
        const respond = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        switch (path) {
            case 'instance/types':
            case 'type/list':
                return respond({ items: [summary], total: 1 })
            case 'instance/people/schema':
                return respond({
                    summary,
                    definition,
                    operations: [],
                    editable: [],
                    protectedType: false,
                    searchable: definition.properties.map((p) => p.code),
                    masked: [],
                })
            case 'type/people/detail':
                return respond({
                    summary,
                    definition,
                    release: 1,
                    references: [],
                    versions: [],
                })
            case 'instance/people/query':
                queries.push(request.postData() ?? '')
                return respond({ items: [instance], total: 1 })
            case 'instance/people/first/detail':
                return respond({
                    instance,
                    definition,
                    datasetId: 'customers',
                    readId: 'read-id',
                    revision: 2,
                    events: [
                        {
                            kind: 'CREATE',
                            version: 1,
                            runId: 'sync-id',
                            creator: '张三',
                            createdAt: now,
                        },
                    ],
                })
            case 'sync/people/list':
                return respond({ items: runs, total: runs.length })
            case 'sync/people/sync-id/cancel':
                runs[0].status = 'CANCELLED'
                return respond(runs[0])
            case 'sync/people/run': {
                const body = request.postDataJSON()
                runs.unshift({
                    ...run,
                    id: body.runId,
                    preview: body.preview,
                    retryOf: body.retryOf,
                    missing: body.cursorField ? 0 : 2,
                    cursorField: body.cursorField,
                    cursorValue:
                        body.cursorField && !body.preview
                            ? '9223372036854775807'
                            : '',
                })
                return respond(runs[0])
            }
            case 'instance/people/schedule/update':
                schedule = { ...schedule, ...request.postDataJSON() }
                return respond(schedule)
            case 'instance/people/schedule':
                return respond(schedule)
            default:
                throw new Error(path)
        }
    })
    return { queries, runs }
}
test('对象浏览、属性过滤、排序与对象来源追溯', async ({ page }) => {
    const { queries } = await workspace(page, true)
    await page.goto('/object/explorer')
    const title = page.getByRole('button', { name: '星辰科技' })
    await expect(title).toBeVisible()
    await expect(page.getByText('9007199254740993.13')).toBeVisible()
    await page.getByRole('button', { name: '添加筛选' }).click()
    await page.getByPlaceholder('输入属性值').fill('星辰科技')
    await page.getByRole('button', { name: '应用筛选' }).click()
    await expect.poll(() => queries.at(-1)).toContain('"property":"name"')
    await page.getByRole('columnheader', { name: '销售金额' }).click()
    await expect.poll(() => queries.at(-1)).toContain('"sort":"sales"')
    await title.click()
    await expect(page.getByText('read-id')).toBeVisible()
    await expect(page.getByText('数据集 full_name')).toBeVisible()
    await page.getByText('变更历史').click()
    await expect(page.getByText('创建', { exact: true })).toBeVisible()
    await page.getByRole('tab', { name: '结果' }).click()
    await expect(title).toBeVisible()
    await page.getByRole('button', { name: '对象同步' }).click()
    await expect(page.getByText('暂无同步记录')).toBeVisible()
    await expect(page.getByText('立即同步')).toHaveCount(0)
})
test('浏览器中预览和同步分离、运行溯源与定时设置', async ({ page }) => {
    const { runs } = await workspace(page)
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: '对象同步' }).click()
    await page.getByRole('button', { name: '预览差异' }).click()
    await expect(page.getByText('差异预览 · V1')).toBeVisible()
    await page.getByRole('button', { name: '立即同步' }).click()
    await expect(page.getByText(/上次预览预计新增 5/)).toBeVisible()
    expect(runs.map((r) => r.preview)).toEqual([true])
    await page.getByRole('button', { name: '开始同步' }).click()
    await expect(page.getByText('全量同步 · V1')).toBeVisible()
    expect(runs.map((r) => r.preview)).toEqual([false, true])
    expect(runs[0].id).not.toEqual(runs[1].id)
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '设置', exact: true })
        .click()
    await page.getByRole('switch').press('Space')
    await page.getByRole('button', { name: '保存', exact: true }).click()
    await expect(page.getByText('每 60 分钟 · V1')).toBeVisible()
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(page.getByRole('button', { name: '立即同步' })).toBeVisible()
    await expect
        .poll(() => page.evaluate(() => document.documentElement.scrollWidth))
        .toBeLessThanOrEqual(390)
})
test('对象类型详情中取消运行并从历史重试', async ({ page }) => {
    const { runs } = await workspace(page)
    runs.push({ ...run, status: 'RUNNING' })
    await page.route('**/api/dataset/definition/customers/detail*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    name: '客户明细',
                    revision: 2,
                    grain: '一位客户',
                    fields: [],
                    plan: { fields: [] },
                    versions: [],
                },
            },
        })
    )
    await page.goto('/object/types')
    await page.getByRole('button', { name: '客户', exact: true }).click()
    await page.getByRole('tab', { name: '对象同步' }).click()
    await expect(page.getByRole('button', { name: '立即同步' })).toBeDisabled()
    await page.getByRole('button', { name: '取消', exact: true }).click()
    await expect(page.getByText('已取消')).toBeVisible()
    await page
        .getByRole('tabpanel', { name: '对象同步' })
        .getByRole('button', { name: '重试', exact: true })
        .click()
    await expect.poll(() => runs[0].retryOf).toBe('sync-id')
})
test('响应丢失后保留运行号，核对历史后再提交', async ({ page }) => {
    const { runs } = await workspace(page)
    let id = ''
    await page.route(
        '**/api/object/sync/people/run',
        (route) => {
            id = route.request().postDataJSON().runId
            return route.abort('failed')
        },
        { times: 1 }
    )
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: '对象同步' }).click()
    await page.getByRole('button', { name: '预览差异' }).click()
    await page.getByRole('button', { name: '使用原运行号重试' }).click()
    await expect(page.getByText('差异预览 · V1')).toBeVisible()
    expect(runs[0].id).toBe(id)
})
test('丢失响应后原运行号被明确拒绝时允许重新发起', async ({ page }) => {
    const { runs } = await workspace(page)
    const ids: string[] = []
    await page.route(
        '**/api/object/sync/people/run',
        (route) => {
            ids.push(route.request().postDataJSON().runId)
            if (ids.length === 1) return route.abort('failed')
            return route.fulfill({
                status: 409,
                json: { code: 409, msg: '同步冲突' },
            })
        },
        { times: 2 }
    )
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: '对象同步' }).click()
    const preview = page.getByRole('button', { name: '预览差异' })
    await preview.click()
    await page.getByRole('button', { name: '使用原运行号重试' }).click()
    await expect(page.getByText(/数据已变化或存在引用冲突/)).toBeVisible()
    expect(ids[0]).toEqual(ids[1])
    await expect(preview).toBeEnabled()
    await preview.click()
    await expect(page.getByText('差异预览 · V1')).toBeVisible()
    expect(runs[0].id).not.toEqual(ids[0])
})
test('查询失败时可重试，筛选无结果后可以清空并恢复', async ({ page }) => {
    const { queries } = await workspace(page)
    await page.route(
        '**/api/object/instance/people/query',
        (route) =>
            route.fulfill({
                status: 422,
                json: { code: 422, msg: '参数错误' },
            }),
        { times: 1 }
    )
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: '重试', exact: true }).click()
    const title = page.getByRole('button', { name: '星辰科技' })
    await expect(title).toBeVisible()
    await page.route(
        '**/api/object/instance/people/query',
        (route) =>
            route.fulfill({
                json: { code: 200, msg: '成功', data: { items: [], total: 0 } },
            }),
        { times: 1 }
    )
    await page.getByPlaceholder('搜索对象', { exact: true }).fill('不存在')
    await page.getByRole('button', { name: '执行搜索' }).click()
    await expect(page.getByText('没有匹配的对象')).toBeVisible()
    await page.getByPlaceholder('搜索对象', { exact: true }).fill('')
    await page.getByRole('button', { name: '执行搜索' }).click()
    await expect(title).toBeVisible()
    expect(queries).toHaveLength(2)
})

test('保存动态和静态集合，修改后读取固定历史版本，读取失败时不扩大查询范围', async ({
    page,
}) => {
    const { queries } = await workspace(page, false, true)
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    type Input = {
        name: string
        description: string
        version: number
        typeId: string
        kind: string
        ids: string[]
        query: Record<string, unknown>
    }
    const writes: Input[] = []
    function detail(row: Input, id: string) {
        const { ids, query, ...info } = row
        return {
            summary: { ...info, id, version: info.version + 1, audit },
            ids,
            query:
                row.kind === 'DYNAMIC'
                    ? query
                    : {
                          ...query,
                          expression: [
                              {
                                  operator: 'MATCH',
                                  ids,
                                  filters: [],
                                  search: '',
                              },
                          ],
                      },
        }
    }
    const saved = new Map<string, ReturnType<typeof detail>[]>()
    let failed = false
    await page.route('**/api/object/set/**', (r) => {
        const req = r.request(),
            url = new URL(req.url())
        const parts = url.pathname.split('/'),
            op = parts.at(-1),
            id = parts.at(-2) || ''
        if (op === 'list') {
            expect(url.searchParams.get('typeId')).toBe('people')
            return r.fulfill(
                ok({
                    items: [...saved.values()].map(
                        (entries) => entries[0].summary
                    ),
                    total: saved.size,
                })
            )
        }
        if (op === 'create' || op === 'update') {
            const input = req.postDataJSON()
            const key = op === 'create' ? input.kind : id
            const next = detail(input, key)
            writes.push(input)
            saved.set(key, [next, ...(saved.get(key) || [])])
            return r.fulfill(ok(next))
        }
        if (op === 'delete') {
            expect(req.postDataJSON()).toEqual({ version: 1 })
            saved.delete(id)
            return r.fulfill({ json: { code: 200, msg: '成功' } })
        }
        const versions = saved.get(id) || []
        if (op === 'history')
            return r.fulfill(
                ok({
                    items: versions.map((x) => x.summary),
                    total: versions.length,
                })
            )
        if (op === 'detail') {
            if (!failed) {
                failed = true
                return r.fulfill({ status: 404 })
            }
            const version = Number(url.searchParams.get('version'))
            return r.fulfill(
                ok(versions.find((x) => x.summary.version === version))
            )
        }
        throw new Error(url.pathname)
    })
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await page.goto('/object/explorer')
    await expect(button('星辰科技')).toBeVisible()
    const search = page.getByPlaceholder('搜索对象', { exact: true })
    await search.fill('星辰')
    await button('执行搜索').click()
    await button('保存为集合').click()
    await page.getByPlaceholder('输入集合名称').fill('重点客户')
    await button('保存集合').click()
    await expect(page.getByText('集合信息 · 重点客户 · V1')).toBeVisible()
    expect(writes[0]).toMatchObject({
        query: { search: '星辰' },
        kind: 'DYNAMIC',
        version: 0,
        ids: [],
    })
    await search.fill('科技')
    await button('执行搜索').click()
    await button('更新集合').click()
    await button('保存集合').click()
    await expect(page.getByText('集合信息 · 重点客户 · V2')).toBeVisible()
    expect(writes[1]).toMatchObject({ query: { search: '科技' }, version: 1 })
    await page
        .locator('.el-select__wrapper')
        .filter({ has: page.getByRole('combobox', { name: '集合版本' }) })
        .click()
    const before = queries.length
    await page.getByRole('option', { name: /V1/ }).click()
    await expect(page.getByText(/未能读取集合/)).toBeVisible()
    expect(queries).toHaveLength(before)
    await expect(button('星辰科技')).toHaveCount(0)
    await button('重新读取').click()
    await expect(search).toHaveValue('星辰')
    await expect(button('更新集合')).toHaveCount(0)
    await page
        .locator('.el-checkbox')
        .filter({ has: page.getByRole('checkbox', { name: '选择 星辰科技' }) })
        .click()
    await button('保存为集合').click()
    await page.getByPlaceholder('输入集合名称').fill('拜访清单')
    await button('保存集合').click()
    await expect(page.getByText('集合信息 · 拜访清单 · V1')).toBeVisible()
    expect(writes[2]).toMatchObject({
        kind: 'STATIC',
        ids: ['first'],
        query: { search: '', filters: [] },
    })
    await expect.poll(() => queries.at(-1)).toContain('"ids":["first"]')
    await button('添加其他对象').click()
    await expect.poll(() => queries.at(-1)).not.toContain('"ids"')
    await expect(
        page.getByRole('checkbox', { name: '选择 星辰科技' })
    ).toBeChecked()
    await button('删除集合').click()
    await button('确认删除').click()
    await expect(button('删除集合')).toHaveCount(0)
    expect(saved.has('STATIC')).toBe(false)
    await page
        .locator('.el-select__wrapper')
        .filter({ has: page.getByRole('combobox', { name: '选择对象集合' }) })
        .click()
    await page.getByRole('option', { name: /重点客户/ }).click()
    await expect(search).toHaveValue('科技')
})
test('对象增量按版本列提交，预览不推进，切换列后重试沿用原列', async ({
    page,
}) => {
    const { runs } = await workspace(page)
    runs.push({
        ...run,
        cursorField: 'row_id',
        status: 'FAILED',
        preview: false,
    })
    await page.goto('/object/explorer')
    await page.getByRole('button', { name: '对象同步' }).click()
    await chooseCursor(page, 'row_id')
    await page.getByRole('button', { name: '预览差异' }).click()
    await expect(page.getByText('增量预览 · V1')).toBeVisible()
    expect(runs[0].cursorField).toBe('row_id')
    await chooseCursor(page, 'changed')
    await page.getByRole('button', { name: '立即同步' }).click()
    await expect(page.getByText(/上次预览预计/)).toHaveCount(0)
    await expect(page.getByText(/按 changed 增量读取/)).toBeVisible()
    await page.getByRole('button', { name: '取消', exact: true }).click()
    await page.getByRole('button', { name: '重试', exact: true }).click()
    await expect(page.getByText(/按 row_id 增量读取/)).toBeVisible()
    await page.getByRole('button', { name: '开始同步' }).click()
    await expect(page.getByText('row_id · 9223372036854775807')).toBeVisible()
    expect(runs[0]).toMatchObject({
        cursorField: 'row_id',
        preview: false,
        retryOf: 'sync-id',
    })
    await page.screenshot({
        path: test.info().outputPath('incremental-object.png'),
    })
})

test('仅有浏览权限时使用受限结构，隐藏标题使用实例标识，脱敏列不能排序', async ({
    page,
}) => {
    await workspace(page, true)
    const queried: string[] = []
    await page.route('**/api/object/type/**', (route) => {
        queried.push(route.request().url())
        return route.abort()
    })
    await page.route('**/api/object/instance/people/schema?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    summary: { ...summary, audit: {} },
                    definition: {
                        ...definition,
                        datasetId: '',
                        titleProperty: '',
                        identity: [],
                        properties: [
                            { ...definition.properties[1], field: '' },
                        ],
                    },
                    operations: [],
                    editable: [],
                    protectedType: true,
                    masked: ['sales'],
                    searchable: [],
                },
            },
        })
    )
    await page.route('**/api/object/instance/people/query', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    items: [
                        {
                            ...instance,
                            title: 'first',
                            businessKey: '',
                            properties: { sales: '******' },
                            audit: {},
                        },
                    ],
                    total: 1,
                },
            },
        })
    )
    await page.goto('/object/explorer')
    await expect(page.getByRole('button', { name: 'first' })).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: '销售金额 · 受限' })
    ).not.toHaveClass(/is-sortable/)
    await expect(page.getByText('******', { exact: true })).toBeVisible()
    await expect(page.getByRole('button', { name: '对象同步' })).toHaveCount(0)
    await expect(page.getByText('客户名称')).toHaveCount(0)
    expect(queried).toEqual([])
})
