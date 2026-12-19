import { expect, type Locator } from '@playwright/test'

/** 在节点可见后检查，避免把画布尚未挂载误判为生产构建隐藏了署名。 */
export async function expectFlowAttribution(canvas: Locator) {
    const attribution = canvas.locator('.vue-flow__attribution')
    if (process.env.ONTOAXIS_TEST_PRODUCTION === '1') {
        await expect(attribution).toHaveCount(0)
        return
    }
    await expect(attribution).toHaveClass(/\bbottom\b/)
    await expect(attribution).toHaveClass(/\bleft\b/)
    await expect(
        attribution.getByRole('link', { name: 'Vue Flow attribution' })
    ).toBeVisible()
}
