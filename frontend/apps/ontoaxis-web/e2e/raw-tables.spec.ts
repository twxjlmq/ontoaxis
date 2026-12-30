import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const now = '2026-12-18T00:00:00Z'
const source = {
    id: 'erp',
    name: '采购库',
    catalog: 'oa_src_erp',
    documentId: '',
    authType: 'NONE',
    parameters: {},
    dynamic: true,
    connector: 'postgresql',
    address: 'db:5432/erp',
    purpose: '采购',
    version: 4,
    owner: '张三',
    enabled: true,
    audit: { creator: '张三', createTime: now },
}
const archive = { ...source, id: 'archive', name: '归档库', enabled: false }

async function openRawTables(page: Page, readOnly = false) {
    await configurationWorkspace(page, readOnly)
    const orders = {
        id: 'raw-1',
        schemaName: 'public',
        tableName: 'orders',
        fieldCount: 1,
        fingerprint: 'c'.repeat(64),
        syncedAt: now,
        audit: { creator: '原始表登记人', createTime: now },
        version: 0,
        sourceId: source.id,
        sourceName: source.name,
        sourceEnabled: true,
        sourceVersion: source.version,
        connector: source.connector,
    }
    const old = {
        ...orders,
        id: 'raw-2',
        audit: {
            creatorId: 'u-old',
            createTime: now,
            updaterId: 'u-latest',
            updateTime: now,
        },
        sourceId: archive.id,
        sourceName: archive.name,
        sourceEnabled: false,
    }
    let saved = readOnly
    await page.route(
        '**/api/dataconnection/raw-table/list?*',
        async (route) => {
            const params = new URL(route.request().url()).searchParams
            const all = saved ? [orders, old] : [old]
            const items = all.filter(
                (table) =>
                    (!params.has('sourceId') ||
                        table.sourceId === params.get('sourceId')) &&
                    table.tableName.includes(params.get('query') || '')
            )
            await route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: { items, total: items.length },
                },
            })
        }
    )
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const { pathname, searchParams } = new URL(req.url())
        const path = pathname.replace('/api/dataconnection/data-source/', '')
        let data: unknown
        if (path === 'list') {
            expect(searchParams.get('databaseOnly')).toBe('true')
            data = { items: [source, archive], total: 2 }
        } else if (path === 'erp/detail') data = source
        else if (path === 'erp/metadata') {
            data = searchParams.get('table')
                ? [{ name: 'order_id', type: 'bigint' }]
                : [
                      {
                          name: searchParams.get('schema')
                              ? 'orders'
                              : 'public',
                          type: '',
                      },
                  ]
        } else if (path === 'erp/raw-tables/names')
            data = saved ? ['orders'] : []
        else if (path === 'erp/raw-tables/pull') {
            expect(req.postDataJSON()).toEqual({
                schemaName: 'public',
                tableName: 'orders',
                sourceVersion: 4,
                ...(saved ? { id: orders.id, version: 0 } : {}),
            })
            if (saved) orders.version++
            saved = true
            data = orders
        } else if (path === 'erp/sample') {
            expect(searchParams.get('table')).toBe('orders')
            data = {
                columns: ['order_id', 'notes'],
                rows: [
                    ['SO-001', 'NULL'],
                    ['SO-002', '例'],
                ],
                nullCounts: [0, 1],
                keyCandidates: ['order_id'],
            }
        } else if (path === 'archive/raw-tables/raw-2/fields') {
            data = [{ name: 'archived_id', type: 'varchar' }]
        } else if (path === 'erp/raw-tables/raw-1/delete') {
            expect(req.postDataJSON()).toEqual({ version: 1 })
            saved = false
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/raw-tables')
}

test('从原始表管理拉取、预览、同步并删除指定来源的登记', async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 720 })
    await openRawTables(page)
    const metadata = page.getByTitle('查看创建与更新信息')
    await expect(metadata).toHaveCount(1)
    await expect(metadata).toHaveText(/2026年12月18日.*08:00:00/)
    await expect(page.getByText('最近同步')).toHaveCount(0)
    await metadata.click()
    await expect(page.getByText('u-old')).toBeVisible()
    await expect(page.getByText('u-latest')).toBeVisible()
    await metadata.click()
    const archived = page.getByRole('row').filter({ hasText: archive.name })
    await expect(archived.getByText('同步结构')).toBeDisabled()
    await expect(archived.getByText('数据预览')).toBeDisabled()
    const actions = archived.getByRole('cell').last().locator('.cell')
    await expect
        .poll(() => actions.evaluate((el) => el.scrollWidth <= el.clientWidth))
        .toBe(true)
    await expect(
        archived.getByRole('button', { name: '删除', exact: true })
    ).toBeInViewport({ ratio: 1 })
    await archived.getByText('查看结构').click()
    const dialog = page.getByRole('dialog')
    const close = dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
    await expect(dialog.getByText('archived_id')).toBeVisible()
    await close.click()
    await page.getByRole('button', { name: '拉取原始表' }).click()
    await dialog.getByRole('combobox', { name: '选择数据源' }).click()
    await expect(page.getByRole('option', { name: /归档库/ })).toBeDisabled()
    await page.getByRole('option', { name: source.name }).click()
    const explore = dialog.locator('.source-explorer')
    await explore.getByRole('button', { name: 'public' }).click()
    await explore.getByRole('button', { name: 'orders' }).click()
    await expect(explore.getByText('order_id')).toBeVisible()
    await explore.getByRole('button', { name: '添加到原始表' }).click()
    await expect(
        explore.getByRole('button', { name: '已添加到原始表' })
    ).toBeDisabled()
    await close.click()
    const current = page.getByRole('row').filter({ hasText: source.name })
    await current.getByText('数据预览').click()
    await expect(dialog.getByText('SO-001')).toBeVisible()
    await expect(
        dialog
            .getByRole('columnheader', { name: /order_id/ })
            .locator('.ont-field-type-icon[title="bigint"]')
    ).toBeVisible()
    await expect(dialog.getByText('候选键', { exact: true })).toBeVisible()
    await expect(dialog.getByText('空值 1', { exact: true })).toBeVisible()
    await close.click()
    await current.getByText('同步结构').click()
    await dialog.getByRole('button', { name: '确认同步' }).click()
    await expect(page.getByText(/结构未变化，共 1/)).toBeVisible()
    await current.getByRole('button', { name: '删除', exact: true }).click()
    await dialog.getByRole('button', { name: '确认删除' }).click()
    await expect(current).toHaveCount(0)
    await expect(archived).toBeVisible()
})

test('只读角色按数据源和表名筛选，窄屏仍可查看本地结构', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await openRawTables(page, true)
    await expect(page.getByRole('button', { name: '查看结构' })).toHaveCount(2)
    await expect(
        page.getByRole('button', { name: /拉取原始表|同步结构|删除|数据预览/ })
    ).toHaveCount(0)
    await page.getByRole('button', { name: '更多搜索' }).click()
    const search = page.getByRole('dialog')
    await search.getByPlaceholder('输入数据源、库或表名').fill('orders')
    await search.getByRole('combobox', { name: '筛选数据源' }).click()
    await page.getByRole('option', { name: /归档库/ }).click()
    await search.getByRole('button', { name: '搜索', exact: true }).click()
    await expect(page.getByRole('button', { name: '查看结构' })).toHaveCount(1)
    await page.getByRole('button', { name: 'orders', exact: true }).click()
    await expect(page.getByText('archived_id')).toBeVisible()
})
