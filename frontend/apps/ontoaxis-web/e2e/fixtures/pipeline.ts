import type { Page, Route } from '@playwright/test'

export function pipelineButton(page: Page) {
    return (name: string) => page.getByRole('button', { name, exact: true })
}

// 由用例决定何时返回或中止，避免用固定延时模拟慢查询。
export async function holdPreviews(page: Page) {
    const requests: Route[] = []
    await page.route('**/api/pipeline/flow/preview', (route) => {
        requests.push(route)
    })
    return requests
}
