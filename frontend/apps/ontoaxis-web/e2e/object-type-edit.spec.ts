import { expect, test } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

test('按状态与可见性筛选，查看更改后保存，确认后才删除', async ({ page }) => {
    page.setDefaultTimeout(6000)
    await configurationWorkspace(page, false)
    const now = '2026-12-18T10:00:00+08:00'
    const metadata = {
        code: 'Order',
        name: '订单',
        description: '订单信息',
        icon: 'lucide:box',
        color: '#3366FF',
        status: 'ACTIVE',
        visibility: 'NORMAL',
    }
    const definition = {
        ...metadata,
        pluralName: '订单',
        deprecationReason: '',
        deprecationDate: '',
        replacementId: '',
        titleProperty: 'orderId',
        identity: ['orderId'],
        datasetId: '',
        revision: 0,
        properties: [
            {
                code: 'orderId',
                name: '订单号',
                type: 'STRING',
                source: 'ACTION',
                field: '',
                required: true,
                options: [],
                defaultValue: '',
                precision: 0,
                scale: 0,
                unit: '',
                description: '',
                display: 'TEXT',
                indexed: false,
                referenceTypeId: '',
            },
        ],
    }
    const summary = {
        ...metadata,
        id: 'orders',
        owner: '张三',
        version: 1,
        publishedVersion: 1,
        audit: { creator: '张三', createTime: now },
    }
    let deleted = false
    let filters = new URLSearchParams()
    await page.route('**/api/object/type/**', async (route) => {
        const request = route.request()
        const url = new URL(request.url())
        const path = url.pathname.split('/type/')[1]
        const respond = (data?: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        if (path === 'list') {
            filters = url.searchParams
            return respond({
                items: deleted ? [] : [summary],
                total: deleted ? 0 : 1,
            })
        }
        if (path === 'orders/delete') {
            expect(request.postDataJSON()).toEqual({ version: 2 })
            deleted = true
            return respond()
        }
        if (path === 'standalone/orders/update') {
            const body = request.postDataJSON()
            expect(body.version).toBe(1)
            expect(body.definition.description).toBe('每笔订单')
            expect(body.definition.status).toBe('EXPERIMENTAL')
            definition.status = summary.status = body.definition.status
            definition.description = summary.description =
                body.definition.description
            summary.version = summary.publishedVersion = 2
        } else expect(path).toBe('orders/detail')
        return respond({
            summary,
            definition,
            release: summary.publishedVersion,
            references: [],
            versions: [
                {
                    release: summary.publishedVersion,
                    publishedAt: now,
                    datasetId: '',
                    revision: 0,
                },
            ],
        })
    })
    await page.goto('/object/types')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await expect(button('订单')).toBeVisible()
    await expect(page.getByText(/归档/)).toHaveCount(0)
    await page.getByText('全部状态', { exact: true }).click()
    await page.getByRole('option', { name: '活跃' }).click()
    await expect.poll(() => filters.get('status')).toBe('ACTIVE')
    await page.getByText('全部可见性', { exact: true }).click()
    await page.getByRole('option', { name: '正常' }).click()
    await expect.poll(() => filters.get('visibility')).toBe('NORMAL')
    await button('订单').click()
    await expect(page.getByRole('textbox', { name: 'API 名称' })).toBeDisabled()
    await button('更多操作').click()
    await expect(page.getByText('活跃的对象类型无法删除')).toBeVisible()
    await page.keyboard.press('Escape')
    await page
        .getByRole('tabpanel', { name: '概述' })
        .getByText('活跃', { exact: true })
        .click()
    await page.getByRole('option', { name: '实验中' }).click()
    await page.getByPlaceholder('一个对象代表什么？').fill('每笔订单')
    await button('查看更改').click()
    await expect(button('保存至本体')).toBeEnabled()
    expect(summary.version).toBe(1)
    await button('保存至本体').click()
    await expect(page.getByText('已保存至本体 · V2')).toBeVisible()
    await button('更多操作').click()
    await page.getByRole('menuitem', { name: '删除对象类型' }).click()
    await button('暂存删除').click()
    await button('查看更改').click()
    await expect(page.getByText(/保留源数据集/)).toBeVisible()
    expect(deleted).toBe(false)
    await button('保存至本体').click()
    await expect(page.getByText('没有符合条件的对象类型')).toBeVisible()
    expect(deleted).toBe(true)
})
