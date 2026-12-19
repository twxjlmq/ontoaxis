import { test, expect, type Page } from './fixtures/browser'
import { expectFlowAttribution } from './fixtures/flow-attribution'
import { configuredMenus, mockWorkspace } from './fixtures/workspace'
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const ref = (kind: string, id: string, label: string, version = 0) => ({
    kind,
    id,
    label,
    version,
})
const resource = (
    kind: string,
    id: string,
    name: string,
    inputs: (ReturnType<typeof ref> & { properties?: string[] })[] = []
) => ({ kind, id, name, version: 2, status: 'PUBLISHED', inputs })
const nodes = [
    resource('SOURCE', 's', '销售系统'),
    resource('TABLE', 't', '客户原始表', [ref('SOURCE', 's', '数据来源')]),
    resource('PIPELINE', 'p', '清理客户', [ref('TABLE', 't', '原始数据')]),
    resource('DATASET', 'data', '客户数据', [ref('PIPELINE', 'p', '输出')]),
    resource('OBJECT', 'person', '客户', [
        ref('DATASET', 'data', '对象映射', 1),
        ref('DATASET', 'hidden', '无权限数据集'),
    ]),
    resource('FUNCTION', 'fn', '消费统计', [
        ref('OBJECT', 'person', '参数'),
        ref('WORKSHOP', 'app', '环路'),
    ]),
    resource('WORKSHOP', 'app', '运营分析', [ref('FUNCTION', 'fn', '图表')]),
]
async function workspace(page: Page, workflow = false) {
    await mockWorkspace(page)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(ok(['lineage:graph:read']))
    )
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'processing',
                        parentId: null,
                        menuType: 'APPLICATION',
                        name: '数据加工',
                        icon: 'lucide:workflow',
                        sortOrder: 1,
                        enabled: true,
                    },
                    {
                        id: 'lineage',
                        parentId: 'processing',
                        menuType: 'PAGE',
                        name: workflow ? '工作流血缘' : '数据血缘',
                        icon: 'lucide:network',
                        sortOrder: 1,
                        enabled: true,
                        routePath: workflow ? '/workflow-lineage' : '/lineage',
                        operations: [],
                        accessPermissionCode: 'lineage:graph:read',
                    },
                ])
            )
        )
    )
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ nodes, viewerKey: 'viewer-a', truncated: true }))
    )
}
test('数据血缘按资源展开，版本偏差和闭环影响范围，搜索并聚焦', async ({
    page,
}) => {
    await page.addInitScript(() => {
        window.addEventListener('error', (event) => {
            if (event.message.includes('ResizeObserver'))
                document.documentElement.dataset.resizeError = event.message
        })
    })
    await page.setViewportSize({ width: 1520, height: 960 })
    await workspace(page)
    await page.goto('/lineage?kind=OBJECT&id=person')
    const canvas = page.locator('.ont-canvas')
    const details = page.getByLabel('所选资源详情')
    await expect(page.getByText(/返回的血缘图已截断/)).toBeVisible()
    await expect(canvas.getByText('客户数据', { exact: true })).toBeVisible()
    await expect(details.getByText('与展示版本 V2 不一致')).toBeVisible()
    await expect(page.getByText(/无权限数据集/)).toHaveCount(0)
    await details.getByRole('tab', { name: '影响范围' }).click()
    await expect(details.getByText(/共 2 个下游资源/)).toBeVisible()
    await details.getByText('上游追溯', { exact: true }).click()
    await expect(details.getByText(/共 0 个上游资源/)).toBeVisible()
    await details.getByText('下游影响', { exact: true }).click()
    await expect(details.getByText('2 跳', { exact: false })).toBeVisible()
    await canvas.getByText('消费统计', { exact: true }).click()
    await expect(
        details.getByRole('heading', { name: '消费统计' })
    ).toBeVisible()
    await page.getByRole('button', { name: '展开下游' }).click()
    await expect(canvas.getByText('运营分析', { exact: true })).toBeVisible()
    await canvas.getByText('客户数据', { exact: true }).click()
    await page.getByRole('button', { name: '展开上游' }).click()
    await expect(canvas.getByText('清理客户', { exact: true })).toBeVisible()
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('graph.png'),
            animations: 'disabled',
        })
    const search = page.getByLabel('搜索资源', { exact: true })
    await search.fill('销售')
    await search.press('Enter')
    await expect(
        details.getByRole('heading', { name: '销售系统' })
    ).toBeVisible()
    await expect(canvas.getByText('客户原始表', { exact: true })).toBeVisible()
    await search.fill('')
    await page.getByRole('combobox', { name: '资源类型' }).press('ArrowDown')
    await page.getByRole('option', { name: '对象类型', exact: true }).click()
    await expect(
        page.getByLabel('资源搜索').getByRole('button', { name: /客户/ })
    ).toHaveCount(1)
    await expect(page.locator('html')).not.toHaveAttribute('data-resize-error')
})
test('血缘请求失败后重试与空数据', async ({ page }) => {
    await workspace(page)
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ nodes: [], viewerKey: 'viewer-a', truncated: false }))
    )
    await page.route(
        '**/api/lineage/graph',
        (r) => r.fulfill({ status: 503 }),
        { times: 1 }
    )
    await page.goto('/lineage')
    await expect(page.locator('.ont-lineage .el-alert--error')).toBeVisible()
    await page.getByRole('button', { name: '刷新', exact: true }).click()
    await expect(page.getByText('暂无可见资源')).toBeVisible()
})

test('血缘按整套评估通过率着色，保留测试目标版本并定位运行结果', async ({
    page,
}) => {
    await workspace(page)
    const logic = resource('AI_LOGIC', 'logic', '订单分流', [
        ref('AGENT', 'assistant', '函数步骤', 2),
    ])
    const assistant = resource('AGENT', 'assistant', '退货助手')
    const suite = {
        ...resource('AI_LOGIC_EVAL', 'logic', '退货分类基线', [
            ref('AI_LOGIC', 'logic', '评估目标', 1),
        ]),
        evaluation: { runId: 'run-1', release: 1, passed: 1, total: 2 },
    }
    const pending = {
        ...resource('AGENT_EVAL', 'assistant', '助手回归', [
            ref('AGENT', 'assistant', '评估目标', 2),
        ]),
        evaluation: { runId: '', release: 2, passed: 0, total: 3 },
    }
    const draft = resource('AI_LOGIC', 'draft', '新分流')
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(
            ok({
                nodes: [logic, suite, assistant, pending, draft],
                viewerKey: 'viewer-a',
                truncated: false,
            })
        )
    )
    await page.setViewportSize({ width: 1520, height: 920 })
    await page.goto('/lineage?kind=AI_LOGIC&id=logic')
    const bottom = page.getByLabel('关联评估集')
    await expect(bottom).toContainText('1 / 2 通过 · 50%')
    await expect(bottom).toContainText('评估目标与当前展示的发布版本不同')
    await expect(bottom.getByRole('link')).toHaveAttribute(
        'href',
        /aip\/logic\?kind=AI_LOGIC&id=logic&release=1&run=run-1/
    )
    await page.getByText('评估通过率', { exact: true }).click()
    const canvas = page.locator('.ont-canvas')
    await expect(canvas.locator('[data-eval="partial"]')).toHaveCount(2)
    await expect(canvas.getByText('待运行')).toBeVisible()
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('evaluation-lineage.png'),
            animations: 'disabled',
        })
    await canvas.getByText('退货助手', { exact: true }).click()
    await expect(bottom).toContainText('尚无完整运行')
    await expect(bottom.getByRole('link')).toHaveCount(0)
    await page
        .getByLabel('资源搜索')
        .getByRole('button', { name: /新分流/ })
        .click()
    await expect(bottom).toContainText('未找到可见的关联评估集')
    await expect(canvas.getByText('无可见评估')).toBeVisible()
})

const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
async function workflow(page: Page) {
    await workspace(page, true)
    const customer = { ...nodes[4], properties: ['电话', '邮箱'] }
    const action = resource('ACTION', 'call', '联系客户', [
        { ...ref('OBJECT', 'person', '写入属性'), properties: ['电话'] },
    ])
    const app = resource('WORKSHOP', 'window', '客户中心', [
        ref('ACTION', 'call', '组件 · 联系按钮'),
        ref('OBJECT', 'person', '变量 · 当前客户'),
    ])
    const data = [
        ...nodes.filter((n) => n.id !== 'person'),
        customer,
        action,
        app,
    ]
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ nodes: data, viewerKey: 'viewer-a', truncated: false }))
    )
    await page.setViewportSize({ width: 1580, height: 940 })
    await page.goto('/workflow-lineage?kind=OBJECT&id=person')
    const canvas = page.locator('.ont-canvas')
    await expect(canvas.getByText('客户', { exact: true })).toBeVisible()
    return canvas
}
test('工作流血缘按类型折叠、属性用途和 Workshop 组件联动', async ({ page }) => {
    const canvas = await workflow(page)
    await expect(page.getByText('无权限数据集')).toHaveCount(0)
    await page.getByRole('combobox', { name: '选择对象属性' }).click()
    await page.getByRole('option', { name: '电话' }).click()
    await expect(page.getByText(/已知直接引用 1 处/)).toBeVisible()
    await canvas.getByRole('button', { name: '收起下游动作类型 · 1' }).click()
    await expect(canvas.getByText('联系客户')).toHaveCount(0)
    await canvas.getByRole('button', { name: '展开下游动作类型 · 1' }).click()
    await expect(canvas.getByText('联系客户')).toBeVisible()
    await button(page, '固定到左侧').click()
    await expect(button(page, '取消固定')).toBeVisible()
    await button(page, 'Workshop 分屏').click()
    await page
        .locator('.ont-app-panel')
        .getByText(/联系按钮/)
        .click()
    await expect(page.getByRole('heading', { name: '联系客户' })).toBeVisible()
    await expect(
        page.locator('.ont-app-panel').getByText(/联系按钮/)
    ).toHaveAttribute('aria-pressed', 'true')
    await canvas
        .getByText('客户', { exact: true })
        .click({ modifiers: ['Control'] })
    await expect(page.getByText('选择详情 · 2')).toBeVisible()
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('workflow.png'),
            animations: 'disabled',
        })
    await page.keyboard.press('Control+a')
    await page.keyboard.press('Delete')
    await expect(button(page, '从搜索添加资源')).toBeVisible()
    await page.keyboard.press('Control+z')
    await expect(canvas.getByText('客户中心')).toBeVisible()
})
test('工作流搜索与孤立点、画面保存演示及权限收窄后恢复', async ({ page }) => {
    const canvas = await workflow(page)
    await button(page, '添加资源').click()
    const input = page.getByRole('textbox', { name: '搜索资源' })
    await input.fill('邮箱')
    await expect(button(page, '添加 客户')).toBeVisible()
    await input.fill('销售')
    await input.press('Control+a')
    await expect(canvas.getByText('销售系统')).toHaveCount(0)
    await button(page, '添加 销售系统').click()
    await expect(canvas.getByText('销售系统')).toBeVisible()
    await button(page, '保存图').click()
    await expect(
        page.locator('.ont-frames').getByText('画面 (1)')
    ).toBeVisible()
    await page.keyboard.press('g')
    await page.keyboard.press('Control+s')
    await button(page, '演示').click()
    await page.keyboard.press('Period')
    await expect(page.getByText('2 / 2 · 画面 (2)')).toBeVisible()
    await button(page, '退出演示').click()
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ nodes, viewerKey: 'viewer-b', truncated: false }))
    )
    await page.reload()
    await button(page, '演示画面').click()
    await expect(page.getByText('还未保存画面')).toBeVisible()
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(
            ok({ nodes: [nodes[4]], viewerKey: 'viewer-a', truncated: false })
        )
    )
    await page.reload()
    await button(page, '演示画面').click()
    await page.getByRole('button', { name: '部分资源不可见' }).first().click()
    await expect(canvas.getByText('销售系统')).toHaveCount(0)
    await expect(canvas.getByText('客户', { exact: true })).toBeVisible()
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(ok({ nodes, truncated: false }))
    )
    await page.reload()
    await expect(canvas.getByText('客户', { exact: true })).toBeVisible()
    await expect(button(page, '保存图')).toBeDisabled()
    await expect(button(page, '演示画面')).toBeDisabled()
})

test('工作流深色、窄屏与跨应用按版本定位', async ({ page }) => {
    await page.emulateMedia({ colorScheme: 'dark' })
    const canvas = await workflow(page)
    await expectFlowAttribution(canvas)
    await expect(page.locator('html')).toHaveClass(/dark/)
    await expect(
        page.getByRole('link', { name: '在数据血缘中打开' })
    ).toHaveAttribute('href', '/lineage?kind=OBJECT&id=person')
    await button(page, '全屏').click()
    await canvas.getByText('客户数据', { exact: true }).click()
    await expect(
        page.getByRole('link', { name: /在新标签页打开/ })
    ).toHaveAttribute('href', '/dataset/definitions?datasetId=data')
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('workflow-dark.png'),
            animations: 'disabled',
        })
    await page.setViewportSize({ width: 420, height: 830 })
    await expect(button(page, '隐藏侧栏')).toHaveCount(0)
    await button(page, '适应画布').click()
    await expect(canvas.getByText('客户数据', { exact: true })).toBeInViewport()
    if (process.env.ONTOAXIS_LINEAGE_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('workflow-compact.png'),
            animations: 'disabled',
        })
    await button(page, '所选资源').click()
    await expect(page.getByRole('heading', { name: '客户数据' })).toBeVisible()
})

test('用量图例仅按需加载，错误可重试且区分未知和部分上报', async ({ page }) => {
    await workspace(page, true)
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(ok(['lineage:graph:read', 'aip:observability:read']))
    )
    const edges = [ref('AI_LOGIC', 'l', '模型'), ref('AGENT', 'a', '调用')]
    const resources = [
        resource('AI_LOGIC', 'l', '订单预测'),
        resource('AGENT', 'a', '订单助手'),
        resource('OBJECT', 'o', '工单', edges),
    ]
    await page.route('**/api/lineage/graph', (r) =>
        r.fulfill(
            ok({ nodes: resources, viewerKey: 'visible', truncated: false })
        )
    )
    let calls = 0
    await page.route(
        '**/api/aip/observability/executions?*includeResources=true',
        (r) => {
            calls++
            return calls === 1
                ? r.fulfill({ status: 503 })
                : r.fulfill(
                      ok({
                          resources: [
                              {
                                  kind: 'AI_LOGIC',
                                  resourceId: 'l',
                                  calls: 24,
                                  tokens: 1500,
                                  reported: 11,
                              },
                          ],
                      })
                  )
        }
    )
    await page.setViewportSize({ width: 1500, height: 850 })
    await page.goto('/workflow-lineage')
    const canvas = page.locator('.ont-canvas')
    await expect(canvas.getByText('订单预测')).toBeVisible()
    expect(calls).toBe(0)
    const mode = page.getByRole('combobox', { name: '节点着色' })
    await mode.press('ArrowDown')
    await page.getByRole('option', { name: '模型请求' }).click()
    await button(page, '重试').click()
    await expect(canvas.getByText('24 次')).toBeVisible()
    await expect(canvas.getByText('未知')).toHaveCount(1)
    await mode.press('ArrowDown')
    await page.getByRole('option', { name: 'Token 用量' }).click()
    await expect(canvas.getByText('1,500（部分）')).toBeVisible()
    await button(page, '保存图').click()
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(ok(['lineage:graph:read']))
    )
    await page.reload()
    await button(page, '演示画面').click()
    await button(page, '画面 (1)').click()
    await mode.press('ArrowDown')
    await expect(page.getByRole('option', { name: 'Token 用量' })).toHaveCount(
        0
    )
    expect(calls).toBe(3)
})
