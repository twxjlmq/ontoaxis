import { expect, test, type Page } from './fixtures/browser'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
const saved = {
    id: 'layout',
    title: '客户服务',
    version: 1,
    owned: true,
    recipient: '',
    creator: '林舟',
    createdAt: '2026-12-10T04:00:00Z',
    layout: {
        entries: [{ key: 'OBJECT:client', x: 0, y: 34, pin: true }],
        width: 216,
        mode: '资源类型',
    },
}
async function open(
    page: Page,
    mode: 'owner' | 'reader' | 'conflict' | 'directory' | 'pages' | 'restricted'
) {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'lineage:graph:read',
                ...(mode === 'reader' ? [] : ['lineage:view:write']),
                ...(mode === 'directory' ? ['system:directory:read'] : []),
            ])
        )
    )
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'root',
                        name: '数据加工',
                        icon: 'lucide:workflow',
                        menuType: 'APPLICATION',
                        sortOrder: 1,
                        enabled: true,
                        parentId: null,
                    },
                    {
                        id: 'graph',
                        name: '工作流血缘',
                        icon: 'lucide:network',
                        menuType: 'PAGE',
                        sortOrder: 1,
                        enabled: true,
                        parentId: 'root',
                        operations: [],
                        routePath: '/workflow-lineage',
                        accessPermissionCode: 'lineage:graph:read',
                    },
                ])
            )
        )
    )
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(
            ok({
                viewerKey: 'a',
                truncated: false,
                nodes: [
                    {
                        kind: 'OBJECT',
                        id: 'client',
                        name: '客户',
                        version: 1,
                        status: 'ACTIVE',
                        inputs: [],
                    },
                ],
            })
        )
    )
    const history =
        mode === 'owner' ? [] : [{ ...saved, owned: mode !== 'reader' }]
    const writes: unknown[] = []
    let visible = true
    await page.route('**/api/lineage/views**', (r) => {
        const req = r.request()
        if (req.method() === 'GET' && mode === 'restricted' && history.length) {
            const hidden = {
                ...saved,
                title: '部分资源不可见',
                version: 2,
                layout: null,
            }
            return r.fulfill(
                ok(req.url().includes('?id=') ? [hidden, saved] : [hidden])
            )
        }
        if (req.method() === 'GET' && mode === 'pages') {
            const query = new URL(req.url()).searchParams
            const start = (Number(query.get('page')) - 1) * 20
            if (query.has('id'))
                return r.fulfill(
                    ok(
                        Array.from(
                            { length: Math.min(20, 21 - start) },
                            (_, i) => ({
                                ...saved,
                                id: query.get('id'),
                                version: 21 - start - i,
                                title: '历史画面',
                            })
                        )
                    )
                )
            return r.fulfill(
                ok(
                    Array.from(
                        { length: Math.min(20, 21 - start) },
                        (_, i) => ({
                            ...saved,
                            id: 'view-' + (start + i),
                            title: '服务端画面 ' + (start + i),
                            version: 21,
                        })
                    )
                )
            )
        }
        if (req.method() === 'GET')
            return r.fulfill(
                ok(
                    visible
                        ? req.url().includes('?id=')
                            ? history
                            : history.slice(0, 1)
                        : []
                )
            )
        const body = req.postDataJSON()
        writes.push(body)
        if (mode === 'conflict')
            return r.fulfill({ status: 409, json: { code: 409, msg: '冲突' } })
        if (req.url().endsWith('/delete')) {
            history.length = 0
            return r.fulfill(ok(true))
        }
        history.unshift({
            ...saved,
            ...body,
            id: saved.id,
            version: body.version + 1,
        })
        return r.fulfill(ok(history[0]))
    })
    await page.route(
        '**/api/system/identity-platform/directory/user/list?*',
        (r) =>
            r.fulfill(
                ok({
                    issuer: 'issuer',
                    hasMore: false,
                    users: [
                        {
                            id: 'person-id',
                            displayName: '刘晓',
                            username: 'lx',
                            enabled: true,
                        },
                    ],
                })
            )
    )
    await page.goto('/workflow-lineage')
    await button(page, '演示画面').click()
    await button(page, '服务端视图').click()
    return {
        writes,
        revoke: () => {
            visible = false
        },
    }
}
test('服务端视图独立于本机画面，支持新版本、历史恢复与共享撤回', async ({
    page,
}) => {
    const { writes } = await open(page, 'owner')
    await button(page, '新建视图').click()
    await page.getByLabel('视图名称').fill('概览')
    await button(page, '确认保存').click()
    await expect(button(page, '概览 · V1')).toBeVisible()
    expect(writes[0]).toMatchObject({
        version: 0,
        id: '',
        title: '概览',
        recipient: '',
        layout: { entries: [{ key: 'OBJECT:client' }] },
    })
    expect(JSON.stringify(writes[0])).not.toContain('客户')
    await button(page, '保存新版').click()
    await page.getByLabel('视图名称').fill('新版')
    await button(page, '确认保存').click()
    await expect(button(page, '新版 · V2')).toBeVisible()
    await button(page, '历史版本').click()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '概览 · V1' })
        .click()
    await button(page, '历史版本').click()
    await button(page, '恢复为新版').click()
    await button(page, '确认保存').click()
    await expect(button(page, '概览 · V3')).toBeVisible()
    await button(page, '共享').click()
    await page.getByLabel('接收人主体标识').fill('peer')
    await button(page, '确认保存').click()
    await expect(page.getByText('共享给 peer')).toBeVisible()
    await button(page, '共享').click()
    await button(page, '撤回共享').click()
    await button(page, '确认撤回').click()
    await expect(button(page, '概览 · V5')).toBeVisible()
    expect(writes[4]).toMatchObject({ recipient: '', version: 4, id: 'layout' })
    await page
        .locator('.ont-views')
        .getByRole('button', { name: '删除', exact: true })
        .click()
    await button(page, '确认删除').click()
    await expect(page.getByText('还没有个人或共享视图')).toBeVisible()
    expect(writes[5]).toEqual({ version: 5 })
})
test('共享用户只读，打开时重查已撤回的共享', async ({ page }) => {
    const { revoke } = await open(page, 'reader')
    await expect(button(page, '客户服务 · V1')).toBeVisible()
    for (const name of ['新建视图', '历史版本', '删除', '共享'])
        await expect(
            page.locator('.ont-views').getByRole('button', { name })
        ).toHaveCount(0)
    revoke()
    await button(page, '客户服务 · V1').click()
    await expect(page.getByText(/视图已变更或无权打开/)).toBeVisible()
    await expect(button(page, '客户服务 · V1')).toHaveCount(0)
})
test('视图修订冲突保留输入，不自动覆盖', async ({ page }) => {
    const { writes } = await open(page, 'conflict')
    await button(page, '保存新版').click()
    await page.getByLabel('视图名称').fill('保留标题')
    await button(page, '确认保存').click()
    await expect(page.getByText(/数据已变化/)).toBeVisible()
    await expect(page.getByLabel('视图名称')).toHaveValue('保留标题')
    expect(writes).toHaveLength(1)
})
test('使用平台用户目录的主体 ID 共享视图', async ({ page }) => {
    const { writes } = await open(page, 'directory')
    await button(page, '共享').click()
    await page.getByRole('combobox', { name: '搜索接收人' }).fill('刘晓')
    await page.getByRole('option', { name: '刘晓 · lx' }).click()
    await button(page, '确认保存').click()
    await expect(button(page, '客户服务 · V2')).toBeVisible()
    expect(writes[0]).toMatchObject({ recipient: 'person-id', version: 1 })
})

test('翻页查看服务端布局与历史，恢复旧版仍以最新修订作为基线', async ({
    page,
}) => {
    const { writes } = await open(page, 'pages')
    await button(page, '下一页').click()
    await expect(button(page, '服务端画面 20 · V21')).toBeVisible()
    await button(page, '历史版本').click()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '下一页' })
        .click()
    await expect(button(page, '历史画面 · V1')).toBeVisible()
    await button(page, '恢复为新版').click()
    await button(page, '确认保存').click()
    await expect.poll(() => writes.length).toBe(1)
    expect(writes[0]).toMatchObject({ version: 21, title: '历史画面' })
})

test('资源授权收回后视图所有者仍可删除，不能覆盖共享状态', async ({ page }) => {
    const { writes } = await open(page, 'restricted')
    await expect(button(page, '部分资源不可见 · V2')).toBeDisabled()
    await expect(button(page, '共享')).toBeDisabled()
    await button(page, '历史版本').click()
    await expect(button(page, '客户服务 · V1')).toBeVisible()
    await expect(button(page, '恢复为新版')).toHaveCount(0)
    await button(page, '客户服务 · V1').click()
    await page
        .locator('.ont-views')
        .getByRole('button', { name: '删除', exact: true })
        .click()
    await button(page, '确认删除').click()
    await expect(page.getByText('还没有个人或共享视图')).toBeVisible()
    expect(writes).toEqual([{ version: 2 }])
})
