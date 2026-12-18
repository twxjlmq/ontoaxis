import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const now = '2026-12-17T00:00:00Z'
const source = {
    id: 'source',
    name: '使用说明',
    catalog: '',
    dynamic: false,
    connector: 'online-document',
    address: 'https://docs.example/manual.md',
    authType: 'BEARER',
    parameters: {},
    documentId: '',
    owner: '李明',
    purpose: '产品手册',
    enabled: true,
    audit: { creator: '李明', createTime: now },
    version: 3,
}
async function openVersions(page: Page, api: boolean) {
    await configurationWorkspace(page)
    const row = api
        ? { ...source, connector: 'rest-api', name: '订单服务' }
        : source
    const endpoint = {
        id: 'orders',
        name: '订单',
        method: 'GET',
        path: 'orders',
        enabled: true,
        version: 2,
        updater: '李明',
        updatedAt: now,
        recordCount: 1,
        syncedAt: now,
        rules: { body: '', query: {}, recordsPath: '', fields: {} },
    }
    const text = (number: number) =>
        api ? '[{"id":' + number + '}]' : '手册 V' + number + ' <img src=x>'
    const version = (number: number) => ({
        id: 'item' + number,
        number,
        contentType: api ? 'application/json' : 'text/plain',
        size: Buffer.byteLength(text(number)),
        recordCount: api ? 1 : 0,
        sha256: String(number).repeat(64),
        createdAt: now,
        actor: '旧负责人',
        audit: {
            creatorId: number === 1 ? 'actor-1' : null,
            creator: null,
            createTime: now,
        },
        restoredFrom: 0,
    })
    const content = (number: number) => ({
        ...version(number),
        contentBase64: Buffer.from(text(number)).toString('base64'),
        fetchedAt: now,
    })
    let restores = 0
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const { pathname, searchParams } = new URL(req.url())
        const path = pathname.replace('/api/dataconnection/data-source/', '')
        let data: unknown
        if (path === 'list') data = { items: [row], total: 1 }
        else if (path === 'types')
            data = [
                {
                    connector: row.connector,
                    name: '测试',
                    category: '文档',
                    defaultPort: 0,
                    databaseLabel: '',
                    parameters: [],
                },
            ]
        else if (path === 'source/detail') data = row
        else if (path === 'source/history') data = { items: [], total: 0 }
        else if (path === 'source/online-document/preview') data = content(2)
        else if (path === 'source/online-document/snapshot') data = content(1)
        else if (path === 'source/endpoints/list')
            data = { items: [endpoint], total: 1 }
        else if (
            path.startsWith('source/versions/') &&
            req.method() === 'GET'
        ) {
            expect(searchParams.get('sourceVersion')).toBe('3')
            expect(searchParams.get('endpointId')).toBe(api ? 'orders' : null)
            expect(searchParams.get('endpointVersion')).toBe(api ? '2' : null)
            if (path.endsWith('/list'))
                data = { items: [version(2), version(1)], total: 2 }
            else if (path.endsWith('/item2')) data = content(2)
            else if (path.endsWith('/item1')) data = content(1)
            else throw new Error(path)
        } else if (path === 'source/versions/item1/restore') {
            restores++
            expect(req.method()).toBe('POST')
            expect(req.postDataJSON()).toEqual({
                currentId: 'item2',
                sourceVersion: 3,
                endpointVersion: api ? 2 : 0,
                ...(api ? { endpointId: 'orders' } : {}),
            })
            if (api) return route.fulfill({ status: 409, json: { code: 409 } })
            data = { ...version(3), restoredFrom: 1 }
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: row.name, exact: true }).click()
    const detail = page.locator('.ont-source-detail')
    await detail
        .getByRole('tab', { name: api ? '接口管理' : '文档预览' })
        .click()
    await detail.getByRole('button', { name: '历史版本' }).click()
    const dialog = page.getByRole('dialog', { name: '历史版本', exact: true })
    await expect(dialog.getByText('actor-1')).toBeVisible()
    await expect(dialog.getByText('旧负责人')).toHaveCount(0)
    await dialog.getByRole('button', { name: '与当前对比' }).click()
    await expect(dialog.getByLabel('版本 V1 的内容')).toHaveText(text(1))
    await expect(dialog.getByLabel('版本 V2 的内容')).toHaveText(text(2))
    await expect(dialog.locator('img')).toHaveCount(0)
    await expect(dialog.locator('mark')).toHaveText(['1', '2'])
    await dialog.getByRole('button', { name: '恢复此版本' }).click()
    const confirm = page.getByRole('dialog', { name: '恢复历史版本' })
    await confirm.getByRole('button', { name: '取消' }).click()
    await expect(confirm).toHaveCount(0)
    expect(restores).toBe(0)
    await dialog.getByRole('button', { name: '恢复此版本' }).click()
    await confirm.getByRole('button', { name: '确认恢复' }).click()
    return { detail, dialog }
}
test('在线文档对比、取消并恢复历史内容，刷新当前快照', async ({ page }) => {
    const { detail, dialog } = await openVersions(page, false)
    await expect(dialog).toHaveCount(0)
    await expect(detail.getByLabel('文档原文')).toHaveText(
        '手册 V1 <img src=x>'
    )
})
test('API 历史版本严格携带接口版本，并发冲突后要求刷新', async ({ page }) => {
    await page.setViewportSize({ width: 414, height: 896 })
    const { dialog } = await openVersions(page, true)
    await expect(dialog.getByText(/当前内容或配置已变化/)).toBeVisible()
    await dialog.getByRole('button', { name: '刷新列表' }).click()
    await expect(
        dialog.getByRole('button', { name: '与当前对比' })
    ).toBeVisible()
})
