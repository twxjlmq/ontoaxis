import { test, expect, type Page } from './fixtures/browser'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const input = (
    kind: string,
    id: string,
    label: string,
    version = 0,
    properties: string[] = []
) => ({ kind, id, label, version, properties })
const node = (
    kind: string,
    id: string,
    name: string,
    inputs: ReturnType<typeof input>[] = []
) => ({ kind, id, name, version: 2, status: 'ACTIVE', inputs })
const person = {
    ...node('OBJECT', 'person', '客户'),
    properties: ['城市', '状态'],
}
const nodes = [
    person,
    node('OBJECT', 'account', '账户'),
    node('LINK', 'accountOwner', '客户持有账户', [
        input('OBJECT', 'person', '来源类型'),
        input('OBJECT', 'account', '目标类型'),
    ]),
    node('ACTION', 'edit', '转移账户', [
        input('LINK', 'accountOwner', '变更关联'),
    ]),
    node('ACTION', 'change', '更新客户', [
        input('OBJECT', 'person', '写入属性', 0, ['状态']),
    ]),
    node('ACTION', 'old', '旧版动作'),
    {
        ...node('AUTOMATION', 'review', '复核客户状态', [
            input('OBJECT', 'person', '对象触发', 0, ['状态']),
        ]),
        potentialTriggers: [
            input('ACTION', 'change', '潜在触发源', 2, ['状态']),
            input('ACTION', 'old', '潜在触发源', 1),
            input('ACTION', 'invisible', '无权动作'),
        ],
    },
]
async function setup(page: Page, preview = false) {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'lineage:graph:read',
                'object:type:read',
                ...(preview ? ['object:instance:read'] : []),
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
                ])
            )
        )
    )
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ nodes, viewerKey: 'viewer-one', truncated: false }))
    )
    await page.setViewportSize({ width: 1580, height: 970 })
}
async function screenshot(page: Page, name: string) {
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
        })
}
test('潜在触发源可开关，不进入直接依赖，隐藏版本冲突和不可见动作', async ({
    page,
}) => {
    await setup(page)
    await page.goto('/workflow-lineage?kind=AUTOMATION&id=review')
    const section = page.getByRole('region', { name: '自动化触发分析' })
    await expect(section).toContainText('潜在触发源 · 1')
    await expect(section).not.toContainText('旧版动作')
    const visible = page.locator('.ont-canvas')
    await expect(visible.getByText('更新客户', { exact: true })).toHaveCount(0)
    const toggle = page.getByRole('button', {
        name: '显示潜在触发源',
        exact: true,
    })
    await toggle.click()
    await expect(visible.getByText('更新客户', { exact: true })).toBeVisible()
    await expect(visible.getByText('潜在触发', { exact: true })).toBeVisible()
    await expect(page.getByLabel('所选资源详情')).toContainText('上游 · 1')
    await screenshot(page, 'workflow-triggers')
    await toggle.click()
    await expect(visible.getByText('潜在触发', { exact: true })).toHaveCount(0)
    await section.getByRole('button', { name: '在图中显示触发源' }).click()
    await expect(toggle).toHaveAttribute('aria-pressed', 'true')
})
test('关联悬停预览，聚焦关联时区分修改动作且无权不提供对象预览', async ({
    page,
}) => {
    await setup(page)
    await page.goto('/workflow-lineage?kind=OBJECT&id=person')
    const link = page.getByRole('button', {
        name: '查看关联用途 · 客户持有账户',
    })
    await expect(link).toBeVisible()
    await expect(page.getByRole('button', { name: '预览对象' })).toHaveCount(0)
    await link.hover()
    await expect(page.getByRole('tooltip')).toContainText('转移账户')
    await link.click()
    const uses = page.getByRole('region', { name: '关联用途' })
    await expect(uses).toContainText('编辑')
    await expect(uses).toContainText('转移账户')
    await uses.getByRole('button', { name: '高亮使用方' }).click()
    await expect(page.getByRole('heading', { name: '转移账户' })).toBeVisible()
})
test('对象预览按需读取、二次筛选和空结果，不把对象值写入画面', async ({
    page,
}) => {
    await setup(page, true)
    let calls = 0
    await page.route('**/api/object/instance/person/query', (r) => {
        calls++
        const query = r.request().postDataJSON()
        expect(query.pageSize).toBe(10)
        const items = query.search
            ? []
            : [
                  {
                      id: 'p1',
                      title: '预览标题',
                      businessKey: 'C1',
                      properties: {
                          城市: '厦门',
                          状态: '已启用',
                          未发布: '不应出现在表格',
                      },
                      release: 1,
                      version: 2,
                      runId: 'run',
                      deletionCandidate: false,
                      audit: {},
                  },
              ]
        return r.fulfill(ok({ total: items.length, items }))
    })
    await page.goto('/workflow-lineage?kind=OBJECT&id=person')
    const button = page.getByRole('button', { name: '预览对象' })
    await expect(button).toBeVisible()
    expect(calls).toBe(0)
    await button.click()
    const dialog = page.getByRole('dialog', { name: '预览对象 · 客户' })
    await expect(dialog).toContainText('预览标题')
    await expect(dialog).toContainText('厦门')
    await expect(dialog).not.toContainText('不应出现在表格')
    await screenshot(page, 'workflow-objects')
    await dialog.getByLabel('搜索对象').fill('unknown')
    await dialog.getByRole('button', { name: '查询' }).click()
    await expect(dialog).toContainText('暂无可见对象')
    await dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.getByRole('button', { name: '保存图' }).click()
    expect(
        await page.evaluate(() => JSON.stringify(localStorage))
    ).not.toContain('预览标题')
    expect(calls).toBe(2)
})

test('文本节点预览和双击修改，不解析 HTML 和链接', async ({ page }) => {
    await setup(page)
    await page.goto('/workflow-lineage?kind=OBJECT&id=person')
    await page.getByRole('button', { name: '文本', exact: true }).click()
    const editor = page.getByRole('dialog', { name: '文本节点' })
    const content = [
        '# 复核',
        '- **客户** *状态* `code`',
        '1. [伪链接](https://example.org)',
        '<img src=x>',
    ].join('\n')
    await editor.getByLabel('文本内容').fill(content)
    await expect(editor.locator('code')).toHaveText('code')
    await expect(editor.locator('img,a')).toHaveCount(0)
    await editor.getByRole('button', { name: '保存', exact: true }).click()
    const note = page.locator('.ont-canvas [data-kind="TEXT"]')
    await expect(note.locator('strong')).toHaveText('客户')
    await expect(note.locator('em')).toHaveText('状态')
    await expect(note.locator('img,a')).toHaveCount(0)
    await note.dblclick()
    await expect(editor.getByLabel('文本内容')).toHaveValue(content)
    await editor.getByLabel('文本内容').fill('## 更新')
    await editor.getByRole('button', { name: '保存', exact: true }).click()
    await expect(note.getByRole('heading', { level: 2 })).toHaveText('更新')
})

test('动作条件检查对输入错误保留编辑，并在修改对象时清除旧结论', async ({
    page,
}) => {
    await setup(page)
    await page.route('**/api/lineage/permissions?*', (r) => {
        const params = new URL(r.request().url()).searchParams
        const objectId = params.get('objectId')
        if (objectId === 'bad')
            return r.fulfill({
                status: 400,
                json: { code: 400, msg: '请检查对象编号' },
            })
        return r.fulfill(
            ok({
                self: true,
                enabled: true,
                nodes: nodes.map((n) => ({
                    kind: n.kind,
                    id: n.id,
                    access: 'VISIBLE',
                    reason: '可查看',
                })),
                action: params.get('actionId')
                    ? {
                          id: 'change',
                          version: 2,
                          effect: 'EDIT',
                          typeId: 'person',
                          conditionField: '状态',
                          requiresReview: false,
                          status: 'PASSED',
                          checks: [
                              {
                                  label: '条件',
                                  state: 'PASSED',
                                  reason: objectId
                                      ? '已满足对象条件'
                                      : '等待输入对象',
                              },
                          ],
                      }
                    : undefined,
            })
        )
    })
    await page.goto('/workflow-lineage?kind=ACTION&id=change')
    await expect(page.locator('[data-kind="ACTION"]').first()).toBeVisible()
    await page.getByRole('button', { name: '权限分析' }).click()
    const field = page.getByLabel('对象实例 ID')
    await field.fill('bad')
    await field.press('Enter')
    await expect(
        page.getByRole('button', { name: '重试', exact: true })
    ).toBeVisible()
    await field.fill('ok')
    await field.press('Enter')
    await expect(page.getByText('已满足对象条件')).toBeVisible()
    await field.fill('another')
    await expect(page.getByText('已满足对象条件')).toHaveCount(0)
    await page.getByRole('button', { name: '清除着色' }).click()
})
