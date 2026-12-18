import { expect, test, type Page } from '@playwright/test'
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

async function workspace(page: Page, readOnly = false) {
    page.setDefaultTimeout(5000)
    await configurationWorkspace(page, readOnly)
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
