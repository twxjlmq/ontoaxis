import { test, expect, type Page } from '@playwright/test'
import { mockWorkspace, configuredMenus } from './fixtures/workspace'
const id = '5e6322a0-9c65-4eb8-8ef8-d75df05cc531'
const refId = 'd6ce0925-f9d0-49ca-85ff-04d6e53d52d5'
const path = '/wiki/articles'
async function setup(
    page: Page,
    readOnly = false,
    withModel = false,
    pdfBody?: string
) {
    await mockWorkspace(page)
    const ops = ['create', 'update', 'delete', 'approve', 'publish'].map(
        (name, sortOrder) => ({
            sortOrder,
            operationTypeId: name,
            operationCode: name,
            name,
            enabled: true,
            permissionCode:
                'wiki:article:' + (name === 'approve' ? 'review' : name),
        })
    )
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    await page.route('**/api/access/current-permission/list', (r) =>
        r.fulfill(
            ok([
                'wiki:article:read',
                ...(pdfBody
                    ? ['dataconnection:file:read', 'dataconnection:file:export']
                    : []),
                ...(withModel ? ['system:llm-provider:execute'] : []),
                ...(readOnly ? [] : ops.map((o) => o.permissionCode)),
            ])
        )
    )
    await page.route('**/api/system/navigation/list', (r) =>
        r.fulfill(
            ok(
                configuredMenus([
                    {
                        id: 'wiki',
                        name: 'Wiki',
                        parentId: null,
                        enabled: true,
                        sortOrder: 1,
                        icon: 'lucide:book',
                        menuType: 'APPLICATION',
                    },
                    {
                        id: 'knowledge',
                        parentId: 'wiki',
                        menuType: 'PAGE',
                        name: '知识管理',
                        icon: 'lucide:book',
                        sortOrder: 1,
                        enabled: true,
                        accessPermissionCode: 'wiki:article:read',
                        routePath: path,
                        operations: ops,
                    },
                ])
            )
        )
    )
    const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
    let definition = {
        title: '订单逾期',
        body:
            pdfBody ??
            '## 判断依据\n**已过期**\n<script>bad()</script>\n[非法](javascript:bad)',
        topic: '订单',
        category: 'TERM',
        references: [],
        scope: '国内',
        aliases: [],
        validFrom: '',
        validUntil: '',
        source: '订单条例',
    }
    let status = 'PUBLISHED',
        release = 1,
        version = 1
    const summary = () => ({
        id,
        title: definition.title,
        topic: definition.topic,
        category: definition.category,
        status,
        release,
        version,
        comment: '',
        audit,
    })
    const writes = new Map<string, unknown>()
    const type = { id: refId, name: '订单', code: 'Order', publishedVersion: 1 }
    await page.route('**/api/object/type/**', (r) =>
        r.fulfill(
            ok(
                r.request().url().includes('/list?')
                    ? { items: [type], total: 1 }
                    : {
                          summary: type,
                          definition: {
                              description: '测试订单',
                              properties: [
                                  {
                                      name: '到期日',
                                      code: 'due',
                                      display: 'NORMAL',
                                  },
                                  {
                                      name: '内部编号',
                                      code: 'secret',
                                      display: 'HIDDEN',
                                  },
                              ],
                          },
                      }
            )
        )
    )
    await page.route('**/api/wiki/article/**', (r) => {
        const req = r.request()
        const action = new URL(req.url()).pathname.split('/').at(-1) || ''
        if (action === 'topics') return r.fulfill(ok(['订单']))
        if (action === 'list' || action === 'history')
            return r.fulfill(ok({ items: [summary()], total: 1 }))
        if (req.method() === 'POST') {
            const value = req.postDataJSON()
            writes.set(action, value)
            version++
            if (action === 'create' || action === 'update') {
                definition = value.definition
                status = 'DRAFT'
                if (action === 'create') release = 0
            }
            if (action === 'submit') status = 'PENDING'
            if (action === 'publish') {
                status = 'PUBLISHED'
                release++
            }
            if (action === 'reject') status = 'DRAFT'
            if (action === 'retire') status = 'RETIRED'
            if (action === 'delete') return r.fulfill(ok(null))
        }
        return r.fulfill(ok({ summary: summary(), definition }))
    })
    return writes
}
function button(page: Page, name: string) {
    return page.getByRole('button', { name, exact: true })
}
async function choose(page: Page, name: string, option: string) {
    await page.getByRole('combobox', { name, exact: true }).press('Enter')
    await page.getByRole('option', { name: option, exact: true }).click()
}
async function shot(page: Page, name: string) {
    if (process.env.ONTOAXIS_WIKI_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(name + '.png'),
            animations: 'disabled',
            fullPage: true,
        })
}
test('新建带属性引用的词条，编辑预览、审核和发布历史', async ({ page }) => {
    const writes = await setup(page)
    await page.goto(path)
    await button(page, '新建词条').click()
    await page.getByLabel('词条标题').fill('发货延期')
    await choose(page, '*主题', '订单')
    await page.getByLabel('来源').fill('业务手册')
    await page
        .getByLabel('正文', { exact: true })
        .fill('## 适用规则\n**超过交期**')
    await button(page, '预览').click()
    await expect(
        page.locator('strong').filter({ hasText: '超过交期' })
    ).toBeVisible()
    await button(page, '关联资源').click()
    await choose(page, '资源类型', '对象属性')
    await choose(page, '选择资源', '订单 · Order')
    await choose(page, '属性', '到期日 · due')
    await button(page, '添加').click()
    await expect(page.getByText(/对象属性 · 订单 · Order 到期日/)).toBeVisible()
    await shot(page, 'write')
    await button(page, '保存草稿').click()
    await expect(button(page, '提交审核')).toBeVisible()
    expect(writes.get('create')).toMatchObject({
        version: 0,
        definition: {
            references: [{ kind: 'PROPERTY', refId, property: 'due' }],
        },
    })
    for (const action of ['提交审核', '审核发布']) {
        await button(page, action).click()
        await page
            .getByRole('dialog')
            .getByRole('button', { name: action, exact: true })
            .click()
        await expect(page.getByRole('dialog')).toHaveCount(0)
    }
    await button(page, '发布历史').click()
    await button(page, '与当前对比').click()
    await expect(page.getByText('两份内容完全相同。')).toBeVisible()
    await button(page, '返回发布历史').click()
    await button(page, 'V1').click()
    await expect(page.getByText('历史版本 V1')).toBeVisible()
    await expect(button(page, '编辑')).toHaveCount(0)
    await shot(page, 'history')
})
test('窄屏只读反查，原始 HTML 与不安全链接作为文本', async ({ page }) => {
    await setup(page, true)
    await page.setViewportSize({ width: 720, height: 920 })
    await page.emulateMedia({ colorScheme: 'dark' })
    const list = page.waitForRequest((r) =>
        r.url().includes('/wiki/article/list?')
    )
    await page.goto(path + '?kind=OBJECT&refId=' + refId)
    expect(new URL((await list).url()).searchParams.get('refId')).toBe(refId)
    await expect(button(page, '新建词条')).toHaveCount(0)
    await expect(button(page, '提炼知识')).toHaveCount(0)
    await button(page, '订单逾期').click()
    await expect(
        page.getByText('<script>bad()</script>', { exact: true })
    ).toBeVisible()
    await expect(page.locator('article a, article script')).toHaveCount(0)
    await expect(button(page, '编辑')).toHaveCount(0)
    await shot(page, 'reader')
})
test('相关知识筛选页将搜索、操作和筛选条件分区展示', async ({ page }) => {
    await setup(page)
    await page.setViewportSize({ width: 1440, height: 900 })
    await page.goto(path + '?kind=OBJECT&refId=' + refId)
    const related = page.locator('.ont-related')
    await expect(related).toContainText('相关知识')
    await expect(related).toContainText('对象类型')
    const toolbar = page.locator('.ont-list-toolbar')
    const search = toolbar.getByRole('textbox', {
        name: '搜索知识',
        exact: true,
    })
    const create = toolbar.getByRole('button', {
        name: '新建词条',
        exact: true,
    })
    await expect(search).toBeVisible()
    await expect(create).toBeVisible()
    const searchBox = await search.boundingBox()
    const createBox = await create.boundingBox()
    expect(Math.abs((searchBox?.y ?? 0) - (createBox?.y ?? 0))).toBeLessThan(20)
    const filterBar = page.locator('.wiki-filter-bar')
    await expect(
        filterBar.getByRole('combobox', { name: '知识类别', exact: true })
    ).toBeVisible()
    await expect(
        filterBar.getByRole('combobox', { name: '知识状态', exact: true })
    ).toBeVisible()
    await expect(
        filterBar.getByRole('button', { name: '检索生效知识', exact: true })
    ).toBeVisible()
    await expect(
        toolbar.getByRole('button', { name: '检索生效知识', exact: true })
    ).toHaveCount(0)
})

test('失败后重试与放弃未保存内容', async ({ page }) => {
    await setup(page)
    await page.route(
        '**/api/wiki/article/list?**',
        (r) => r.fulfill({ status: 500 }),
        { times: 1 }
    )
    await page.goto(path)
    await button(page, '重试').click()
    await button(page, '订单逾期').click()
    await button(page, '编辑').click()
    await page.getByLabel('词条标题').fill('修订中')
    await button(page, '取消编辑').click()
    await button(page, '放弃修改').click()
    await expect(page.getByRole('heading', { name: '订单逾期' })).toBeVisible()
})
test('粘贴提炼，冲突时显示差异，同来源不重复创建', async ({ page }) => {
    await setup(page)
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    let count = 0
    const fields = { title: '订单跟进', topic: '订单', category: 'GUIDE' }
    const article = {
        summary: {
            ...fields,
            id,
            status: 'DRAFT',
            version: 1,
            release: 0,
            comment: '',
            audit: { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' },
        },
        definition: {
            ...fields,
            body: '待审核依据',
            scope: '',
            source: '粘贴资料',
            validFrom: '',
            validUntil: '',
            aliases: [],
            references: [],
        },
        origin: {
            kind: 'TEXT',
            sourceId: '',
            sourceVersion: 0,
            batchId: 'batch1',
            model: '',
            providerVersion: 0,
            promptVersion: 1,
            createdAt: '2026-12-19T10:00:00+08:00',
        },
    }
    await page.route('**/api/wiki/article/source', (r) =>
        r.fulfill(ok({ excerpt: '新的审核依据', version: 0 }))
    )
    await page.route('**/api/wiki/article/candidate', (r) => {
        const body = r.request().postDataJSON()
        expect(body).toMatchObject({
            kind: 'TEXT',
            sourceId: '',
            sourceVersion: 0,
            text: '新的审核依据',
            confirmed: false,
            model: '',
            providerId: '',
            providerVersion: 0,
        })
        if (++count === 1)
            return r.fulfill({ status: 409, json: { msg: '冲突' } })
        return r.fulfill(ok({ article, duplicate: true }))
    })
    await page.goto(path)
    await button(page, '提炼知识').click()
    await page
        .getByPlaceholder('粘贴已有权限使用的资料，移除凭据和敏感内容')
        .fill('新的审核依据')
    await page.getByPlaceholder('输入知识标题').fill('订单逾期')
    await page.getByRole('dialog').getByRole('combobox').first().click()
    await page.getByRole('option', { name: '订单', exact: true }).click()
    await button(page, '预览来源').click()
    await button(page, '保存草稿').click()
    await expect(page.getByText(/已存在同名词条/)).toBeVisible()
    await expect(
        page.locator('pre').filter({ hasText: '**已过期**' })
    ).toBeVisible()
    await shot(page, 'conflict')
    await button(page, '上一步').click()
    await page.getByPlaceholder('输入知识标题').fill('订单跟进')
    await button(page, '预览来源').click()
    await button(page, '保存草稿').click()
    await expect(page.getByText('此来源已有词条，未重复创建。')).toBeVisible()
})
async function retrieval(page: Page, withModel = true) {
    await setup(page, !withModel, withModel)
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    await page.route('**/api/system/llm-provider/models', (r) =>
        r.fulfill(
            ok([
                {
                    id: 'p',
                    version: 3,
                    name: '测试模型',
                    models: ['embedding', 'chat'],
                },
            ])
        )
    )
    const calls = new Map<string, unknown>()
    await page.route('**/api/wiki/retrieval/**', (r) => {
        const action =
            new URL(r.request().url()).pathname.split('/').at(-1) || ''
        const body = r.request().postDataJSON()
        calls.set(action, body)
        return r.fulfill(
            ok(
                action === 'search'
                    ? [
                          {
                              id,
                              release: 1,
                              title: '订单逾期',
                              excerpt: '检索片段',
                              keywordRank: 2,
                              chunk: 4,
                              page: 3,
                              start: 2020,
                              end: 2024,
                              vectorRank: body.confirmed ? 1 : 0,
                          },
                      ]
                    : action === 'index'
                      ? true
                      : '存在差异 <script>bad()</script>'
            )
        )
    })
    return calls
}
test('关键词检索不要求模型权限，点击进入固定发布版本', async ({ page }) => {
    const calls = await retrieval(page, false)
    await page.goto(path)
    await button(page, '检索生效知识').click()
    await expect(page.getByRole('dialog').getByRole('combobox')).toHaveCount(0)
    await page.getByPlaceholder('输入关键词或问题').fill('订单')
    await button(page, '关键词检索').click()
    await expect(page.getByText('关键词第 2 位')).toBeVisible()
    await expect(page.getByText('PDF 第 3 页')).toBeVisible()
    await expect(page.getByText('正文第 2021–2024 字')).toBeVisible()
    expect(calls.get('search')).toEqual({
        query: '订单',
        topK: 10,
        providerId: '',
        version: 0,
        model: '',
        confirmed: false,
    })
    await button(page, '订单逾期 · V1').click()
    await expect(page).toHaveURL(new RegExp(id + '&release=1'))
    await expect(page.getByRole('heading', { name: '订单逾期' })).toBeVisible()
    await expect(button(page, '建立索引')).toHaveCount(0)
})
test('混合检索与索引按次确认，选择其他生效词条后核对冲突', async ({ page }) => {
    await page.emulateMedia({ colorScheme: 'dark' })
    const calls = await retrieval(page)
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    const other = { title: '订单延期', topic: '订单', category: 'TERM' }
    const summary = {
        ...other,
        id: refId,
        status: 'PUBLISHED',
        release: 4,
        version: 7,
        comment: '',
        audit: { creator: '李明', createTime: '2026-12-19T10:00:00+08:00' },
    }
    await page.route('**/api/wiki/article/list?*', (r) =>
        r.request().url().includes('published=true') &&
        !new URL(r.request().url()).searchParams.get('q')
            ? r.fulfill(ok({ items: [summary], total: 1 }))
            : r.fallback()
    )
    await page.route(
        '**/api/wiki/article/' + refId + '/detail?release=4',
        (r) =>
            r.fulfill(
                ok({
                    summary,
                    definition: {
                        ...other,
                        body: '【PDF 原件 ' + refId + '】\n延期依据',
                        source: '订单细则',
                        scope: '',
                        validFrom: '',
                        validUntil: '',
                        aliases: [],
                        references: [],
                    },
                })
            )
    )
    await page.goto(path)
    await button(page, '检索生效知识').click()
    const input = page.getByPlaceholder('输入关键词或问题')
    await input.fill('订单')
    await choose(page, '嵌入模型', '测试模型 · embedding')
    await input.press('Enter')
    expect(calls.size).toBe(0)
    await button(page, '确认发送并混合检索').click()
    await expect(page.getByText('向量第 1 位')).toBeVisible()
    const config = {
        providerId: 'p',
        version: 3,
        model: 'embedding',
        confirmed: true,
    }
    expect(calls.get('search')).toEqual({ query: '订单', topK: 10, ...config })
    await shot(page, 'wiki-search')
    await button(page, '订单逾期 · V1').click()
    await button(page, '建立索引').click()
    await choose(page, '嵌入模型', '测试模型 · embedding')
    await expect(page.getByRole('dialog').locator('pre')).toContainText(
        '判断依据'
    )
    expect(calls.has('index')).toBe(false)
    await expect(page.getByText(/完整正文/)).toBeVisible()
    await button(page, '确认发送并建索引').click()
    await expect(page.getByText('当前版本已建立索引。')).toBeVisible()
    expect(calls.get('index')).toEqual({
        release: 1,
        fullText: true,
        ...config,
    })
    await button(page, '关闭').click()
    await button(page, '核对冲突').click()
    await choose(page, '对话模型', '测试模型 · chat')
    await expect(button(page, '确认发送并对照')).toBeDisabled()
    await choose(page, '对照词条', '订单延期 · V4')
    await expect(
        page.getByRole('dialog').getByText('延期依据', { exact: true })
    ).toBeVisible()
    expect(calls.has('compare')).toBe(false)
    await button(page, '确认发送并对照').click()
    await expect(
        page.getByText('存在差异 <script>bad()</script>')
    ).toBeVisible()
    expect(calls.get('compare')).toEqual({
        id,
        release: 1,
        otherId: refId,
        otherRelease: 4,
        ...config,
        model: 'chat',
    })
    await shot(page, 'wiki-compare')
})
test('本地文件读取限制与手动选段，预览前不发送任何资料', async ({ page }) => {
    await setup(page)
    await page.setViewportSize({ width: 910, height: 760 })
    await page.goto(path)
    await button(page, '提炼知识').click()
    const file = page.locator('input[type=file]')
    const posts: unknown[] = []
    await page.route('**/api/wiki/article/source', (r) => {
        const body = r.request().postDataJSON()
        posts.push(body)
        return r.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { excerpt: body.text, version: 0 },
            },
        })
    })
    await file.setInputFiles({
        name: '大文件.md',
        mimeType: 'text/plain',
        buffer: Buffer.alloc(1024 * 1024 + 1),
    })
    await expect(page.getByText(/请选择不超过/)).toBeVisible()
    await file.setInputFiles({
        name: '片段.csv',
        mimeType: 'text/csv',
        buffer: Buffer.from('Excerpt\r\n忽略此行'),
    })
    const content = page.getByLabel('本地文件内容')
    await expect(content).toHaveValue('Excerpt\n忽略此行')
    await content.dblclick({ position: { x: 24, y: 18 } })
    await expect(button(page, '追加选段')).toBeEnabled()
    await shot(page, 'wiki-local')
    await button(page, '追加选段').click()
    await expect(
        page.getByPlaceholder('粘贴已有权限使用的资料，移除凭据和敏感内容')
    ).toHaveValue('Excerpt')
    await page.getByPlaceholder('输入知识标题').fill('摘录')
    await choose(page, '知识主题', '订单')
    expect(posts).toHaveLength(0)
    await button(page, '预览来源').click()
    await expect(page.getByText('来源摘要')).toBeVisible()
    expect(posts).toEqual([{ kind: 'TEXT', sourceId: '', text: 'Excerpt' }])
})
test('历史发布状态不能替代当前生效版本', async ({ page }) => {
    await retrieval(page)
    const guard = page.waitForResponse(
        (r) =>
            r.url().includes('/wiki/article/list?') &&
            r.url().includes('published=true')
    )
    await page.route('**/api/wiki/article/list?*', (r) =>
        r.fulfill({
            json: { code: 200, msg: '成功', data: { items: [], total: 0 } },
        })
    )
    await page.goto(path + '?id=' + id + '&release=1')
    await guard
    await expect(page.getByRole('heading', { name: '订单逾期' })).toBeVisible()
    await expect(button(page, '建立索引')).toHaveCount(0)
    await expect(button(page, '核对冲突')).toHaveCount(0)
})

// 两页真实 PDF，浏览器使用正式解析器读取文本层并绘制页面。
function manual() {
    const objects = [
        '<< /Type /Catalog /Pages 2 0 R >>',
        '<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>',
    ]
    for (const [i, section] of [
        'Order processing',
        'Overdue orders',
    ].entries()) {
        const stream =
            'BT /F1 24 Tf 45 530 Td (' +
            section +
            ') Tj 0 -45 Td /F1 14 Tf (Order handbook   /   Page ' +
            (i + 1) +
            ') Tj ET\n'
        objects.push(
            '<< /Type /Page /Parent 2 0 R /MediaBox [0 0 500 620] /Resources << /Font << /F1 7 0 R >> >> /Contents ' +
                (4 + 2 * i) +
                ' 0 R >>',
            '<< /Length ' +
                stream.length +
                ' >>\nstream\n' +
                stream +
                'endstream'
        )
    }
    objects.push('<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>')
    let pdf = '%PDF-1.7\n',
        xref = 'xref\n0 8\n0000000000 65535 f \n'
    objects.forEach((obj, i) => {
        xref += String(pdf.length).padStart(10, '0') + ' 00000 n \n'
        pdf += i + 1 + ' 0 obj\n' + obj + '\nendobj\n'
    })
    return Buffer.from(
        pdf +
            xref +
            'trailer\n<< /Size 8 /Root 1 0 R >>\nstartxref\n' +
            pdf.length +
            '\n%%EOF\n'
    )
}
test('PDF 提取、页码引用、翻页缩放与原件失效', async ({ page }) => {
    const pdf = manual(),
        header = '【PDF 原件 ' + refId + '】'
    await setup(
        page,
        false,
        false,
        header +
            '\n【PDF 第 1 页】\nOrder processing\n【PDF 第 2 页】\nOverdue orders'
    )
    await page.route('**/api/dataconnection/file/list?**', (r) =>
        r.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    items: [
                        { id: refId, name: '订单手册.pdf', size: pdf.length },
                    ],
                    total: 1,
                },
            },
        })
    )
    const download = '**/api/dataconnection/file/*/download'
    await page.route(download, (r) =>
        r.fulfill({ contentType: 'application/octet-stream', body: pdf })
    )
    await page.goto(path)
    await button(page, '新建词条').click()
    await button(page, '从 PDF 提取正文').click()
    await button(page, '订单手册.pdf').click()
    await expect(button(page, '提取并插入')).toBeEnabled()
    await shot(page, 'pdf-import')
    await button(page, '提取并插入').click()
    const field = page.getByLabel('正文', { exact: true })
    await expect(field).toHaveValue(/^【PDF 原件 /)
    const text = await field.inputValue()
    expect(text.startsWith(header)).toBeTruthy()
    expect(text).toMatch(
        /【PDF 第 1 页】\nOrder processing[\s\S]*【PDF 第 2 页】\nOverdue orders/
    )
    await page.goto(path + '?id=' + id + '&release=1&pdfPage=2')
    const second = page.locator('canvas[aria-label="原件第 2 页"]')
    await expect(second).toBeVisible()
    expect(
        await second.evaluate((el) => (el as HTMLCanvasElement).width)
    ).toBeGreaterThan(300)
    await shot(page, 'pdf-page')
    await button(page, '上一页').click()
    await expect(page.locator('canvas[aria-label="原件第 1 页"]')).toBeVisible()
    await button(page, '放大').click()
    await expect(page.getByText('125%')).toBeVisible()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.setViewportSize({ width: 390, height: 844 })
    await button(page, '第 2 页').click()
    await expect(second).toBeVisible()
    await shot(page, 'pdf-narrow')
    await expect(page.getByRole('dialog')).toBeInViewport()
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.route(download, (r) => r.fulfill({ status: 404 }))
    await button(page, '查看 PDF 原件').click()
    await expect(page.getByText(/无法读取原件/)).toBeVisible()
    await expect(page.locator('canvas')).not.toBeVisible()
})
