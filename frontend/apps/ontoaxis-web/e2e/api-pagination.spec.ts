import { expect, test } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

test('接口分页配置可回填，拒绝参数重名，切换 POST 不携带分页设置', async ({
    page,
}) => {
    await configurationWorkspace(page)
    const time = '2026-12-17T00:00:00Z'
    const source = {
        id: 'sales',
        name: '分页来源',
        connector: 'rest-api',
        address: 'https://api.example/v1',
        catalog: '',
        dynamic: false,
        authType: 'NONE',
        parameters: {},
        documentId: '',
        owner: '李明',
        purpose: '查询订单',
        enabled: true,
        audit: { creator: '李明', createTime: time },
        version: 3,
    }
    const endpoint = {
        id: 'orders',
        name: '查询订单',
        method: 'GET',
        path: 'orders',
        enabled: true,
        version: 7,
        updater: '李明',
        updatedAt: time,
        recordCount: 0,
        rules: {
            query: { limit: '20' },
            body: '',
            recordsPath: '/data',
            fields: {},
        },
    }
    let writes = 0
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const path = new URL(req.url()).pathname.replace(
            '/api/dataconnection/data-source/',
            ''
        )
        let data: unknown
        if (path === 'list') data = { items: [source], total: 1 }
        else if (path === 'types')
            data = [
                {
                    connector: 'rest-api',
                    name: 'API 接口',
                    category: '接口',
                    defaultPort: 0,
                    databaseLabel: '',
                    parameters: [],
                },
            ]
        else if (path === 'sales/detail') data = source
        else if (path === 'sales/history') data = { items: [], total: 0 }
        else if (path === 'sales/endpoints/list')
            data = { items: [endpoint], total: 1 }
        else if (path === 'sales/endpoints/orders/update') {
            const body = req.postDataJSON()
            expect(body.version).toBe(endpoint.version)
            if (writes === 0) {
                expect(body.rules.pagination).toEqual({
                    mode: 'CURSOR',
                    positionParam: 'after',
                    sizeParam: 'rows',
                    start: 0,
                    pageSize: 100,
                    maxPages: 20,
                    nextCursorPath: '/paging/next',
                    hasMorePath: '',
                })
            } else {
                expect(body.method).toBe('POST')
                expect(body.rules.pagination).toBeUndefined()
            }
            writes++
            endpoint.rules = body.rules
            endpoint.method = body.method
            endpoint.version++
            data = endpoint
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: source.name, exact: true }).click()
    const detail = page.locator('.ont-source-detail')
    await detail.getByRole('tab', { name: '接口管理' }).click()
    const edit = detail
        .getByRole('row')
        .filter({ hasText: endpoint.name })
        .getByRole('button', { name: '编辑' })
    await edit.click()
    const editor = page.getByRole('dialog', { name: '编辑接口' })
    const save = editor.getByRole('button', { name: '保存' })
    await editor.getByText('偏移量', { exact: true }).click()
    await expect(save).toBeDisabled()
    await expect(editor.getByText(/不能与查询参数名重复/)).toBeVisible()
    await editor.getByLabel('每页条数参数名').fill('rows')
    await expect(save).toBeEnabled()
    await editor.getByText('游标', { exact: true }).click()
    await expect(save).toBeDisabled()
    await editor.getByLabel('游标参数名').fill('after')
    await editor.getByLabel('下一游标路径').fill('/paging/next')
    await save.click()
    await expect(editor).toHaveCount(0)
    await edit.click()
    await expect(editor.getByLabel('游标参数名')).toHaveValue('after')
    await expect(editor.getByLabel('下一游标路径')).toHaveValue('/paging/next')
    await editor.getByText('POST', { exact: true }).click()
    await expect(editor.getByLabel('分页采集')).toHaveCount(0)
    await save.click()
    await expect(editor).toHaveCount(0)
    expect(writes).toBe(2)
})
