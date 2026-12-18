import { expect, test } from '@playwright/test'
import type { Page } from '@playwright/test'
import { expectActionIcons } from './fixtures/actions'
import { mockWorkspace } from './fixtures/workspace'

async function pageStyles(page: Page) {
    return page.locator('.ont-list-page').evaluate((root) => {
        const read = (selector: string, properties: string[]) => {
            const element = root.querySelector(selector)
            if (!element) throw new Error(`列表页缺少${selector}`)
            const style = getComputedStyle(element)
            return properties.map((property) =>
                style.getPropertyValue(property)
            )
        }
        return {
            title: read('.ont-list-heading h2', [
                'font-size',
                'font-weight',
                'line-height',
                'margin',
            ]),
            description: read('.ont-list-heading p', [
                'font-size',
                'line-height',
                'margin',
                'color',
            ]),
            toolbar: read('.ont-list-toolbar', [
                'padding',
                'gap',
                'align-items',
            ]),
            card: read('.ont-list-card', [
                'background-color',
                'border-radius',
                'border-color',
            ]),
            table: read('.ont-data-table', [
                '--el-table-header-bg-color',
                '--el-table-border-color',
            ]),
        }
    })
}

test('角色和菜单共用标题、描述、工具栏及表格风格，菜单树窄屏不撑宽页面', async ({
    page,
}) => {
    await mockWorkspace(page)
    await page.setViewportSize({ width: 1440, height: 960 })
    await page.goto('/system/roles')
    await expect(page.getByText('暂无角色', { exact: true })).toBeVisible()
    await expect(page.locator('.ont-list-card .el-pagination')).toBeVisible()
    const roleStyles = await pageStyles(page)
    await page.goto('/system/menus')
    const treeRow = page.getByRole('row').filter({ hasText: '业务设置' })
    await expect(treeRow).toBeVisible()
    await expect(treeRow).toContainText(/2026年1月[12]日/)
    await expect(page.locator('.ont-list-card')).toContainText(/共 \d+ 项菜单/)
    await expect(page.locator('.ont-list-card .el-pagination')).toHaveCount(0)
    expect(await pageStyles(page)).toEqual(roleStyles)
    await expect(treeRow.getByText('启用', { exact: true })).toBeVisible()
    for (const width of [1440, 390]) {
        await page.setViewportSize({ width, height: 844 })
        const refresh = await page
            .getByRole('button', { name: '刷新菜单', exact: true })
            .boundingBox()
        const create = await page
            .getByRole('button', { name: '新增菜单', exact: true })
            .boundingBox()
        if (!refresh || !create) throw new Error('菜单工具栏不可见')
        expect(
            Math.abs(
                refresh.y + refresh.height / 2 - create.y - create.height / 2
            )
        ).toBeLessThanOrEqual(1)
        await expect(page.locator('body')).toHaveJSProperty(
            'scrollWidth',
            width
        )
    }
})

test('菜单读取失败使用统一错误区并支持重试，恢复前禁止新增', async ({
    page,
}) => {
    await mockWorkspace(page)
    let failed = true
    await page.route('**/api/system/menu/list', (route) =>
        failed
            ? route.fulfill({
                  status: 503,
                  json: { code: 503, msg: '暂不可用' },
              })
            : route.fallback()
    )
    await page.goto('/system/menus')
    await expect(
        page.locator('.ont-list-error').getByRole('alert')
    ).toBeVisible()
    await expect(
        page.getByRole('button', { name: '新增菜单', exact: true })
    ).toBeDisabled()
    failed = false
    await expectActionIcons(page.getByRole('main'), ['重试'])
    await page.getByRole('button', { name: '重试', exact: true }).click()
    await expect(
        page.getByRole('row').filter({ hasText: '业务设置' })
    ).toBeVisible()
    await expect(page.locator('.ont-list-error')).toHaveCount(0)
    await expect(
        page.getByRole('button', { name: '新增菜单', exact: true })
    ).toBeEnabled()
})

test('统一搜索Enter只提交一次，分页保留搜索条件并加载正确页码', async ({
    page,
}) => {
    await mockWorkspace(page)
    const requests: { q: string | null; page: string | null }[] = []
    await page.route('**/api/system/role/list?**', (route) => {
        const url = new URL(route.request().url())
        requests.push({
            q: url.searchParams.get('q'),
            page: url.searchParams.get('page'),
        })
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    items: [],
                    total: 41,
                    page: Number(url.searchParams.get('page')),
                    pageSize: 20,
                },
            },
        })
    })
    await page.goto('/system/roles')
    await expect(page.getByText('暂无角色', { exact: true })).toBeVisible()
    requests.length = 0
    await page
        .getByRole('textbox', { name: '搜索角色', exact: true })
        .fill('editor')
    await page
        .getByRole('textbox', { name: '搜索角色', exact: true })
        .press('Enter')
    await expect(page.getByText('暂无角色', { exact: true })).toBeVisible()
    expect(requests).toEqual([{ q: 'editor', page: '1' }])
    await page.getByRole('listitem', { name: '第 2 页', exact: true }).click()
    await expect.poll(() => requests.at(-1)).toEqual({ q: 'editor', page: '2' })
})
