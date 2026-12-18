import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const now = '2026-12-17T00:00:00Z'
const source = {
    id: 'manual',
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
const text = '# 用户手册\n<img src=x onerror="alert(1)">'
const snapshot = '已保存的手册'
const content = (value: string) => ({
    contentType: 'text/markdown',
    size: Buffer.byteLength(value),
    sha256: '1'.repeat(64),
    fetchedAt: now,
    contentBase64: Buffer.from(value).toString('base64'),
})

async function openDocument(page: Page, readOnly = false) {
    await configurationWorkspace(page, readOnly)
    const actions: string[] = []
    let syncCount = 0
    const summary = {
        id: 'success',
        sourceVersion: source.version,
        scheduled: false,
        success: true,
        changed: true,
        contentType: 'text/markdown',
        size: Buffer.byteLength(snapshot),
        sha256: '1'.repeat(64),
        message: '已更新快照',
        actor: '旧负责人',
        audit: { creatorId: 'sync-actor', creator: null, createTime: now },
        elapsedMs: 88,
        syncedAt: now,
    }
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const { pathname, searchParams } = new URL(req.url())
        let data: unknown
        if (pathname.endsWith('/list')) data = { items: [source], total: 1 }
        else if (pathname.endsWith('/types'))
            data = [
                {
                    connector: source.connector,
                    name: '在线文档',
                    category: '文档',
                    defaultPort: 0,
                    databaseLabel: '',
                    parameters: [],
                },
            ]
        else if (pathname.endsWith('/detail')) data = source
        else if (pathname.endsWith('/online-document/history')) {
            expect(searchParams.get('pageSize')).toBe('20')
            expect(searchParams.get('page')).toBe('1')
            actions.push('history')
            const items = readOnly
                ? [summary]
                : [
                      {
                          ...summary,
                          id: 'failure',
                          scheduled: true,
                          success: false,
                          changed: false,
                          message: '远程授权失败，请核对凭据',
                          size: 0,
                          sha256: '',
                          contentType: '',
                      },
                      summary,
                  ]
            data = { items, total: items.length }
        } else if (pathname.endsWith('/history')) data = { items: [], total: 0 }
        else if (pathname.includes('/manual/online-document/')) {
            expect(searchParams.get('version')).toBe('3')
            const action = pathname.slice(pathname.lastIndexOf('/') + 1)
            actions.push(action)
            expect(req.method()).toBe(action === 'sync' ? 'POST' : 'GET')
            if (action === 'preview') data = content(text)
            else if (action === 'snapshot' && syncCount)
                data = content(snapshot)
            else if (action === 'snapshot')
                return route.fulfill({ status: 404, json: { code: 404 } })
            else if (action === 'sync') {
                syncCount++
                if (syncCount > 1)
                    return route.fulfill({ status: 424, json: { code: 424 } })
                data = summary
            } else throw new Error(pathname)
        } else throw new Error(pathname)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: source.name, exact: true }).click()
    const detail = page.locator('.ont-source-detail')
    await expect(detail.getByRole('tab', { name: '已添加的表' })).toHaveCount(0)
    await detail.getByRole('tab', { name: '文档预览' }).click()
    return { detail, actions }
}

test('在线文档按纯文本预览，手动同步后查看快照，失败时保留上次内容并可追溯', async ({
    page,
}) => {
    const { detail, actions } = await openDocument(page)
    const preview = detail.getByLabel('文档原文')
    await expect(preview).toHaveText(text)
    await expect(preview.locator('img')).toHaveCount(0)
    await detail.getByText('上次同步', { exact: true }).click()
    await expect(detail.getByText(/当前配置暂无快照/)).toBeVisible()
    const sync = detail.getByRole('button', { name: '立即同步' })
    await sync.click()
    await expect(preview).toHaveText(snapshot)
    await sync.click()
    await expect(detail.getByText(/远程授权失败/)).toBeVisible()
    await expect(preview).toHaveText(snapshot)
    await detail.getByRole('tab', { name: '同步记录' }).click()
    await expect(detail.getByRole('button', { name: '定时同步' })).toBeVisible()
    await expect(detail.getByText('系统定时任务')).toBeVisible()
    await expect(detail.getByText('sync-actor')).toBeVisible()
    await expect(detail.getByText('旧负责人')).toHaveCount(0)
    await expect(detail.getByText('已更新', { exact: true })).toBeVisible()
    await expect(
        detail.getByText('远程授权失败，请核对凭据', { exact: true })
    ).toBeVisible()
    expect(actions).toEqual([
        'preview',
        'snapshot',
        'sync',
        'snapshot',
        'sync',
        'history',
    ])
})

test('只有读取权限时可看同步记录，不发起正文读取且没有同步入口', async ({
    page,
}) => {
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.setViewportSize({ width: 390, height: 844 })
    const { detail, actions } = await openDocument(page, true)
    await expect(detail.getByText(/权限才能查看正文/)).toBeVisible()
    await expect(detail.getByRole('button', { name: '立即同步' })).toHaveCount(
        0
    )
    await detail.getByRole('tab', { name: '同步记录' }).click()
    await expect(detail.getByText('已更新', { exact: true })).toBeVisible()
    await expect(detail.getByRole('button', { name: '定时同步' })).toHaveCount(
        0
    )
    expect(actions).toEqual(['history'])
})
