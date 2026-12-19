import { expect, test, type Page } from '@playwright/test'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
const model = {
    kind: 'MODEL',
    id: 'p/old',
    name: '云服务 · old',
    version: 0,
    status: 'ACTIVE',
    inputs: [],
}
const ai = (id: string, name: string) => ({
    kind: 'AI_LOGIC',
    id,
    name,
    version: 2,
    status: 'PUBLISHED',
    inputs: [{ kind: 'MODEL', id: model.id, label: '使用模型', version: 0 }],
})
const functions = [
    ai('a', '订单归类'),
    ai('b', '检查风险'),
    ai('c', '处理反馈'),
]
const original = {
    name: 'reply',
    kind: 'LLM',
    resourceId: 'p',
    version: 0,
    model: 'old',
    bindings: { text: 'text' },
    prompt: '归类',
}
const other = { ...original, name: 'next', version: 1 }
async function open(page: Page, mode: 'batch' | 'stale' | 'viewer') {
    await mockWorkspace(page)
    const writes: unknown[] = []
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'lineage:graph:read',
                'aip:logic:read',
                'system:llm-provider:execute',
                ...(mode === 'viewer' ? [] : ['aip:logic:update']),
            ])
        )
    )
    const menu = {
        enabled: true,
        sortOrder: 1,
        icon: 'lucide:network',
        parentId: 'aip',
        menuType: 'PAGE',
    }
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        ...menu,
                        id: 'aip',
                        menuType: 'APPLICATION',
                        name: 'AIP',
                        parentId: null,
                    },
                    {
                        ...menu,
                        id: 'lineage',
                        routePath: '/workflow-lineage',
                        name: '工作流血缘',
                        accessPermissionCode: 'lineage:graph:read',
                        operations: [],
                    },
                    {
                        ...menu,
                        id: 'logic',
                        routePath: '/aip/logic',
                        name: 'AIP Logic',
                        accessPermissionCode: 'aip:logic:read',
                        sortOrder: 2,
                        operations: [
                            {
                                operationTypeId: 'update',
                                name: '编辑',
                                operationCode: 'update',
                                permissionCode: 'aip:logic:update',
                                enabled: true,
                                sortOrder: 1,
                            },
                        ],
                    },
                ])
            )
        )
    )
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ truncated: false, nodes: [model, ...functions] }))
    )
    let reads = 0
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(
            ok([
                { id: 'p', name: '云服务', version: 0, models: ['old'] },
                {
                    id: 'replacement',
                    name: '本地',
                    version: mode === 'stale' && reads++ ? 6 : 5,
                    models: ['new'],
                },
            ])
        )
    )
    for (const fn of functions) {
        const root = '**/api/aip/logic/' + fn.id
        const summary = {
            id: fn.id,
            name: fn.name,
            description: '',
            note: '',
            version: 3,
            release: 2,
            published: false,
            audit: { creator: '小林', createTime: '2026-12-19T02:00:00+08:00' },
        }
        const definition = {
            name: fn.name,
            description: '',
            inputs: ['text'],
            blocks: [original, other],
            output: 'next',
            outputType: 'STRING',
        }
        await page.route(root + '/detail?version=0', (r) =>
            r.fulfill(ok({ summary, definition }))
        )
        await page.route(root + '/update', (r) => {
            const body = r.request().postDataJSON()
            writes.push({ id: fn.id, ...body })
            if (fn.id === 'b')
                return r.fulfill({
                    status: 409,
                    json: { code: 409, msg: '修订已变更' },
                })
            return r.fulfill(
                ok({
                    summary: { ...summary, version: 4 },
                    definition: body.definition,
                })
            )
        })
    }
    await page.goto(
        '/workflow-lineage?' +
            new URLSearchParams(
                mode === 'stale'
                    ? { kind: 'AI_LOGIC', id: 'a' }
                    : { kind: 'MODEL', id: model.id }
            )
    )
    return writes
}

async function choose(page: Page) {
    await button(page, '替换模型').click()
    const modal = page.getByRole('dialog', { name: '替换模型', exact: true })
    await modal.getByRole('combobox', { name: '替换为' }).click()
    await page.getByRole('option', { name: '本地 · new · V5' }).click()
    return modal
}
test('从模型节点选择多个函数并保留其他步骤，冲突单独提示', async ({ page }) => {
    const writes = await open(page, 'batch')
    const modal = await choose(page)
    const apply = modal.getByRole('button', { name: '替换模型' })
    await expect(apply).toBeDisabled()
    await modal.getByText('订单归类 · V3').click()
    await modal.getByText('检查风险 · V3').click()
    await expect(modal).toContainText('已选 2 个函数，2 个步骤')
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('workflow-replace.png'),
            animations: 'disabled',
        })
    await apply.click()
    await page
        .getByRole('dialog', { name: '确认替换模型' })
        .getByRole('button', { name: '取消' })
        .click()
    expect(writes).toHaveLength(0)
    await apply.click()
    await button(page, '确认替换').click()
    await expect(modal).toContainText('已保存 1 / 2')
    await expect(modal).toContainText('冲突')
    expect(writes).toHaveLength(2)
    for (const id of ['a', 'b'])
        expect(writes).toContainEqual(
            expect.objectContaining({
                id,
                version: 3,
                definition: expect.objectContaining({
                    blocks: [
                        {
                            ...original,
                            model: 'new',
                            version: 5,
                            resourceId: 'replacement',
                        },
                        other,
                    ],
                }),
            })
        )
})

test('替换前重新读取服务商版本，变更后拒绝保存', async ({ page }) => {
    await page.emulateMedia({ colorScheme: 'dark' })
    const writes = await open(page, 'stale')
    const modal = await choose(page)
    await page.setViewportSize({ width: 420, height: 760 })
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect
        .poll(() => modal.evaluate((el) => el.scrollWidth <= el.clientWidth))
        .toBe(true)
    if (process.env.ONTOAXIS_AIP_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('workflow-replace-dark.png'),
            animations: 'disabled',
        })
    await modal.getByRole('button', { name: '替换模型' }).click()
    await button(page, '确认替换').click()
    await expect(modal).toContainText('服务商版本已变化')
    expect(writes).toHaveLength(0)
})

test('仅有查看权限时不提供替换入口', async ({ page }) => {
    await open(page, 'viewer')
    await expect(
        page.getByText('订单归类', { exact: true }).first()
    ).toBeVisible()
    await expect(button(page, '替换模型')).toHaveCount(0)
})
