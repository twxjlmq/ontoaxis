import { expect, type Locator } from '@playwright/test'

export async function expectButtonContentCentered(button: Locator) {
    await expect(button.locator('svg')).toBeVisible()
    const centers = await button.evaluate((root) => {
        const icon = root.querySelector('svg')
        const label = root.querySelector('span')
        if (!icon || !label) throw new Error('按钮缺少图标或文字')
        return [root, icon, label].map((element) => {
            const { top, height } = element.getBoundingClientRect()
            return top + height / 2
        })
    })
    expect(Math.max(...centers) - Math.min(...centers)).toBeLessThanOrEqual(0.5)
}

export async function expectActionIcons(scope: Locator, names: string[]) {
    for (const name of names) {
        await expectButtonContentCentered(
            scope.getByRole('button', { name, exact: true }).first()
        )
    }
}
