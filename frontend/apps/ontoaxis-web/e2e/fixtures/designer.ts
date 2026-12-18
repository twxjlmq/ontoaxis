import { expect, type Page } from '@playwright/test'

export async function openDesignerTab(list: Page, name: string) {
    const entry = list.getByRole('button', { name, exact: true }).first()
    await expect(entry).toBeVisible()
    const original = list.url()
    const opened = list.context().waitForEvent('page')
    await entry.click()
    const designer = await opened
    const size = list.viewportSize()
    if (size) await designer.setViewportSize(size)
    await expect(designer).toHaveURL(/\/design(\/[^/?]+)?$/)
    const content = designer.locator('.ont-designer-content')
    await expect(content).toBeVisible()
    if (size)
        expect(await content.boundingBox()).toEqual({ x: 0, y: 0, ...size })
    await expect(
        designer.locator('.ont-workspace-header, .ont-application-sidebar')
    ).toHaveCount(0)
    await expect(list).toHaveURL(original)
    expect(await designer.evaluate(() => window.opener === null)).toBe(true)
    return designer
}
