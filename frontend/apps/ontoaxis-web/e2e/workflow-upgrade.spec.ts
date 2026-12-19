import { expect, test, type Page } from '@playwright/test'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const audit = { creator: '刘晓', createTime: '2026-12-18T03:00:00Z' }
const ref = (refId: string) => ({
    refId,
    version: 1,
    bindings: { orders: '$set.orders' },
})
const metric = { operator: 'SUM', measure: '', display: 'LINE' }
const widgets = [
    { id: 'total', name: '汇总', kind: 'FUNCTION', ...ref('amount') },
    {
        id: 'chart',
        name: '区域对比',
        kind: 'XY',
        refId: '',
        version: 0,
        bindings: {},
        analysis: {
            ...metric,
            function: ref('sales'),
            layers: [
                {
                    ...metric,
                    name: '同期',
                    fields: [],
                    source: '',
                    axis: 'RIGHT',
                    function: ref('sales'),
                },
            ],
        },
    },
    { id: 'risk', name: '风险判断', kind: 'FUNCTION', ...ref('risk') },
].map((item) => ({ ...item, source: '', fields: [], text: '' }))
const app = {
    name: '月报',
    description: '',
    variables: [],
    pages: [
        {
            name: '概览',
            id: 'main',
            sections: [{ name: '指标', id: 'area', columns: 2, widgets }],
        },
    ],
}
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
type Mode = 'publish' | 'upgrade' | 'conflict' | 'automation' | 'readonly'
async function open(page: Page, mode: Mode) {
    await mockWorkspace(page)
    const automate = mode === 'automation'
    const operations =
        mode === 'readonly'
            ? []
            : mode === 'publish' || mode === 'conflict'
              ? ['publish']
              : automate
                ? ['update']
                : ['update', 'publish']
    const routePath = automate ? '/automation/rules' : '/workshop/apps'
    const permission = automate ? 'automation:rule:' : 'workshop:app:'
    const perms = [
        'lineage:graph:read',
        permission + 'read',
        ...operations.map((op) => permission + op),
    ]
    if (mode !== 'publish') perms.push('logic:function:read')
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(ok(perms))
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
                        menuType: 'APPLICATION',
                        name: '应用',
                        parentId: null,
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
                        operations: operations.map((op, i) => ({
                            operationTypeId: op,
                            operationCode: op,
                            name: op,
                            permissionCode: permission + op,
                            enabled: true,
                            sortOrder: i + 1,
                        })),
                    },
                ])
            )
        )
    )
    const kind = automate ? 'AUTOMATION' : 'WORKSHOP'
    const names =
        mode === 'publish'
            ? ['月报', '季报', '年报']
            : automate
              ? ['每日计算']
              : ['月报']
    const nodes = names.map((name, i) => ({
        kind,
        name,
        version: 1,
        id: 'report' + i,
        status: 'PUBLISHED',
        inputs:
            i === 0
                ? []
                : [
                      {
                          id: 'report0',
                          kind: 'WORKSHOP',
                          version: 1,
                          label: '引用',
                      },
                  ],
    }))
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ truncated: false, nodes }))
    )
    const writes: unknown[] = []
    for (const node of nodes) {
        const steps = ['FUNCTION', 'ACTION', 'AGENT'].map((kind, i) => ({
            ...ref('amount'),
            kind,
            key: 'key' + i,
            name: '步骤' + i,
            requireTrue: false,
            text: '',
            reviewers: [],
            condition: '',
            expected: '',
        }))
        const rule = {
            name: node.name,
            description: '',
            triggerType: 'OBJECT',
            sourceId: 'orders',
            eventKind: 'ANY',
            matchMode: 'EVERY',
            field: '',
            operator: 'ALWAYS',
            expected: '',
            functionId: '',
            functionRelease: 0,
            inputs: {},
            requireTrue: false,
            actionId: '',
            actionVersion: 0,
            parameters: {},
            notification: '',
            steps,
        }
        let definition = automate ? rule : app
        const summary = {
            id: node.id,
            name: node.name,
            description: '',
            version: 3,
            release: 1,
            changed: node.name !== '年报',
            enabled: true,
            owner: '负责人',
            audit,
        }
        const root =
            (automate ? '**/api/automation/rule/' : '**/api/workshop/app/') +
            node.id
        let reads = 0
        await page.route(root + '/detail?release=0', (r) => {
            if (mode === 'conflict' && reads++ > 0) summary.version++
            return r.fulfill(ok({ summary, definition }))
        })
        for (const op of ['update', 'publish'])
            await page.route(root + '/' + op, (r) => {
                const body = r.request().postDataJSON()
                writes.push({ op, id: node.id, ...body })
                summary.version++
                if (op === 'publish') {
                    summary.release++
                    summary.changed = false
                } else definition = body.definition
                return r.fulfill(ok({ summary, definition }))
            })
    }
    await page.route('**/api/logic/function/*/detail?*', (r) => {
        const url = new URL(r.request().url())
        const id = url.pathname.split('/').at(-2)!
        const release = Number(url.searchParams.get('release')) || 3
        const name =
            id === 'risk'
                ? '校验风险'
                : id === 'sales'
                  ? '计算销售额'
                  : '订单汇总'
        return r.fulfill(
            ok({
                summary: {
                    name,
                    id,
                    code: id,
                    description: '',
                    owner: '负责人',
                    version: 4,
                    release,
                    changed: false,
                    audit,
                },
                definition: {
                    name,
                    code: id,
                    description: '',
                    inputs: [
                        {
                            name: 'orders',
                            type: 'OBJECT_SET',
                            typeId:
                                id === 'risk' && release === 3
                                    ? 'other'
                                    : 'order',
                            description: '',
                        },
                    ],
                    outputType: id === 'sales' ? 'AGGREGATION_2D' : 'NUMBER',
                    tests: [],
                    blocks: [],
                },
            })
        )
    })
    await page.goto('/workflow-lineage?kind=' + kind + '&id=report0')
    if (mode === 'publish') {
        await expect(button(page, '更新资源')).toBeVisible()
        await page.keyboard.press('Control+a')
    }
    if (mode !== 'readonly') await button(page, '更新资源').click()
    return writes
}
test('工作稿兼容性检查贯穿组件和多层图表，部分升级后单独确认发布', async ({
    page,
}) => {
    const writes = await open(page, 'upgrade')
    await expect(page.getByText('参数类型变化 · orders')).toBeVisible()
    await expect(button(page, '升级函数')).toBeDisabled()
    await page.getByText('部分升级', { exact: true }).click()
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('workflow-upgrade.png'),
            animations: 'disabled',
        })
    await button(page, '升级函数').click()
    expect(writes).toHaveLength(0)
    await button(page, '确认升级 1 项').click()
    await expect(page.getByText('已保存 1 / 1')).toBeVisible()
    const saved = structuredClone(app)
    for (const item of saved.pages[0]!.sections[0]!.widgets) {
        if (item.id === 'total') item.version = 3
        if (item.analysis) {
            item.analysis.function.version = 3
            item.analysis.layers[0]!.function.version = 3
        }
    }
    expect(writes).toEqual([
        { op: 'update', id: 'report0', version: 3, definition: saved },
    ])
    await button(page, '继续发布').click()
    await button(page, '发布应用').click()
    expect(writes).toHaveLength(1)
    await button(page, '确认发布 1 项').click()
    await expect(page.getByText('已发布 1 / 1')).toBeVisible()
    expect(writes.at(-1)).toEqual({ op: 'publish', id: 'report0', version: 4 })
})
test('按指定函数版本检查兼容，允许旧版可兼容的对象集合', async ({ page }) => {
    await open(page, 'upgrade')
    await expect(page.getByText('参数类型变化 · orders')).toBeVisible()
    await button(page, '选择版本').click()
    await page.getByLabel('校验风险 目标版本').fill('2')
    await button(page, '检查兼容性').click()
    await expect(page.getByText('V1 → V2')).toBeVisible()
    await expect(button(page, '升级函数')).toBeEnabled()
})
test('发布前工作稿变更则单独标明冲突，不发布他人改动', async ({ page }) => {
    const writes = await open(page, 'conflict')
    await page.getByText('全选', { exact: true }).click()
    await button(page, '发布应用').click()
    await button(page, '确认发布 1 项').click()
    await expect(page.getByText(/版本冲突/)).toBeVisible()
    expect(writes).toEqual([])
})
test('升级自动化只改变函数步骤，动作及助手保持绑定', async ({ page }) => {
    const writes = await open(page, 'automation')
    await button(page, '升级函数').click()
    await button(page, '确认升级 1 项').click()
    await expect(page.getByText('已保存 1 / 1')).toBeVisible()
    expect(writes[0]).toMatchObject({
        op: 'update',
        version: 3,
        definition: {
            steps: [
                { kind: 'FUNCTION', version: 3 },
                { kind: 'ACTION', version: 1 },
                { kind: 'AGENT', version: 1 },
            ],
        },
    })
})
test('缺少更新和发布权限时隐藏操作', async ({ page }) => {
    await open(page, 'readonly')
    await expect(button(page, '添加资源')).toBeVisible()
    await expect(button(page, '更新资源')).toHaveCount(0)
})

test('只有发布权限时直接发布多份工作稿，跳过已发布项', async ({ page }) => {
    const writes = await open(page, 'publish')
    await expect(
        page.getByText('已发布最新版本', { exact: true })
    ).toBeVisible()
    await expect(button(page, '发布应用')).toBeDisabled()
    await page.getByText('全选', { exact: true }).click()
    await button(page, '发布应用').click()
    expect(writes).toHaveLength(0)
    await button(page, '确认发布 2 项').click()
    await expect(page.getByText('已发布 2 / 2')).toBeVisible()
    expect(writes).toHaveLength(2)
    expect(writes).toEqual(
        expect.arrayContaining(
            ['report0', 'report1'].map((id) => ({
                op: 'publish',
                id,
                version: 3,
            }))
        )
    )
})
