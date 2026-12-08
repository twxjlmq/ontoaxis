import { expect, test } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

test('系统管理拥有角色页面，旧访问管理路由不再承载角色配置', async ({
    page,
}) => {
    await mockWorkspace(page)
    await page.goto('/system/roles')
    await expect(
        page.getByRole('heading', { name: '角色管理', exact: true })
    ).toBeVisible()
    await page.goto('/access/roles')
    await expect(
        page.getByRole('heading', { name: '页面不存在', exact: true })
    ).toBeVisible()
})
