import { test, expect, type Page } from '@playwright/test'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'

const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const audit = { creator: '小林', createTime: '2026-12-18T02:00:00Z' }
const summary = {
    id: 'ticket',
    name: '工单',
    code: 'Ticket',
    status: 'ACTIVE',
    visibility: 'NORMAL',
    description: '',
    owner: '小林',
    version: 1,
    publishedVersion: 1,
    icon: 'lucide:box',
    color: '#2463EB',
    audit,
}
const field = {
    code: 'status',
    name: '进度',
    type: 'ENUM',
    description: '',
    required: true,
    source: 'ACTION',
    field: '',
    display: 'TEXT',
    indexed: true,
    options: ['待处理', '已完成'],
    defaultValue: '',
    unit: '',
    precision: 0,
    scale: 0,
    referenceTypeId: '',
}
const definition = {
    ...summary,
    pluralName: '工单',
    identity: ['status'],
    titleProperty: 'status',
    deprecationReason: '',
    deprecationDate: '',
    replacementId: '',
    datasetId: '',
    revision: 0,
    properties: [
        field,
        { ...field, code: 'secret', name: '隐藏值', display: 'HIDDEN' },
    ],
}
const actions = ['关闭工单', '取消工单', '催办工单', '创建工单'].map(
    (name, i) => ({
        id: 'a' + i,
        typeName: summary.name,
        version: 2,
        audit,
        definition: {
            name,
            code: 'Ticket' + i,
            description: '保留说明',
            status: 'ACTIVE',
            typeId: 'ticket',
            linkTypeId: '',
            effect: i === 3 ? 'CREATE' : 'EDIT',
            parameters: [],
            required: [],
            defaults: { status: '已完成' },
            conditionField: i === 0 ? 'status' : '',
            conditionValue: i === 0 ? '待处理' : '',
            reviewer: i === 0 ? '' : 'reviewer',
        },
    })
)
const nodes = [
    {
        kind: 'OBJECT',
        id: 'ticket',
        name: '工单',
        version: 1,
        status: 'ACTIVE',
        inputs: [],
    },
    ...actions.map((a) => ({
        kind: 'ACTION',
        id: a.id,
        name: a.definition.name,
        version: a.version,
        status: 'ACTIVE',
        inputs: [
            {
                kind: 'OBJECT',
                id: 'ticket',
                version: 0,
                label: '作用类型',
                properties: [],
            },
        ],
    })),
]
async function setup(page: Page, enabled = true) {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'lineage:graph:read',
                'object:action:read',
                'object:type:read',
                'object:instance:read',
                'object:link:read',
                'object:action:update',
            ])
        )
    )
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'process',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: '数据加工',
                        icon: 'lucide:workflow',
                        sortOrder: 1,
                        enabled: true,
                    },
                    {
                        id: 'workflow',
                        parentId: 'process',
                        menuType: 'PAGE',
                        name: '工作流血缘',
                        icon: 'lucide:network',
                        sortOrder: 1,
                        enabled: true,
                        routePath: '/workflow-lineage',
                        operations: [],
                        accessPermissionCode: 'lineage:graph:read',
                    },
                    {
                        id: 'actions',
                        parentId: 'process',
                        menuType: 'PAGE',
                        name: '动作类型',
                        icon: 'lucide:zap',
                        sortOrder: 2,
                        enabled: true,
                        routePath: '/object/actions',
                        accessPermissionCode: 'object:action:read',
                        operations: [
                            {
                                operationTypeId: 'update',
                                operationCode: 'update',
                                name: '修改',
                                enabled,
                                sortOrder: 1,
                                permissionCode: 'object:action:update',
                            },
                        ],
                    },
                ])
            )
        )
    )
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ nodes, viewerKey: 'viewer', truncated: false }))
    )
    await page.route('**/api/object/type/ticket/detail?*', (r) =>
        r.fulfill(
            ok({
                definition,
                summary,
                release: 1,
                references: [],
                versions: [],
            })
        )
    )
    const writes: unknown[] = []
    for (const action of actions) {
        const path = '**/api/object/action/' + action.id
        await page.route(path + '/detail?*', (r) => r.fulfill(ok(action)))
        await page.route(path + '/update', (r) => {
            writes.push({ id: action.id, ...r.request().postDataJSON() })
            if (action.id === 'a2')
                return r.fulfill({
                    status: 409,
                    json: { code: 409, msg: '版本冲突', data: null },
                })
            return r.fulfill(
                ok({
                    ...action,
                    version: 3,
                    definition: r.request().postDataJSON().definition,
                })
            )
        })
    }
    await page.setViewportSize({ width: 1640, height: 950 })
    return writes
}
test('多选动作复制来源条件，忽略无变化和创建动作，独立报告版本冲突', async ({
    page,
}) => {
    const writes = await setup(page)
    await page.goto('/workflow-lineage?kind=OBJECT&id=ticket')
    await expect(page.locator('.ont-w-node[data-kind="ACTION"]')).toHaveCount(4)
    await page.keyboard.press('Control+a')
    await page.getByRole('button', { name: '更新提交条件' }).click()
    const panel = page.getByRole('dialog', { name: '更新提交条件' })
    await expect(panel).toContainText('创建动作没有当前对象')
    await panel.getByRole('combobox', { name: '来源动作' }).click()
    await page.getByRole('option', { name: '关闭工单' }).click()
    await panel.getByRole('button', { name: '查看更改（2）' }).click()
    await expect(panel).toContainText('需审批')
    expect(writes).toHaveLength(0)
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('workflow-conditions.png'),
            animations: 'disabled',
        })
    await panel.getByRole('button', { name: '确认更新' }).click()
    await expect(panel).toContainText('已保存 · V3')
    await expect(panel).toContainText('版本已变化')
    expect(writes).toHaveLength(2)
    for (const a of actions.slice(1, 3))
        expect(writes).toContainEqual({
            id: a.id,
            version: a.version,
            definition: {
                ...a.definition,
                conditionField: 'status',
                conditionValue: '待处理',
            },
        })
})
test('单个动作复用属性控件，返回修改后可取消且不保存', async ({ page }) => {
    const writes = await setup(page)
    await page.goto('/workflow-lineage?kind=ACTION&id=a1')
    await page.getByRole('button', { name: '更新提交条件' }).click()
    const panel = page.getByRole('dialog', { name: '更新提交条件' })
    await panel.getByRole('combobox', { name: '当前对象属性' }).click()
    await expect(page.getByRole('option', { name: '隐藏值' })).toHaveCount(0)
    await page.getByRole('option', { name: '进度' }).click()
    await expect(panel.getByRole('combobox', { name: '进度' })).toBeAttached()
    await panel.getByText('请选择', { exact: true }).click()
    await page.getByRole('option', { name: '已完成' }).click()
    await panel.getByRole('button', { name: '查看更改（1）' }).click()
    await expect(panel).toContainText('进度 等于 已完成')
    await panel.getByRole('button', { name: '返回修改' }).click()
    await panel.getByRole('button', { name: '取消' }).click()
    await expect(panel).toHaveCount(0)
    expect(writes).toHaveLength(0)
})
test('缺少有效动作修改菜单绑定时不显示更新提交条件', async ({ page }) => {
    await setup(page, false)
    await page.goto('/workflow-lineage?kind=ACTION&id=a1')
    await expect(page.locator('.ont-w-node.chosen')).toContainText('取消工单')
    await expect(
        page.getByRole('button', { name: '更新提交条件' })
    ).toHaveCount(0)
})
