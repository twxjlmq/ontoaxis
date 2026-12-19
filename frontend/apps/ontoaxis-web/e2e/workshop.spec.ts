import { openDesignerTab } from './fixtures/designer'
import { test, expect, type Page } from './fixtures/browser'
import { configurationWorkspace } from './fixtures/configuration'

const audit = { creator: '小林', createTime: '2026-12-18T00:00:00Z' }
async function openApps(page: Page, readOnly = false) {
    await configurationWorkspace(page.context(), readOnly, true)
    const requests: string[] = []
    const title = '处理说明'
    const initial = {
        name: title,
        description: '',
        pages: [
            {
                id: 'p',
                name: '首页',
                sections: [
                    {
                        id: 's',
                        name: '分区 1',
                        columns: 2,
                        widgets: [
                            {
                                id: 'text',
                                name: '提示',
                                kind: 'TEXT',
                                text: '已发布内容',
                                refId: '',
                                version: 0,
                                bindings: {},
                                fields: [],
                                source: '',
                            },
                        ],
                    },
                ],
            },
        ],
        variables: [],
    }
    let definition = initial
    let version = 0,
        release = 0
    const summary = () => ({
        id: 'example',
        name: definition.name,
        description: '',
        audit,
        version,
        release,
        changed: release === 0,
    })
    await page.context().route('**/api/workshop/app/**', (route) => {
        const url = new URL(route.request().url())
        const action = url.pathname.split('/').pop()!
        const data = (value: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data: value } })
        if (action === 'list')
            return data({
                items: [
                    readOnly
                        ? { ...summary(), release: 1, version: 2 }
                        : summary(),
                ],
                total: 1,
                page: 1,
                pageSize: 20,
            })
        if (action === 'copy' || url.pathname.endsWith('/copy-id/detail'))
            return data({
                summary: { ...summary(), id: 'copy-id', name: '处理说明副本' },
                definition: { ...definition, name: '处理说明副本' },
            })
        if (action === 'detail')
            return data({
                summary: { ...summary(), version: 2, release: 1 },
                definition,
            })
        const body = route.request().postDataJSON()
        requests.push(action)
        expect(body.version).toBe(version)
        version++
        if (action === 'publish') release++
        else definition = body.definition
        return data({ summary: summary(), definition })
    })
    await page.goto('/workshop/apps')
    return { requests, definition: () => definition }
}

async function createBlank(page: Page) {
    page = await openDesignerTab(page, '新建应用')
    const picker = page.getByRole('dialog', { name: '新建应用' })
    await picker.getByRole('button', { name: '空白应用' }).click()
    await picker.getByRole('button', { name: '开始搭建' }).click()
    await page.getByRole('textbox', { name: '应用名称' }).fill('日常工作台')
    return page
}

async function addText(page: Page, name: string, text: string) {
    await page
        .getByRole('button', { name: '添加组件', exact: true })
        .first()
        .click()
    const picker = page.getByRole('dialog', { name: '添加组件' })
    await picker.getByRole('textbox', { name: '搜索组件' }).fill('文本')
    await picker.getByRole('button', { name: '文本', exact: true }).click()
    await page.getByPlaceholder('输入组件名称').fill(name)
    await page.getByPlaceholder('输入要展示的文本').fill(text)
}

test('搭建应用、拖动排序、预览不写入，确认后发布', async ({ page }, info) => {
    await page.setViewportSize({ width: 1540, height: 920 })
    const app = await openApps(page)
    page = await createBlank(page)
    await addText(page, '工作提示', '今天需要处理的订单')
    await addText(page, '值班说明', '紧急订单优先')
    const tiles = page.getByRole('article')
    await page
        .getByRole('button', { name: '移动值班说明' })
        .dragTo(tiles.first())
    await expect(tiles.first()).toContainText('值班说明')
    await page.screenshot({ path: info.outputPath('editor.png') })
    await page.getByRole('button', { name: '预览', exact: true }).click()
    await expect(page.getByText('紧急订单优先')).toBeVisible()
    expect(app.requests).toEqual([])
    await page.getByRole('button', { name: '退出预览' }).click()
    await page.getByRole('button', { name: '发布', exact: true }).click()
    const confirm = page.getByRole('dialog', { name: '发布应用' })
    await confirm.getByRole('button', { name: '取消' }).click()
    expect(app.requests).toEqual([])
    await page.getByRole('button', { name: '发布', exact: true }).click()
    await confirm.getByRole('button', { name: '确认发布' }).click()
    await expect(
        page.getByRole('button', { name: '运行', exact: true })
    ).toBeVisible()
    await expect(page).toHaveURL('/workshop/apps/design/example')
    expect(app.requests).toEqual(['create', 'publish'])
    expect(
        app.definition().pages[0].sections[0].widgets.map((w) => w.name)
    ).toEqual(['值班说明', '工作提示'])
    await page.getByRole('button', { name: '版本', exact: true }).click()
    await expect(page.getByRole('dialog', { name: '版本' })).toContainText(
        '1 个页面'
    )
})

test('窄屏模板选择与放弃未保存更改', async ({ page }, info) => {
    await page.setViewportSize({ width: 720, height: 850 })
    await openApps(page)
    const list = page
    page = await openDesignerTab(page, '新建应用')
    const picker = page.getByRole('dialog', { name: '新建应用' })
    await page.emulateMedia({ colorScheme: 'dark' })
    await picker.getByRole('button', { name: '待办工作台' }).click()
    await expect(
        picker.getByRole('button', { name: '开始搭建' })
    ).toBeDisabled()
    await page.screenshot({ path: info.outputPath('templates.png') })
    await picker.getByRole('button', { name: '取消' }).click()
    await expect.poll(() => page.isClosed()).toBe(true)
    page = await createBlank(list)
    await addText(page, '处理说明', '已更新')
    await page.getByRole('button', { name: '返回应用列表' }).click()
    await page.getByRole('button', { name: '放弃更改' }).click()
    await expect.poll(() => page.isClosed()).toBe(true)
    await expect(list.getByRole('button', { name: '新建应用' })).toBeVisible()
})

test('复制应用后在新标签页编辑副本', async ({ page }) => {
    await openApps(page)
    await page.getByRole('button', { name: '复制', exact: true }).click()
    const designer = await openDesignerTab(page, '确认复制')
    await expect(designer).toHaveURL('/workshop/apps/design/copy-id')
    await expect(
        designer.getByRole('textbox', { name: '应用名称' })
    ).toHaveValue('处理说明副本')
    await expect(
        page.getByRole('button', { name: '处理说明' }).first()
    ).toBeVisible()
})

test('仅查看权限无法创建、改写或发布应用', async ({ page }) => {
    await openApps(page, true)
    page = await openDesignerTab(page, '处理说明')
    await expect(page.getByText('已发布内容')).toBeVisible()
    await expect(
        page.getByRole('button', { name: /发布|保存草稿|添加组件|新建应用/ })
    ).toHaveCount(0)
})
