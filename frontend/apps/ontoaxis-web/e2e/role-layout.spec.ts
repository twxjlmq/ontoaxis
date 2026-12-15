import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('角色筛选控件对齐，侧栏无冗余标题，列表在窄屏内滚动', async ({ page }) => {
    await mockWorkspace(page)
    await page.route('**/api/system/role/list?**', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    items: [
                        {
                            id: '00000000-0000-4000-8000-000000000001',
                            code: 'system_admin',
                            name: '系统管理员',
                            enabled: true,
                            builtin: true,
                            version: 0,
                        },
                    ],
                    total: 1,
                    page: 1,
                    pageSize: 20,
                },
            },
        })
    )
    await page.setViewportSize({ width: 1440, height: 960 })
    await page.goto('/system/roles?application=system')
    await expect(
        page.getByRole('row').filter({ hasText: 'system_admin' })
    ).toBeVisible()
    await expect(page.locator('.ont-sidebar-heading')).toHaveText('系统管理')
    await expect(page.getByText('应用导航', { exact: true })).toHaveCount(0)
    const input = page.getByRole('textbox', { name: '搜索角色', exact: true })
    const search = page.getByRole('button', { name: '搜索', exact: true })
    const create = page.getByRole('button', { name: '新增角色', exact: true })
    const boxes = await Promise.all([
        input.boundingBox(),
        search.boundingBox(),
        create.boundingBox(),
    ])
    const centers = boxes.map((box) => {
        if (!box) throw new Error('筛选控件无可见布局')
        return box.y + box.height / 2
    })
    expect(Math.max(...centers) - Math.min(...centers)).toBeLessThanOrEqual(1)
    const row = page.getByRole('row').filter({ hasText: 'system_admin' })
    await expect(row.getByText('内置', { exact: true })).toBeVisible()
    await expect(row.getByText('启用', { exact: true })).toBeVisible()
    await expect(row.getByRole('button', { name: '编辑' })).toBeDisabled()
    await expect(row.getByRole('button', { name: '删除' })).toBeDisabled()
    await expect(create.locator('svg')).toBeVisible()
    for (const name of ['编辑', '授权', '成员', '删除']) {
        await expect(
            row.getByRole('button', { name, exact: true }).locator('svg')
        ).toBeVisible()
    }
    for (const width of [1024, 390]) {
        await page.setViewportSize({ width, height: 844 })
        await expect(input).toBeVisible()
        await expect(search).toBeVisible()
        await expect(create).toBeVisible()
        if (width === 390) {
            const searchBox = await search.boundingBox()
            const createBox = await create.boundingBox()
            if (!searchBox || !createBox) throw new Error('列表操作不可见')
            expect(Math.abs(searchBox.y - createBox.y)).toBeLessThanOrEqual(1)
        }
        await expect(page.locator('body')).toHaveJSProperty(
            'scrollWidth',
            width
        )
    }
})
