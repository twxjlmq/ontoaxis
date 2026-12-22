import { expect, type Locator } from '@playwright/test'

/** 生产构建移除 Vue Flow 署名，开发环境裁切隐藏。 */
export async function expectFlowAttribution(canvas: Locator) {
    const attribution = canvas.locator('.vue-flow__attribution')
    if (process.env.ONTOAXIS_TEST_PRODUCTION === '1') {
        await expect(attribution).toHaveCount(0)
        return
    }
    await expect(attribution).toHaveCSS('clip-path', 'inset(100%)')
}
