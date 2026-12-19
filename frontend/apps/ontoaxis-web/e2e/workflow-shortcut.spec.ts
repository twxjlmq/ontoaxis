import { expect, test, type Page } from '@playwright/test'
import { mockWorkspace } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
async function openDesigner(page: Page, withGraph: boolean) {
    const browser = page.context()
    await mockWorkspace(browser)
    await browser.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'logic:function:read',
                ...(withGraph ? ['lineage:graph:read'] : []),
            ])
        )
    )
    const summary = {
        id: 'cost',
        name: '总价计算',
        code: 'cost',
        description: '',
        version: 1,
        release: 1,
        owner: 'u',
        changed: false,
        audit: { creator: '小林', createTime: '2026-12-18T02:00:00Z' },
    }
    await browser.route('**/api/logic/function/cost/detail?*', (r) =>
        r.fulfill(
            ok({
                summary,
                definition: {
                    name: summary.name,
                    code: summary.code,
                    description: '',
                    inputs: [
                        { name: 'count', type: 'NUMBER', description: '' },
                    ],
                    blocks: [
                        {
                            name: 'result',
                            operator: 'VALUE',
                            arguments: [{ kind: 'REF', value: 'count' }],
                        },
                    ],
                    outputType: 'NUMBER',
                    tests: [],
                },
            })
        )
    )
    await browser.route('**/api/lineage/graph', (r) =>
        r.fulfill(
            ok({
                truncated: false,
                nodes: [
                    {
                        id: summary.id,
                        kind: 'FUNCTION',
                        name: summary.name,
                        inputs: [],
                        version: 1,
                        status: 'PUBLISHED',
                    },
                ],
            })
        )
    )
    await page.goto('/logic/functions/design/cost')
    const input = page.getByLabel('运行输入 count')
    await expect(input).toBeVisible()
    return input
}

test('已保存的函数在新标签定位工作流节点，保留原输入', async ({ page }) => {
    const input = await openDesigner(page, true)
    await input.fill('7')
    await expect(
        input.evaluate((el) =>
            el.dispatchEvent(
                new KeyboardEvent('keydown', {
                    key: 'i',
                    ctrlKey: true,
                    bubbles: true,
                    cancelable: true,
                })
            )
        )
    ).resolves.toBe(true)
    await input.blur()
    const opened = page.waitForEvent('popup')
    await page.keyboard.press('Control+i')
    const graph = await opened
    await expect(graph).toHaveURL('/workflow-lineage?kind=FUNCTION&id=cost')
    await expect(graph.locator('.ont-w-node.chosen')).toContainText('总价计算')
    expect(await graph.evaluate(() => window.opener === null)).toBe(true)
    await expect(page).toHaveURL('/logic/functions/design/cost')
    await expect(input).toHaveValue('7')
})

test('无血缘权限时不占用快捷键', async ({ page }) => {
    await openDesigner(page, false)
    const available = await page.evaluate(() =>
        window.dispatchEvent(
            new KeyboardEvent('keydown', {
                key: 'i',
                metaKey: true,
                bubbles: true,
                cancelable: true,
            })
        )
    )
    expect(available).toBe(true)
})
