import { expect, test } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
const now = '2026-12-17T00:00:00Z'
const bytes = Buffer.from('id,name\n1,海棠\n')
const row = {
    id: 'source-1',
    name: '订单.csv',
    originalName: '订单.csv',
    size: bytes.length,
    sha256: 'a'.repeat(64),
    version: 1,
    state: 'READY',
    removable: true,
    audit: {
        creator: '资源创建者',
        createTime: now,
        updater: '资源修改者',
        updateTime: now,
    },
}
test('文件上传、检索、详情、下载和删除使用受控接口', async ({ page }) => {
    await configurationWorkspace(page)
    let saved = false,
        query = ''
    await page.route('**/api/dataconnection/file/**', async (route) => {
        const req = route.request()
        const url = new URL(req.url())
        let data: unknown
        if (req.method() === 'POST')
            expect(req.headers()['x-csrf-token']).toBe('fresh')
        if (url.pathname.endsWith('/quota'))
            data = {
                available: true,
                quota: 2048,
                limit: 1024,
                used: saved ? row.size : 0,
            }
        else if (url.pathname.endsWith('/list')) {
            query = url.searchParams.get('query') ?? ''
            const items = saved && row.name.includes(query) ? [row] : []
            data = { items, total: items.length }
        } else if (url.pathname.endsWith('/upload')) {
            expect(req.headers()['content-type']).toBe(
                'application/octet-stream'
            )
            expect(req.postDataBuffer()).toEqual(bytes)
            expect(url.searchParams.get('name')).toBe(row.name)
            saved = true
            data = row
        } else if (url.pathname.endsWith('/download'))
            return route.fulfill({
                body: bytes,
                contentType: 'application/octet-stream',
            })
        else if (url.pathname.endsWith('/delete')) {
            expect(req.postDataJSON()).toEqual({ version: 1 })
            saved = false
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/settings')
    await expect(page.getByRole('link', { name: '任务管理' })).toBeVisible()
    await expect(
        page.getByRole('link', { name: /文件管理|数据源管理/ })
    ).toHaveCount(0)
    await page.getByRole('link', { name: '数据接入', exact: true }).click()
    await expect(page).toHaveURL(
        /\/dataconnection\/files\?application=dataconnection$/
    )
    const menu = page.getByRole('navigation', { name: '工作台导航' })
    await expect(menu.getByRole('link', { name: '文件管理' })).toBeVisible()
    await expect(menu.getByRole('link', { name: '数据源管理' })).toBeVisible()
    await expect(menu.getByRole('link', { name: '任务管理' })).toHaveCount(0)
    await expect(page.getByRole('button', { name: '上传文件' })).toBeEnabled()
    const picker = page.locator('input[type=file]')
    await picker.setInputFiles({
        name: 'blank.csv',
        mimeType: 'text/csv',
        buffer: Buffer.alloc(0),
    })
    await expect(page.getByText(/文件不能为空/)).toBeVisible()
    await picker.setInputFiles({
        name: row.name,
        mimeType: 'text/csv',
        buffer: bytes,
    })
    await expect(page.getByRole('cell', { name: row.name })).toBeVisible()
    await page.getByPlaceholder('输入文件名').fill('订单')
    await page.getByRole('button', { name: '搜索', exact: true }).click()
    await expect.poll(() => query).toBe('订单')
    await page.getByRole('button', { name: '详情' }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText(row.sha256)).toBeVisible()
    await expect(dialog.getByText('资源创建者')).toBeVisible()
    await expect(dialog.getByText('资源修改者')).toBeVisible()
    await dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    const download = page.waitForEvent('download')
    await page.getByRole('button', { name: '下载', exact: true }).click()
    expect((await download).suggestedFilename()).toBe(row.name)
    await page.getByRole('button', { name: '删除', exact: true }).click()
    await dialog.getByRole('button', { name: '删除', exact: true }).click()
    await expect(page.getByText('暂无符合条件的文件')).toBeVisible()
    expect(saved).toBe(false)
})
test('未配置存储卷时只读用户仅能查看文件摘要', async ({ page }) => {
    await configurationWorkspace(page, true)
    await page.route('**/api/dataconnection/file-folder/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [{ id: 'sales', name: '销售', version: 0 }],
            },
        })
    )
    await page.route('**/api/dataconnection/file/**', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: route.request().url().includes('/quota')
                    ? {
                          available: false,
                          limit: 1024,
                          quota: 2048,
                          used: row.size,
                      }
                    : { items: [row], total: 1 },
            },
        })
    )
    await page.goto('/dataconnection/files')
    await expect(page.getByText(/文件存储尚未就绪/)).toBeVisible()
    await expect(page.getByRole('tree').getByText('销售')).toBeVisible()
    await expect(page.getByRole('cell', { name: row.name })).toBeVisible()
    await expect(
        page.getByRole('button', {
            name: /上传文件|下载|删除|新建|的操作|移动|重命名/,
        })
    ).toHaveCount(0)
})

test('窄屏下格式错误允许重新选取文件，关闭详情后可重开', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await configurationWorkspace(page)
    let attempts = 0
    await page.route('**/api/dataconnection/file/**', (route) => {
        const url = route.request().url()
        if (url.includes('/upload')) {
            attempts++
            if (attempts === 1)
                return route.fulfill({
                    status: 422,
                    json: { code: 422, msg: '格式错误' },
                })
            return route.fulfill({
                json: { code: 200, msg: '成功', data: row },
            })
        }
        const items = attempts > 1 ? [row] : []
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: url.includes('/quota')
                    ? {
                          available: true,
                          quota: 2048,
                          limit: 1024,
                          used: items.length * row.size,
                      }
                    : { items, total: items.length },
            },
        })
    })
    await page.goto('/dataconnection/files')
    const upload = page.getByRole('button', { name: '上传文件' })
    await expect(upload).toBeEnabled()
    const picker = page.locator('input[type=file]')
    await picker.setInputFiles({
        name: row.name,
        mimeType: 'text/csv',
        buffer: Buffer.from('id,name\n1'),
    })
    await expect(page.getByText(/文件内容校验失败/)).toBeVisible()
    await expect(upload).toBeEnabled()
    await picker.setInputFiles({
        name: row.name,
        mimeType: 'text/csv',
        buffer: bytes,
    })
    for (let attempt = 0; attempt < 2; attempt++) {
        await page.getByRole('button', { name: '详情', exact: true }).click()
        const dialog = page.getByRole('dialog')
        await expect(dialog.getByText(row.sha256)).toBeVisible()
        await dialog
            .getByRole('button', { name: '关闭', exact: true })
            .last()
            .click()
        await expect(dialog).toHaveCount(0)
    }
    expect(
        await page.evaluate(
            () => document.documentElement.scrollWidth <= window.innerWidth
        )
    ).toBe(true)
})

test('在目录中上传，重命名并跨目录批量移动、搜索和删除', async ({ page }) => {
    await configurationWorkspace(page)
    let folders = [
        {
            id: 'sales',
            name: '销售',
            parentId: null as string | null,
            version: 0,
        },
    ]
    let files = [{ ...row, folderId: 'orders' }]
    await page.route('**/api/dataconnection/file-folder/**', async (route) => {
        const request = route.request(),
            url = new URL(request.url())
        let data: unknown = folders
        if (url.pathname.endsWith('/create')) {
            expect(request.postDataJSON()).toEqual({
                name: '订单',
                parentId: 'sales',
            })
            const folder = {
                id: 'orders',
                name: '订单',
                parentId: 'sales',
                version: 0,
            }
            folders.push(folder)
            data = folder
        } else if (url.pathname.endsWith('/orders/update')) {
            const body = request.postDataJSON()
            const folder = folders.find((item) => item.id === 'orders')!
            expect(body.version).toBe(folder.version)
            Object.assign(folder, {
                name: body.name,
                parentId: body.parentId,
                version: folder.version + 1,
            })
            data = folder
        } else if (url.pathname.endsWith('/orders/delete')) {
            expect(request.postDataJSON()).toEqual({ version: 2 })
            folders = folders.filter((item) => item.id !== 'orders')
            data = undefined
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.route('**/api/dataconnection/file/**', async (route) => {
        const req = route.request(),
            url = new URL(req.url()),
            params = url.searchParams
        let data: unknown
        if (url.pathname.endsWith('/quota'))
            data = {
                available: true,
                quota: 4096,
                limit: 1024,
                used: files.length * row.size,
            }
        if (url.pathname.endsWith('/list')) {
            const items = files.filter(
                (item) =>
                    (params.get('allFolders') === 'true' ||
                        (params.get('folderId') ?? '') === item.folderId) &&
                    item.name.includes(params.get('query') ?? '')
            )
            data = { items, total: items.length }
        }
        if (url.pathname.endsWith('/upload')) {
            expect(params.get('folderId')).toBe('orders')
            const item = {
                ...row,
                id: 'source-2',
                originalName: '明细.csv',
                name: '明细.csv',
                folderId: 'orders',
            }
            files.push(item)
            data = item
        }
        if (url.pathname.endsWith('/source-1/rename')) {
            expect(req.postDataJSON()).toEqual({
                name: '订单汇总.csv',
                version: 1,
            })
            Object.assign(files[0]!, { name: '订单汇总.csv', version: 2 })
        }
        if (url.pathname.endsWith('/move')) {
            expect(req.postDataJSON()).toEqual({
                folderId: 'sales',
                files: [
                    { id: 'source-1', version: 2 },
                    { id: 'source-2', version: 1 },
                ],
            })
            files = files.map((item) => ({
                ...item,
                folderId: 'sales',
                version: item.version + 1,
            }))
        }
        if (url.pathname.endsWith('/batch-delete')) {
            expect(req.postDataJSON()).toEqual({
                files: [
                    { id: 'source-1', version: 3 },
                    { id: 'source-2', version: 2 },
                ],
            })
            files = []
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    const dialog = page.getByRole('dialog')
    const click = (name: string) =>
        page.getByRole('button', { name, exact: true }).click()
    const panel = page.getByRole('region', { name: '文件目录' })
    const tree = panel.getByRole('tree')
    const folderAction = async (name: string, action: string) => {
        await tree.getByRole('button', { name: name + '的操作' }).click()
        await page.getByRole('menuitem', { name: action, exact: true }).click()
    }
    const location = page.getByRole('navigation', { name: '当前目录' })
    const saveName = async (name: string) => {
        await dialog.getByRole('textbox').fill(name)
        await dialog.getByRole('button', { name: '保存' }).click()
        await expect(dialog).toHaveCount(0)
    }
    const selectAll = () =>
        page.getByRole('columnheader').locator('label').click()
    await page.goto('/dataconnection/files')
    await tree.getByText('销售', { exact: true }).click()
    await expect(location).toContainText('销售')
    await expect(
        tree.getByRole('button', { name: '根目录的操作' })
    ).toHaveCount(0)
    await expect(
        tree.getByRole('button', { name: /^(重命名|移动|删除)$/ })
    ).toHaveCount(0)
    await panel.getByRole('button', { name: '新建' }).click()
    await saveName('订单')
    await expect(location).toContainText('订单')
    await expect(page.getByRole('cell', { name: row.name })).toBeVisible()
    await folderAction('订单', '删除')
    await expect(page.getByText('请先移走目录中的文件和子目录。')).toBeVisible()
    await page.locator('input[type=file]').setInputFiles({
        name: '明细.csv',
        mimeType: 'text/csv',
        buffer: bytes,
    })
    await expect(page.getByRole('cell', { name: '明细.csv' })).toBeVisible()
    await page
        .getByRole('row')
        .filter({ hasText: '订单.csv' })
        .getByRole('button', { name: '重命名' })
        .click()
    await saveName('订单汇总.csv')
    await expect(page.getByRole('cell', { name: '订单汇总.csv' })).toBeVisible()
    await tree.getByRole('button', { name: '销售的操作' }).click()
    await expect(page.getByRole('menuitem', { name: '移动' })).toBeVisible()
    const filePanel = page.locator('.ont-list-card')
    const desktopTree = await panel.boundingBox()
    const desktopFiles = await filePanel.boundingBox()
    expect(
        desktopFiles!.x - (desktopTree!.x + desktopTree!.width)
    ).toBeGreaterThanOrEqual(16)
    expect(desktopFiles!.y).toBeCloseTo(desktopTree!.y)
    await page.keyboard.press('Escape')
    await expect(page.getByRole('menu', { name: '销售的操作' })).toBeHidden()
    await expect(location).toContainText('订单')
    await selectAll()
    await expect(
        page.getByRole('button', { name: '删除', exact: true }).first()
    ).toBeInViewport()
    await expect(
        page.getByText('待绑定', { exact: true }).first()
    ).toBeVisible()
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    const mobileTree = await panel.boundingBox()
    const mobileFiles = await filePanel.boundingBox()
    expect(
        mobileFiles!.y - (mobileTree!.y + mobileTree!.height)
    ).toBeGreaterThanOrEqual(12)
    await tree.getByRole('button', { name: '订单的操作' }).press('Enter')
    await expect(page.getByRole('menuitem', { name: '重命名' })).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(page.getByRole('menuitem', { name: '重命名' })).toBeHidden()
    await expect(
        page.getByRole('button', { name: '批量移动' })
    ).toBeInViewport()
    expect(
        await page.evaluate(
            () => document.documentElement.scrollWidth <= window.innerWidth
        )
    ).toBe(true)
    await page.setViewportSize({ width: 1280, height: 850 })

    await click('批量移动')
    await dialog.getByRole('combobox').click()
    await page
        .getByRole('option', { name: '根目录 / 销售', exact: true })
        .click()
    await dialog.getByRole('button', { name: '移动', exact: true }).click()
    await expect(page.getByText('暂无符合条件的文件')).toBeVisible()
    await folderAction('订单', '重命名')
    await saveName('历史')
    await expect(location).toContainText('历史')
    await folderAction('历史', '移动')
    await dialog.getByRole('combobox').click()
    await page.getByRole('option', { name: '根目录', exact: true }).click()
    await dialog.getByRole('button', { name: '移动', exact: true }).click()
    await expect(location).toContainText('历史')
    await expect(location).not.toContainText('销售')
    await tree.getByText('销售', { exact: true }).click()
    await expect(page.getByRole('cell', { name: '明细.csv' })).toBeVisible()
    await folderAction('历史', '删除')
    await expect(dialog).toContainText('历史')
    await expect(location).toContainText('销售')
    await dialog.getByRole('button', { name: '删除', exact: true }).click()
    await expect(tree.getByText('历史')).toHaveCount(0)
    await expect(location).toContainText('销售')
    await location.getByRole('button', { name: '根目录' }).click()
    await expect(page.getByText('暂无符合条件的文件')).toBeVisible()
    await page.getByPlaceholder('输入文件名').fill('汇总')
    await page.getByText('全部目录', { exact: true }).click()
    await page.getByRole('button', { name: '根目录 / 销售' }).click()
    await expect(location).toContainText('销售')
    await expect(page.getByRole('cell', { name: '明细.csv' })).toBeVisible()
    await selectAll()
    await click('批量删除')
    await expect(dialog).toContainText('2 个文件')
    await dialog.getByRole('button', { name: '删除', exact: true }).click()
    await expect(page.getByText('暂无符合条件的文件')).toBeVisible()
    expect(files).toHaveLength(0)
})
