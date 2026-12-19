import { expect, test, type Page } from '@playwright/test'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const audit = {
    creator: '刘晓',
    createTime: '2026-12-18T03:00:00Z',
    updater: '刘晓',
    updateTime: '2026-12-18T03:00:00Z',
}
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
const nextStatus = {
    PROPOSE: 'PROPOSED',
    WITHDRAW: 'DRAFT',
    DISCARD: 'DISCARDED',
    MERGE: 'MERGED',
}
type Mode = 'mixed' | 'workshop' | 'conflict' | 'readonly'
async function open(page: Page, mode: Mode) {
    await mockWorkspace(page)
    const automate = mode === 'conflict'
    const allowed = mode !== 'readonly'
    const kind = automate ? 'AUTOMATION' : 'WORKSHOP'
    const permission = automate ? 'automation:rule:' : 'workshop:app:'
    const routePath = automate ? '/automation/rules' : '/workshop/apps'
    const name = automate ? '每日计算' : '客户月报'
    const change = {
        kind,
        resourceId: 'report',
        baseVersion: 7,
        functionId: 'amount',
        fromVersion: 1,
        toVersion: 3,
    }
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'lineage:graph:read',
                'logic:function:read',
                permission + 'read',
                ...(mode === 'mixed' ? ['automation:rule:read'] : []),
                ...(allowed ? [permission + 'update'] : []),
            ])
        )
    )
    const menu = {
        enabled: true,
        sortOrder: 1,
        icon: 'lucide:network',
        parentId: 'apps',
        menuType: 'PAGE',
    }
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        ...menu,
                        id: 'apps',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: '应用',
                    },
                    {
                        ...menu,
                        id: 'graph',
                        routePath: '/workflow-lineage',
                        name: '工作流血缘',
                        accessPermissionCode: 'lineage:graph:read',
                        operations: [],
                    },
                    {
                        ...menu,
                        id: 'resource',
                        sortOrder: 2,
                        routePath,
                        name: '业务',
                        accessPermissionCode: permission + 'read',
                        operations: allowed
                            ? [
                                  {
                                      operationTypeId: 'type-update',
                                      operationCode: 'update',
                                      name: '更新',
                                      permissionCode: permission + 'update',
                                      enabled: true,
                                      sortOrder: 1,
                                  },
                              ]
                            : [],
                    },
                ])
            )
        )
    )
    const functions = ['amount', 'risk'].map((id, i) => ({
        id,
        name: i ? '风险校验' : '订单汇总',
        kind: 'FUNCTION',
        version: 3,
        status: 'PUBLISHED',
        inputs: [],
    }))
    const resource = {
        id: 'report',
        kind,
        name,
        version: 1,
        status: 'PUBLISHED',
        inputs: functions.map(({ id, kind }) => ({
            id,
            kind,
            version: 1,
            label: '引用',
        })),
    }
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ truncated: false, nodes: [resource, ...functions] }))
    )
    const writes: unknown[] = []
    // 分支提交与合并只允许经服务端提案接口完成，禁止客户端绕过并发校验直接发布。
    await page.route('**/api/{workshop/app,automation/rule}/**', (r) => {
        writes.push(r.request().url())
        return r.abort()
    })
    const branch = {
        id: 'upgrade',
        name: '月度升级',
        status: mode === 'mixed' ? 'PROPOSED' : 'DRAFT',
        version: mode === 'mixed' ? 2 : 0,
        changes:
            mode === 'mixed'
                ? [
                      change,
                      { ...change, kind: 'AUTOMATION', resourceId: 'rule' },
                  ]
                : [change],
        audit,
    }
    const root = '**/api/lineage/branches'
    await page.route(root + '?page=1', (r) =>
        r.fulfill(ok(branch.version ? [branch] : []))
    )
    await page.route(root + '/candidates?*', (r) => {
        const query = new URL(r.request().url()).searchParams
        expect(query.get('kind')).toBe(kind)
        expect(query.get('resourceId')).toBe(change.resourceId)
        return r.fulfill(
            ok([
                { ...change, compatible: true, reason: '' },
                {
                    ...change,
                    functionId: 'risk',
                    compatible: false,
                    reason: '参数类型变化',
                },
            ])
        )
    })
    await page.route(root + '/save', (r) => {
        const body = r.request().postDataJSON()
        writes.push(body)
        branch.version++
        branch.name = body.name
        branch.changes = body.changes
        return r.fulfill(ok(branch))
    })
    await page.route(root + '/upgrade/transition', (r) => {
        const body = r.request().postDataJSON()
        writes.push(body)
        const operation: keyof typeof nextStatus = body.operation
        if (
            (operation === 'MERGE' && mode === 'conflict') ||
            body.version !== branch.version
        )
            return r.fulfill({
                status: 409,
                json: { code: 409, msg: '工作稿版本已变化' },
            })
        branch.status = nextStatus[operation]
        branch.version++
        return r.fulfill(ok(branch))
    })
    await page.goto(
        mode === 'conflict'
            ? '/workflow-lineage?kind=FUNCTION&id=amount'
            : '/workflow-lineage?kind=' + kind + '&id=report'
    )
    return { writes, change }
}

async function propose(page: Page, mode: 'workshop' | 'conflict') {
    const { writes, change } = await open(page, mode)
    await button(page, '分支').click()
    await expect(page.getByText('暂无工作流分支')).toBeVisible()
    await button(page, '新建分支').click()
    await page.getByLabel('分支名称').fill('月度升级')
    await expect(button(page, '保存分支')).toBeDisabled()
    if (mode === 'conflict') {
        await page.getByRole('combobox', { name: '分支资源' }).click()
        await page.getByRole('option', { name: /每日计算/ }).click()
    }
    const item = (name: string) =>
        page
            .locator('.ont-change')
            .filter({ hasText: name })
            .getByRole('button', { name: '添加变更' })
    await expect(item('参数类型变化')).toBeDisabled()
    await item('订单汇总').click()
    await expect(button(page, '已添加')).toBeDisabled()
    await expect(button(page, '在图中定位')).toBeDisabled()
    if (mode === 'workshop') {
        await button(page, '分支列表').click()
        await button(page, '继续编辑').click()
        await expect(page.getByLabel('分支名称')).toHaveValue('月度升级')
        if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
            await page.screenshot({
                path: test.info().outputPath('workflow-branch.png'),
                animations: 'disabled',
            })
    }
    await button(page, '保存分支').click()
    await expect(page.getByText('草稿 · V1')).toBeVisible()
    expect(writes).toEqual([
        { id: '', name: '月度升级', version: 0, changes: [change] },
    ])
    await button(page, '分支列表').click()
    await page.getByRole('button', { name: /月度升级/ }).click()
    await expect(page.getByText(/工作稿 V7/)).toBeVisible()
    await button(page, '提交提案').click()
    await button(page, '确认').click()
    await expect(page.getByText('待合并 · V2')).toBeVisible()
    await expect(button(page, '保存分支')).toHaveCount(0)
    expect(writes[1]).toEqual({ version: 1, operation: 'PROPOSE' })
    return writes
}
test('Workshop 分支仅提交兼容的函数升级，合并前须确认且不发布应用', async ({
    page,
}) => {
    const writes = await propose(page, 'workshop')
    await button(page, '合并到主分支').click()
    await expect(page.getByText(/需另行发布/)).toBeVisible()
    await button(page, '取消').click()
    expect(writes).toHaveLength(2)
    await button(page, '合并到主分支').click()
    await button(page, '确认').click()
    await expect(page.getByText('已合并 · V3')).toBeVisible()
    expect(writes.slice(2)).toEqual([{ version: 2, operation: 'MERGE' }])
    await expect(button(page, '合并到主分支')).toHaveCount(0)
})
test('自动化工作稿发生冲突后保留提案，支持撤回及放弃', async ({ page }) => {
    const writes = await propose(page, 'conflict')
    await button(page, '合并到主分支').click()
    await button(page, '确认').click()
    await expect(page.getByText(/数据已变化/)).toBeVisible()
    await expect(page.getByText('待合并 · V2')).toBeVisible()
    await button(page, '撤回提案').click()
    await button(page, '确认').click()
    await expect(page.getByText('草稿 · V3')).toBeVisible()
    await button(page, '放弃分支').click()
    await button(page, '确认').click()
    await expect(page.getByText('已放弃 · V4')).toBeVisible()
    expect(writes.slice(2)).toEqual([
        { version: 2, operation: 'MERGE' },
        { version: 2, operation: 'WITHDRAW' },
        { version: 3, operation: 'DISCARD' },
    ])
})
test('只有资源查询权限时隐藏工作流分支', async ({ page }) => {
    await open(page, 'readonly')
    await expect(button(page, '添加资源')).toBeVisible()
    await expect(button(page, '分支')).toHaveCount(0)
})

test('跨应用提案在丢失自动化修改权限后只能查看', async ({ page }) => {
    const { writes } = await open(page, 'mixed')
    await button(page, '分支').click()
    await page.getByText('月度升级', { exact: true }).click()
    await expect(
        page.getByText('部分工作稿缺少修改权限，此分支仅可查看。')
    ).toBeVisible()
    await expect(button(page, '合并到主分支')).toHaveCount(0)
    await expect(button(page, '撤回提案')).toHaveCount(0)
    expect(writes).toHaveLength(0)
})
