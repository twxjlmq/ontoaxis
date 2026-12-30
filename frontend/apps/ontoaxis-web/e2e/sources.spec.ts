import { expect, test } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
const now = '2026-12-17T00:00:00Z'
const connection = {
    connector: 'postgresql',
    host: 'postgresql',
    port: 5432,
    database: 'erp',
    username: 'reader',
    password: ' sample&+密码 ',
}
const types = [
    {
        connector: 'postgresql',
        name: 'PostgreSQL',
        category: '关系数据库',
        defaultPort: 5432,
        parameters: [
            {
                key: 'statement_timeout',
                title: '语句超时（毫秒）',
                example: '30000',
                choices: [],
            },
            {
                key: 'ApplicationName',
                title: '应用名称',
                example: 'OntoAxis',
                choices: [],
            },
            {
                key: 'tcpKeepAlive',
                title: 'TCP 保活',
                example: 'true',
                choices: ['true', 'false'],
            },
        ],
        databaseLabel: '数据库名',
    },
    {
        connector: 'mysql',
        name: 'MySQL',
        category: '关系数据库',
        defaultPort: 3306,
        parameters: [
            {
                key: 'characterEncoding',
                title: '字符编码',
                example: 'UTF-8',
                choices: [],
            },
            {
                key: 'connectionTimeZone',
                title: '连接时区',
                example: 'Asia/Shanghai',
                choices: [],
            },
        ],
        databaseLabel: '数据库名',
    },
    {
        connector: 'oracle',
        name: 'Oracle',
        category: '关系数据库',
        defaultPort: 1521,
        parameters: [],
        databaseLabel: '服务名',
    },
    {
        connector: 'sqlserver',
        name: 'SQL Server',
        category: '关系数据库',
        defaultPort: 1433,
        parameters: [],
        databaseLabel: '数据库名',
    },
    {
        connector: 'clickhouse',
        name: 'ClickHouse',
        category: '分析数据库',
        defaultPort: 8123,
        parameters: [],
        databaseLabel: '数据库名',
    },
    ...[
        { connector: 'document', name: '本地文档', category: '文档' },
        { connector: 'online-document', name: '在线文档', category: '文档' },
        { connector: 'rest-api', name: 'REST API', category: '接口' },
    ].map((type) => ({
        ...type,
        defaultPort: 0,
        databaseLabel: '',
        parameters: [],
    })),
]
const initial = {
    documentId: '',
    authType: 'NONE',
    parameters: {},
    name: '订单库',
    catalog: 'oa_src_test',
    dynamic: true,
    connector: 'postgresql',
    address: 'postgresql:5432/erp',
    purpose: '核对订单',
    id: 'source',
    version: 0,
    owner: '张三',
    enabled: true,
    audit: {
        creator: '资源创建者',
        createTime: now,
        updater: '资源修改者',
        updateTime: now,
    },
}
test('登记、测试连接、浏览库表字段、编辑和启停数据源', async ({ page }) => {
    await configurationWorkspace(page)
    const configured = {
        ...connection,
        parameters: { ApplicationName: 'OntoAxis', preferQueryMode: 'simple' },
    }
    let row = { ...initial, parameters: configured.parameters },
        created = false
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const url = new URL(req.url())
        let data: unknown
        const path = url.pathname
        if (path.endsWith('/list'))
            data = { items: created ? [row] : [], total: created ? 1 : 0 }
        else if (path.endsWith('/types')) data = types
        else if (path.endsWith('/source/username')) {
            expect(req.method()).toBe('GET')
            expect(url.searchParams.get('version')).toBe(String(row.version))
            expect(url.searchParams.get('connector')).toBe('postgresql')
            data = connection.username
        } else if (path.endsWith('/test')) {
            expect(req.postDataJSON()).toEqual(configured)
            data = 2
        } else if (path.endsWith('/create')) {
            expect(req.postDataJSON()).toEqual({
                name: row.name,
                connection: configured,
                purpose: row.purpose,
            })
            created = true
            data = row
        } else if (path.endsWith('/check')) data = 1
        else if (path.endsWith('/metadata')) {
            const params = url.searchParams
            if (params.get('table')) {
                expect(params.get('table')).toBe('orders')
                expect(params.get('schema')).toBe('public')
                data = [{ name: 'order_id', type: 'bigint' }]
            } else if (params.get('schema'))
                data = [{ name: 'orders', type: '' }]
            else data = [{ name: 'public', type: '' }]
        } else if (path.endsWith('/update')) {
            expect(req.postDataJSON()).toEqual({
                name: '采购单',
                purpose: row.purpose,
                version: 0,
            })
            row = { ...row, name: '采购单', version: 1 }
            data = row
        } else if (path.endsWith('/switch')) {
            expect(req.postDataJSON()).toEqual({
                enabled: !row.enabled,
                version: row.version,
            })
            row = { ...row, enabled: !row.enabled, version: row.version + 1 }
            data = row
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    const dialog = page.getByRole('dialog')
    await page.getByRole('button', { name: '新增数据源' }).click()
    await expect(dialog.getByRole('button', { name: /Oracle/ })).toBeEnabled()
    await expect(dialog.getByRole('button', { name: '保存' })).toHaveCount(0)
    const filter = dialog.getByRole('textbox', { name: '搜索数据源类型' })
    await filter.fill('none')
    await expect(dialog.getByText('未找到匹配的数据源类型')).toBeVisible()
    await filter.fill('postgre')
    await expect(dialog.getByRole('button', { name: /MySQL/ })).toHaveCount(0)
    await dialog.getByRole('button', { name: /PostgreSQL/ }).click()
    await expect(
        dialog.getByRole('button', { name: '测试连接' })
    ).toBeDisabled()
    await dialog.getByPlaceholder('如采购订单库').fill(row.name)
    await expect(dialog.getByRole('spinbutton')).toHaveValue('5432')
    await dialog.getByPlaceholder('主机名或 IPv4 地址').fill(connection.host)
    await dialog.getByPlaceholder('请输入数据库名').fill(connection.database)
    await dialog.getByPlaceholder('请输入账号').fill(connection.username)
    await dialog.getByPlaceholder('请输入密码').fill(connection.password)
    const label = await dialog
        .getByText('连接参数', { exact: true })
        .boundingBox()
    const picker = await dialog
        .getByRole('combobox', { name: '添加连接参数' })
        .boundingBox()
    expect(label!.y + label!.height).toBeLessThanOrEqual(picker!.y)
    await dialog.getByRole('combobox', { name: '添加连接参数' }).click()
    await page.getByRole('option', { name: /应用名称/ }).click()
    await dialog
        .getByLabel('ApplicationName 参数值')
        .fill(configured.parameters.ApplicationName)
    await dialog.getByRole('button', { name: '自定义参数' }).click()
    await dialog.getByLabel('参数名 2').fill('preferQueryMode')
    await dialog.getByLabel('preferQueryMode 参数值').fill('simple')
    await expect(dialog.getByPlaceholder('请输入密码')).toHaveAttribute(
        'type',
        'password'
    )
    await dialog.getByRole('button', { name: '测试连接' }).click()
    await expect(dialog.getByText(/连接成功，可访问 2/)).toBeVisible()
    await dialog.getByPlaceholder('说明业务用途').fill(row.purpose)
    await dialog.getByRole('button', { name: '保存' }).click()
    await page.getByRole('button', { name: '测试连接' }).click()
    await expect(page.getByText(/连接成功/)).toBeVisible()
    await page.getByRole('button', { name: '浏览库表' }).click()
    await expect(dialog.getByRole('combobox').first()).toBeEnabled()
    await dialog.getByRole('combobox').first().press('Enter')
    await page.getByRole('option', { name: 'public' }).click()
    await expect(dialog.getByRole('combobox', { name: '数据表' })).toBeEnabled()
    await dialog.getByRole('combobox', { name: '数据表' }).press('Enter')
    await page.getByRole('option', { name: 'orders' }).click()
    await expect(dialog.getByRole('cell', { name: 'order_id' })).toBeVisible()
    await expect(dialog.getByRole('cell', { name: 'bigint' })).toBeVisible()
    await dialog.getByPlaceholder('输入字段名或类型').fill('missing')
    await dialog.getByRole('button', { name: '搜索', exact: true }).click()
    await expect(dialog.getByText('没有匹配的字段')).toBeVisible()
    await dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.getByRole('button', { name: '编辑' }).click()
    await expect(dialog.getByPlaceholder('留空保持不变')).toHaveValue('')
    await expect(dialog.getByPlaceholder('请输入账号')).toHaveValue(
        connection.username
    )
    await expect(dialog.getByPlaceholder('主机名或 IPv4 地址')).toHaveValue(
        'postgresql'
    )
    await expect(dialog.getByPlaceholder('请输入数据库名')).toHaveValue('erp')
    await expect(dialog.getByLabel('ApplicationName 参数值')).toHaveValue(
        configured.parameters.ApplicationName
    )
    await expect(dialog.getByLabel('preferQueryMode 参数值')).toHaveValue(
        'simple'
    )
    await dialog.getByPlaceholder('如采购订单库').fill('采购单')
    await dialog.getByRole('button', { name: '保存' }).click()
    await expect(page.getByText('采购单', { exact: true })).toBeVisible()
    for (const name of ['停用', '启用']) {
        await page.getByRole('button', { name, exact: true }).click()
        await dialog.getByRole('button', { name: '确定' }).click()
        const browse = page.getByRole('button', { name: '浏览库表' })
        if (name === '停用') await expect(browse).toBeDisabled()
        else await expect(browse).toBeEnabled()
    }
})
test('全屏数据源详情可拉取、查看、同步和删除原始表', async ({ page }) => {
    await configurationWorkspace(page)
    await page.setViewportSize({ width: 1340, height: 860 })
    const row = {
        ...initial,
        parameters: { ApplicationName: 'OntoAxis', statement_timeout: '30000' },
    }
    const item = {
        id: 'raw-1',
        schemaName: 'public',
        tableName: 'orders',
        fieldCount: 8,
        fingerprint: 'a'.repeat(64),
        syncedAt: now,
        version: 0,
    }
    const column = { name: 'order_id', type: 'bigint' }
    let saved = false
    let fail = true
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const { pathname, searchParams } = new URL(req.url())
        let data: unknown
        if (pathname.endsWith('/types')) data = types
        else if (pathname.endsWith('/detail')) data = row
        else if (pathname.endsWith('/check')) data = 1
        else if (pathname.endsWith('/username')) data = 'reader'
        else if (pathname.endsWith('/update')) {
            expect(req.postDataJSON()).toEqual({
                name: row.name,
                purpose: '核对日常订单',
                version: 0,
            })
            data = { ...row, purpose: '核对日常订单', version: 1 }
        } else if (pathname.endsWith('/history')) {
            const kind = searchParams.get('category')
            const action =
                kind === 'HEALTH'
                    ? '测试连接'
                    : kind === 'TABLE'
                      ? '拉取原始表'
                      : '创建数据源'
            data = {
                items: [
                    {
                        id: 'log',
                        actor: '张三',
                        action,
                        success: true,
                        detail:
                            kind === 'HEALTH'
                                ? '可访问 1 个库或模式'
                                : kind === 'TABLE'
                                  ? 'public.orders · 8 个字段'
                                  : '登记数据库连接',
                        sourceVersion: 0,
                        elapsedMs: 47,
                        occurredAt: now,
                    },
                ],
                total: 1,
            }
        } else if (pathname.endsWith('/raw-tables/names'))
            data = saved ? ['orders'] : []
        else if (pathname.endsWith('/sample')) {
            expect(searchParams.get('schema')).toBe('public')
            expect(searchParams.get('table')).toBe('orders')
            data = {
                columns: ['order_id'],
                rows: [['OA-41028']],
                nullCounts: [0],
                keyCandidates: [],
            }
        } else if (pathname.endsWith('/raw-tables/list')) {
            const visible = saved && !searchParams.get('query')
            data = { items: visible ? [item] : [], total: visible ? 1 : 0 }
        } else if (pathname.endsWith('/list')) data = { items: [row], total: 1 }
        else if (pathname.endsWith('/metadata')) {
            const selected = searchParams.get('table')
            if (selected === 'orders') {
                data = [
                    column,
                    { name: 'customer_id', type: 'bigint' },
                    { name: 'order_number', type: 'varchar(48)' },
                    { name: 'status', type: 'varchar(24)' },
                    { name: 'total_amount', type: 'decimal(12,2)' },
                    { name: 'currency', type: 'varchar(3)' },
                    { name: 'created_at', type: 'timestamp(6)' },
                    { name: 'updated_at', type: 'timestamp(6)' },
                ]
            } else if (selected)
                data = [{ name: 'customer_id', type: 'bigint' }]
            else
                data = (
                    searchParams.get('schema')
                        ? [
                              'customers',
                              'order_items',
                              'orders',
                              'payments',
                              'products',
                              'shipments',
                          ]
                        : ['analytics', 'public', 'reports']
                ).map((name) => ({ name, type: '' }))
        } else if (pathname.endsWith('/raw-tables/pull')) {
            expect(req.postDataJSON()).toEqual({
                schemaName: 'public',
                tableName: 'orders',
                sourceVersion: 0,
                ...(saved ? { id: item.id, version: 0 } : {}),
            })
            if (saved && fail) {
                fail = false
                return route.fulfill({
                    status: 503,
                    json: { code: 503, msg: 'offline' },
                })
            }
            if (saved) {
                item.fieldCount = 2
                item.fingerprint = 'b'.repeat(64)
                item.version++
            }
            saved = true
            data = item
        } else if (pathname.endsWith('/raw-tables/raw-1/fields')) {
            data = [{ name: 'saved_order_id', type: 'bigint' }]
        } else if (pathname.endsWith('/raw-tables/raw-1/delete')) {
            expect(req.method()).toBe('POST')
            expect(req.postDataJSON()).toEqual({ version: 1 })
            saved = false
            return route.fulfill({ json: { code: 200, msg: '成功' } })
        } else throw new Error(pathname)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: row.name, exact: true }).click()
    const detail = page.locator('.ont-source-detail')
    await expect(detail.getByText('核对订单')).toBeVisible()
    const tab = (name: string) => detail.getByRole('tab', { name, exact: true })
    await expect(detail.getByRole('tab')).toHaveText([
        '概述',
        '连接参数',
        '已添加的表',
        '探索来源',
        '日志',
    ])
    await expect
        .poll(() => detail.evaluate((el) => el.getBoundingClientRect().width))
        .toBe(1340)
    await expect(detail.getByText('资源创建者')).toBeVisible()
    await expect(detail.getByText('资源修改者')).toBeVisible()
    const left = await detail.getByText('连接摘要').boundingBox()
    const right = await detail.getByText('基础信息').boundingBox()
    if (!left || !right) throw new Error('未找到详情区')
    expect(left.x).toBeLessThan(right.x)
    await expect(detail.getByText('正常', { exact: true })).toBeVisible()
    await detail.getByRole('button', { name: '测试连接' }).click()
    await expect(detail.getByText(/连接成功/)).toBeVisible()
    await tab('连接参数').click()
    await expect(detail.getByText('statement_timeout')).toBeVisible()
    await expect(detail.getByText('5432', { exact: true })).toBeVisible()
    await detail.getByRole('button', { name: '编辑连接参数' }).click()
    const editor = page
        .getByRole('dialog')
        .filter({ has: page.getByPlaceholder('如采购订单库') })
    await expect(
        editor.getByRole('textbox', { name: '数据库账号' })
    ).toHaveValue('reader')
    await editor.getByRole('button', { name: '取消' }).click()
    await tab('已添加的表').click()
    await expect(detail.getByText('尚未拉取原始表')).toBeVisible()
    await tab('探索来源').click()
    const explore = detail.locator('.source-explorer')
    await explore.getByRole('button', { name: 'public' }).click()
    await explore.getByRole('button', { name: 'orders' }).click()
    await expect(explore.getByText('order_id')).toBeVisible()
    await explore.getByPlaceholder('搜索字段名或类型').fill('missing_field')
    await expect(explore.getByText('无匹配字段')).toBeVisible()
    await explore.getByPlaceholder('搜索字段名或类型').clear()
    await expect(explore.getByText('order_id')).toBeVisible()
    await explore.getByText('数据预览').click()
    await expect(explore.getByText('OA-41028')).toBeVisible()
    await expect(
        explore
            .getByRole('columnheader', { name: /order_id/ })
            .locator('.ont-field-type-icon[title="bigint"]')
    ).toBeVisible()
    await explore.getByRole('button', { name: 'customers' }).click()
    await expect(explore.getByText('OA-41028')).toHaveCount(0)
    await expect(explore.getByText('customer_id')).toBeVisible()
    await explore.getByRole('button', { name: 'orders' }).click()
    await expect(explore.getByText('order_id')).toBeVisible()
    await explore.getByRole('button', { name: '添加到原始表' }).click()
    await expect(
        explore.getByRole('button', { name: '已添加到原始表' })
    ).toBeDisabled()
    await tab('日志').click()
    await expect(
        detail.getByRole('cell', { name: '登记数据库连接' })
    ).toBeVisible()
    await detail.getByText('健康监控', { exact: true }).click()
    await expect(detail.getByText('47 ms')).toBeVisible()
    await detail.getByText('原始表变更', { exact: true }).click()
    await expect(detail.getByText('public.orders · 8 个字段')).toBeVisible()
    await tab('探索来源').click()
    await explore.getByRole('button', { name: 'public' }).click()
    await explore.getByRole('button', { name: /orders.*已添加/ }).click()
    await expect(
        explore.getByRole('button', { name: '已添加到原始表' })
    ).toBeDisabled()
    await explore.getByRole('button', { name: '查看已添加的表' }).click()
    const browser = page.locator('.ont-source-browser')
    const pull = browser.getByRole('button', { name: '拉取原始表' })
    async function chooseOrders() {
        await expect(pull).toBeDisabled()
        await browser
            .getByRole('combobox', { name: '库 / 模式' })
            .press('Enter')
        await page.getByRole('option', { name: 'public' }).click()
        await browser.getByRole('combobox', { name: '数据表' }).press('Enter')
        await page.getByRole('option', { name: 'orders' }).click()
        await expect(
            browser.getByRole('cell', { name: 'order_id' })
        ).toBeVisible()
    }
    const table = detail.getByRole('button', { name: 'orders', exact: true })
    await expect(table).toBeVisible()
    const search = detail.getByPlaceholder('输入库名或表名')
    await search.fill('missing')
    await search.press('Enter')
    await expect(detail.getByText('没有匹配的原始表')).toBeVisible()
    await search.clear()
    await search.press('Enter')
    const sync = detail.getByRole('button', { name: '同步结构' })
    await sync.click()
    await page.getByRole('button', { name: '确认同步' }).click()
    await expect(detail.getByRole('alert')).toBeVisible()
    await table.click()
    await expect(browser.getByText('saved_order_id')).toBeVisible()
    await browser
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await sync.click()
    await page.getByRole('button', { name: '确认同步' }).click()
    await expect(detail.getByText(/结构已更新，共 2/)).toBeVisible()
    await detail.getByRole('button', { name: '删除', exact: true }).click()
    await expect(page.getByText(/源库中的表和数据将保留/)).toBeVisible()
    await page.getByRole('button', { name: '确认删除' }).click()
    await expect(detail.getByText('尚未拉取原始表')).toBeVisible()
    expect(saved).toBe(false)
    await tab('概述').click()
    await detail.getByRole('button', { name: '编辑', exact: true }).click()
    await detail.getByRole('textbox', { name: '用途' }).fill('核对日常订单')
    await detail.getByRole('button', { name: '保存', exact: true }).click()
    await expect(
        detail.getByText('核对日常订单', { exact: true })
    ).toBeVisible()
    await detail.getByRole('button', { name: '返回列表' }).click()
    await expect(detail).toHaveCount(0)
    await page.getByRole('button', { name: '浏览库表' }).click()
    await chooseOrders()
    await pull.click()
    await expect(table).toBeVisible()
})

test('全屏数据源详情支持窄屏只读和停用来源离线查看', async ({ page }) => {
    await configurationWorkspace(page, true)
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const path = new URL(route.request().url()).pathname
        let data: unknown
        if (path.endsWith('/types')) data = types
        else if (path.endsWith('/detail'))
            data = {
                ...initial,
                enabled: false,
                catalog: 'oa_src_' + 'a'.repeat(32),
            }
        else if (path.endsWith('/history')) data = { items: [], total: 0 }
        else if (path.endsWith('/raw-tables/list'))
            data = {
                items: [
                    {
                        id: 'raw',
                        schemaName: 'public',
                        tableName: 'orders',
                        fieldCount: 1,
                        fingerprint: 'c'.repeat(64),
                        syncedAt: now,
                        version: 0,
                    },
                ],
                total: 1,
            }
        else if (path.endsWith('/list'))
            data = {
                items: [
                    {
                        ...initial,
                        enabled: false,
                        catalog: 'oa_src_' + 'a'.repeat(32),
                    },
                ],
                total: 1,
            }
        else if (path.endsWith('/fields'))
            data = [{ name: 'id', type: 'bigint' }]
        else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: initial.name, exact: true }).click()
    const detail = page.locator('.ont-source-detail')
    await expect(detail.getByRole('button', { name: '编辑' })).toHaveCount(0)
    await detail.getByRole('tab', { name: '已添加的表' }).click()
    await expect(detail.getByText(/数据源已停用/)).toBeVisible()
    await expect(
        detail.getByRole('button', { name: /删除|拉取原始表|同步结构/ })
    ).toHaveCount(0)
    await expect(detail.getByRole('button', { name: '查看结构' })).toBeVisible()
    expect(
        await detail
            .locator('.ont-dialog-content')
            .evaluate((el) => el.scrollWidth <= el.clientWidth)
    ).toBe(true)
    await detail.getByRole('button', { name: '查看结构' }).click()
    await expect(page.getByRole('cell', { name: 'bigint' })).toBeVisible()
})

test('浏览弹窗在切换表和搜索时保持高度，字段列表独立滚动', async ({ page }) => {
    await configurationWorkspace(page, true)
    await page.setViewportSize({ width: 1180, height: 770 })
    await page.emulateMedia({ colorScheme: 'dark' })
    const columns = Array.from({ length: 46 }, (_, index) => ({
        name:
            [
                'id',
                'create_time',
                'creator',
                'creator_id',
                'update_time',
                'updater',
            ][index] ?? 'column_' + index,
        type: index % 3 === 1 ? 'timestamp(6)' : 'varchar(50)',
    }))
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const { pathname, searchParams } = new URL(route.request().url())
        let data: unknown
        if (pathname.endsWith('/types')) data = types
        else if (pathname.endsWith('/list'))
            data = { items: [initial], total: 1 }
        else if (searchParams.get('table') === 't_ai_llm_list') data = columns
        else if (searchParams.get('table')) data = columns.slice(0, 1)
        else if (searchParams.get('schema'))
            data = [
                { name: 't_ai_llm_list', type: '' },
                { name: 'users', type: '' },
            ]
        else data = [{ name: 'starlink', type: '' }]
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: '浏览库表' }).click()
    const dialog = page.getByRole('dialog')
    const schema = dialog.getByRole('combobox', { name: '库 / 模式' })
    const table = dialog.getByRole('combobox', { name: '数据表' })
    const search = dialog.getByPlaceholder('输入字段名或类型')
    const header = dialog.getByRole('columnheader', { name: '字段名' })
    const close = dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
    await expect(
        dialog.getByText('请选择库或模式和数据表，查看字段信息')
    ).toBeVisible()
    await expect(search).toBeDisabled()
    const panel = page.locator('.ont-source-browser')
    const bounds = () =>
        panel.evaluate((el) => {
            const { top, height, bottom } = el.getBoundingClientRect()
            return { top, height, bottom }
        })
    const checkLayout = async (viewportHeight: number) => {
        await expect
            .poll(async () => {
                const { top, bottom } = await bounds()
                return Math.abs(top + bottom - viewportHeight)
            })
            .toBeLessThan(1)
        const { top, height } = await bounds()
        expect(top).toBeGreaterThan(0)
        expect(height).toBeGreaterThan(viewportHeight * 0.8)
        const [first, second, input, heading] = await Promise.all(
            [schema, table, search, header].map((item) => item.boundingBox())
        )
        if (!first || !second || !input || !heading)
            throw new Error('未找到库表选择框、搜索框或字段表头')
        expect(Math.abs(first.y - second.y)).toBeLessThan(1)
        expect(second.x).toBeGreaterThan(first.x + first.width)
        expect(heading.y - input.y - input.height).toBeGreaterThanOrEqual(12)
        await expect(close).toBeInViewport()
        expect(
            await panel.evaluate((el) => el.scrollWidth <= el.clientWidth)
        ).toBe(true)
    }
    await checkLayout(770)
    const original = await bounds()
    await schema.press('Enter')
    await page.getByRole('option', { name: 'starlink' }).click()
    await expect(table).toBeEnabled()
    await expect.poll(bounds).toEqual(original)
    await table.press('Enter')
    await page.getByRole('option', { name: 't_ai_llm_list' }).click()
    await expect(
        dialog.getByRole('cell', { name: 'creator', exact: true })
    ).toBeVisible()
    await expect.poll(bounds).toEqual(original)
    await page.emulateMedia({ colorScheme: 'light' })
    for (const viewport of [
        { width: 390, height: 844 },
        { width: 1024, height: 540 },
        { width: 1180, height: 770 },
    ]) {
        await page.setViewportSize(viewport)
        await checkLayout(viewport.height)
        await expect(dialog.locator('.ont-source-pages')).toBeInViewport()
    }
    await dialog
        .getByRole('cell', { name: 'column_29' })
        .scrollIntoViewIfNeeded()
    await expect(header).toBeInViewport()
    await expect(schema).toBeInViewport()
    await search.fill('not_found')
    await search.press('Enter')
    await expect(dialog.getByText('没有匹配的字段')).toBeVisible()
    await expect.poll(bounds).toEqual(original)
    await table.press('Enter')
    await page.getByRole('option', { name: 'users' }).click()
    await expect(search).toHaveValue('')
    await expect(
        dialog.getByRole('cell', { name: 'id', exact: true })
    ).toBeVisible()
    await expect.poll(bounds).toEqual(original)
    await dialog.getByRole('button', { name: '重新加载' }).click()
    await expect(search).toBeDisabled()
    await expect.poll(bounds).toEqual(original)
})

test('只读用户在窄屏上可重试目录连接且不显示写操作', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await configurationWorkspace(page, true)
    let failed = true
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const path = new URL(route.request().url()).pathname
        if (path.endsWith('/check') && failed) {
            failed = false
            return route.fulfill({
                status: 503,
                json: { code: 503, msg: 'offline' },
            })
        }
        const data = path.endsWith('/list')
            ? { items: [initial], total: 1 }
            : path.endsWith('/types')
              ? types
              : path.endsWith('/check')
                ? 1
                : []
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: '测试连接' }).click()
    await expect(page.getByText(/连接失败/)).toBeVisible()
    await page.getByRole('button', { name: '测试连接' }).click()
    await expect(page.getByText(/连接成功/)).toBeVisible()
    await expect(
        page.getByRole('button', { name: /新增数据源|编辑|停用/ })
    ).toHaveCount(0)
    expect(
        await page.evaluate(
            () => document.documentElement.scrollWidth <= window.innerWidth
        )
    ).toBe(true)
})

test('窄屏切换类型保留公共信息，重试和重新打开不沿用上次连接', async ({
    page,
}) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await configurationWorkspace(page)
    let probes = 0
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const path = new URL(route.request().url()).pathname
        if (path.endsWith('/test')) {
            expect(route.request().postDataJSON()).toEqual({
                connector: 'mysql',
                host: 'mysql',
                port: 3306,
                database: '',
                username: 'reader',
                password: 'sample',
                parameters: {
                    characterEncoding: 'UTF-8',
                    connectionTimeZone: 'Asia/Shanghai',
                },
            })
            if (++probes === 1)
                return route.fulfill({
                    status: 503,
                    json: { code: 503, msg: 'offline' },
                })
        }
        const data = path.endsWith('/types')
            ? types
            : path.endsWith('/list')
              ? { items: [], total: 0 }
              : 0
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    const dialog = page.getByRole('dialog')
    const add = page.getByRole('button', { name: '新增数据源' })
    await add.click()
    const choose = (name: RegExp) =>
        dialog.getByRole('button', { name }).click()
    await choose(/MySQL/)
    await expect(
        dialog.getByPlaceholder('选填，留空显示所有可访问的库')
    ).toHaveValue('')
    await dialog.getByPlaceholder('主机名或 IPv4 地址').fill('mysql')
    await dialog.getByPlaceholder('请输入账号').fill('reader')
    await dialog.getByPlaceholder('请输入密码').fill('sample')
    const name = dialog.getByPlaceholder('如采购订单库')
    await name.fill('销售库')
    await dialog.getByRole('combobox', { name: '添加连接参数' }).click()
    await page.getByRole('option', { name: /字符编码/ }).click()
    await dialog.getByLabel('characterEncoding 参数值').fill('UTF-8')
    await dialog.getByRole('combobox', { name: '添加连接参数' }).click()
    await page.getByRole('option', { name: /连接时区/ }).click()
    await dialog.getByLabel('connectionTimeZone 参数值').fill('Asia/Shanghai')
    expect(
        await dialog.evaluate((el) => el.scrollWidth <= el.clientWidth)
    ).toBe(true)
    await choose(/测试连接/)
    await expect(dialog.getByText(/连接失败/)).toBeVisible()
    await choose(/测试连接/)
    await expect(dialog.getByText(/连接成功，可访问 0/)).toBeVisible()
    await choose(/上一步/)
    await choose(/PostgreSQL/)
    await expect(name).toHaveValue('销售库')
    await expect(dialog.getByLabel('characterEncoding 参数值')).toHaveCount(0)
    await expect(dialog.getByText(/连接成功/)).toHaveCount(0)
    await expect(dialog.getByPlaceholder('请输入密码')).toHaveValue('')
    await expect(dialog.getByPlaceholder('请输入账号')).toHaveValue('')
    await expect(dialog.getByRole('spinbutton')).toHaveValue('5432')
    await expect(
        dialog.getByRole('button', { name: '测试连接' })
    ).toBeDisabled()
    await choose(/取消/)
    await add.click()
    await expect(dialog.getByRole('button', { name: /MySQL/ })).toBeVisible()
    expect(
        await dialog.evaluate(
            (el) =>
                el.scrollWidth <= el.clientWidth &&
                el.getBoundingClientRect().right <= window.innerWidth
        )
    ).toBe(true)
    await choose(/Oracle/)
    await dialog.getByRole('button', { name: '自定义参数' }).click()
    await dialog.getByLabel('参数名 1').fill('oracle.jdbc.defaultRowPrefetch')
    await dialog.getByLabel('oracle.jdbc.defaultRowPrefetch 参数值').fill('50')
    expect(
        await dialog.evaluate((el) => el.scrollWidth <= el.clientWidth)
    ).toBe(true)
    await choose(/上一步/)
    await choose(/MySQL/)
    await expect(dialog.getByPlaceholder('参数名')).toHaveCount(0)
    await expect(name).toHaveValue('')
    await expect(dialog.getByText(/连接成功/)).toHaveCount(0)
})

test('MySQL 可指定、修改及清空浏览的数据库，不必重复填写凭据', async ({
    page,
}) => {
    await configurationWorkspace(page)
    let row = { ...initial, connector: 'mysql', address: 'mysql:3306/sales' }
    let created = false
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const path = new URL(req.url()).pathname
        let data: unknown
        if (path.endsWith('/types')) data = types
        else if (path.endsWith('/list'))
            data = { items: created ? [row] : [], total: created ? 1 : 0 }
        else if (path.endsWith('/source/username')) data = connection.username
        else if (path.endsWith('/create')) {
            expect(req.postDataJSON().connection).toEqual({
                connector: 'mysql',
                host: 'mysql',
                port: 3306,
                database: 'sales',
                username: 'reader',
                password: 'sample',
            })
            created = true
            data = row
        } else if (path.endsWith('/source/test')) {
            expect(req.postDataJSON().database).toBe('missing')
            data = 0
        } else if (path.endsWith('/source/update')) {
            const database = row.version === 0 ? 'erp' : ''
            expect(req.postDataJSON().connection).toEqual({
                connector: 'mysql',
                host: 'mysql',
                port: 3306,
                database,
                username: '',
                password: '',
            })
            row = {
                ...row,
                version: row.version + 1,
                address: database ? 'mysql:3306/' + database : 'mysql:3306',
            }
            data = row
        } else throw new Error('意外的请求 ' + path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    const dialog = page.getByRole('dialog')
    const database = dialog.getByPlaceholder('选填，留空显示所有可访问的库')
    const edit = page.getByRole('button', { name: '编辑', exact: true })
    const save = dialog.getByRole('button', { name: '保存' })
    await page.getByRole('button', { name: '新增数据源' }).click()
    await dialog.getByRole('button', { name: /MySQL/ }).click()
    await dialog.getByPlaceholder('如采购订单库').fill(row.name)
    await dialog.getByPlaceholder('主机名或 IPv4 地址').fill('mysql')
    await dialog.getByPlaceholder('请输入账号').fill('reader')
    await dialog.getByPlaceholder('请输入密码').fill('sample')
    await dialog.getByPlaceholder('说明业务用途').fill(row.purpose)
    await expect(save).toBeEnabled()
    await database.fill('sales')
    await save.click()
    await edit.click()
    await expect(database).toHaveValue('sales')
    await database.fill('missing')
    await dialog.getByRole('button', { name: '测试连接' }).click()
    await expect(dialog.getByText(/未找到指定数据库/)).toBeVisible()
    await database.fill('erp')
    await expect(dialog.getByPlaceholder('请输入账号')).toHaveValue(
        connection.username
    )
    await save.click()
    await expect(dialog).toBeHidden()
    await edit.click()
    await expect(database).toHaveValue('erp')
    await database.clear()
    await save.click()
    await expect(dialog).toBeHidden()
    await edit.click()
    await expect(database).toHaveValue('')
    await dialog.getByPlaceholder('主机名或 IPv4 地址').fill('other-host')
    await expect(save).toBeEnabled()
    await expect(dialog.getByPlaceholder('请输入账号')).toHaveValue(
        connection.username
    )
    await expect(dialog.locator('input[type=password]')).toHaveValue('')
})

test('编辑连接可单独换密或更换地址与账号，失败不覆盖原记录', async ({
    page,
}) => {
    await configurationWorkspace(page)
    let row = { ...initial }
    let fail = true
    let failUsername = true
    const rotated = { ...connection, username: '', password: ' rotated&+ ' }
    const relocated = {
        ...connection,
        host: '10.12.0.8',
        port: 5433,
        database: 'sales',
        username: 'new_user',
        password: 'updated-secret',
    }
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const url = new URL(req.url())
        const path = url.pathname
        let data: unknown
        if (path.endsWith('/types')) data = types
        else if (path.endsWith('/list')) data = { items: [row], total: 1 }
        else if (path.endsWith('/source/username')) {
            expect(url.searchParams.get('version')).toBe(String(row.version))
            if (failUsername) {
                failUsername = false
                return route.fulfill({
                    status: 503,
                    json: { code: 503, msg: 'offline' },
                })
            }
            data = row.version === 2 ? relocated.username : connection.username
        } else if (path.endsWith('/source/test')) {
            expect(url.searchParams.get('version')).toBe('0')
            expect(req.postDataJSON()).toEqual(rotated)
            data = 2
        } else if (path.endsWith('/source/update')) {
            const replacement = row.version === 0 ? rotated : relocated
            expect(req.postDataJSON()).toEqual({
                name: row.name,
                purpose: row.purpose,
                version: row.version,
                connection: replacement,
            })
            if (fail) {
                fail = false
                return route.fulfill({
                    status: 503,
                    json: { code: 503, msg: 'failure' },
                })
            }
            row = {
                ...row,
                version: row.version + 1,
                catalog: 'oa_src_new_' + row.version,
                address:
                    replacement.host +
                    ':' +
                    replacement.port +
                    '/' +
                    replacement.database,
            }
            data = row
        } else throw new Error('意外的编辑请求 ' + path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    const edit = page.getByRole('button', { name: '编辑', exact: true })
    await edit.click()
    const dialog = page.getByRole('dialog')
    const save = dialog.getByRole('button', { name: '保存' })
    const password = dialog.locator('input[type=password]')
    await expect(password).toHaveValue('')
    await expect(dialog.getByText(/读取数据库账号失败/)).toBeVisible()
    await dialog.getByRole('button', { name: '重试' }).click()
    const username = dialog.getByPlaceholder('请输入账号')
    await expect(username).toHaveValue(connection.username)
    await username.fill('different')
    await expect(save).toBeDisabled()
    await expect(
        dialog.getByRole('button', { name: '测试连接' })
    ).toBeDisabled()
    await username.fill(connection.username)
    await expect(save).toBeEnabled()
    await password.fill(rotated.password)
    await dialog.getByRole('button', { name: '测试连接' }).click()
    await expect(dialog.getByText(/连接成功/)).toBeVisible()
    await save.click()
    await expect(dialog.getByText(/连接失败/)).toBeVisible()
    await expect(dialog.getByText(/连接成功/)).toHaveCount(0)
    await save.click()
    await expect(dialog).toHaveCount(0)
    await page.setViewportSize({ width: 390, height: 844 })
    await edit.click()
    await expect(password).toHaveValue('')
    await dialog.getByPlaceholder('主机名或 IPv4 地址').fill(relocated.host)
    await expect(save).toBeEnabled()
    await dialog.getByRole('spinbutton').fill(String(relocated.port))
    await dialog.getByPlaceholder('请输入数据库名').fill(relocated.database)
    await expect(username).toHaveValue(connection.username)
    await expect(save).toBeEnabled()
    await username.fill(relocated.username)
    await expect(save).toBeDisabled()
    await password.fill(relocated.password)
    await save.click()
    await expect(dialog).toHaveCount(0)
    await expect(
        page.getByRole('cell', { name: '10.12.0.8:5433/sales' })
    ).toBeVisible()
    await edit.click()
    await expect(dialog.getByPlaceholder('主机名或 IPv4 地址')).toHaveValue(
        relocated.host
    )
    await expect(dialog.getByRole('spinbutton')).toHaveValue('5433')
    await expect(username).toHaveValue(relocated.username)
    await expect(password).toHaveValue('')
})

test('混合常用和自定义参数，改名和去重、保留凭据、回显及清空', async ({
    page,
}) => {
    await configurationWorkspace(page)
    let row = { ...initial }
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const path = new URL(req.url()).pathname
        let data: unknown
        if (path.endsWith('/types')) data = types
        else if (path.endsWith('/list')) data = { items: [row], total: 1 }
        else if (path.endsWith('/source/username')) data = connection.username
        else if (path.endsWith('/source/test')) {
            expect(req.postDataJSON()).toEqual({
                ...connection,
                username: '',
                password: '',
                parameters: {
                    statement_timeout: '30000',
                    tcpKeepAlive: 'true',
                    preferQueryMode: 'simple',
                },
            })
            data = 1
        } else if (path.endsWith('/source/update')) {
            const parameters =
                row.version === 0
                    ? {
                          statement_timeout: '12000',
                          tcpKeepAlive: 'true',
                          currentSchema: 'public',
                      }
                    : {}
            expect(req.postDataJSON()).toEqual({
                version: row.version,
                name: row.name,
                purpose: row.purpose,
                connection: {
                    ...connection,
                    password: '',
                    username: '',
                    parameters,
                },
            })
            row = { ...row, parameters, version: row.version + 1 }
            data = row
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    const edit = page.getByRole('button', { name: '编辑', exact: true })
    await edit.click()
    const dialog = page.getByRole('dialog')
    const save = dialog.getByRole('button', { name: '保存' })
    const add = dialog.getByRole('combobox', { name: '添加连接参数' })
    await add.click()
    await add.fill('超时')
    await page.getByRole('option', { name: /语句超时/ }).click()
    await expect(save).toBeDisabled()
    const timeoutField = dialog.getByLabel('statement_timeout 参数值')
    await timeoutField.fill('30000')
    await add.click()
    await expect(page.getByRole('option', { name: /语句超时/ })).toHaveCount(0)
    await page.getByRole('option', { name: /保活/ }).click()
    await dialog
        .getByRole('combobox', { name: 'tcpKeepAlive 参数值' })
        .press('Enter')
    await page.getByRole('option', { name: 'true' }).click()
    await dialog.getByRole('button', { name: '自定义参数' }).click()
    await expect(save).toBeDisabled()
    const key = dialog.getByLabel('参数名 3')
    await key.fill('password')
    await expect(dialog.getByText(/专用字段/)).toBeVisible()
    await key.fill('TCPKEEPALIVE')
    await expect(dialog.getByText('参数名不能重复').first()).toBeVisible()
    await key.fill('preferQueryMode')
    await expect(save).toBeDisabled()
    const customValue = dialog.getByLabel('preferQueryMode 参数值')
    await customValue.fill('simple&user=other')
    await expect(dialog.getByText(/分行填写多个参数/)).toBeVisible()
    await expect(save).toBeDisabled()
    await customValue.fill('simple')
    await dialog.getByRole('button', { name: '测试连接' }).click()
    await expect(dialog.getByText(/连接成功/)).toBeVisible()
    await key.fill('currentSchema')
    await expect(dialog.getByText(/连接成功/)).toHaveCount(0)
    await dialog.getByLabel('currentSchema 参数值').fill('public')
    await timeoutField.fill('12000')
    await save.click()
    await expect(dialog).toHaveCount(0)
    await edit.click()
    await expect(timeoutField).toHaveValue('12000')
    await expect(dialog.getByLabel('currentSchema 参数值')).toHaveValue(
        'public'
    )
    await dialog.getByRole('button', { name: '移除 currentSchema' }).click()
    await dialog.getByRole('button', { name: '移除 statement_timeout' }).click()
    await dialog.getByRole('button', { name: '移除 tcpKeepAlive' }).click()
    await save.click()
    await expect(dialog).toHaveCount(0)
    expect(row.version).toBe(2)
})

for (const scenario of [
    { name: '本地文档', connector: 'document', target: 'file-1' },
    {
        name: '在线文档',
        connector: 'online-document',
        target: 'https://docs.example/manual.pdf',
    },
    {
        name: 'REST API',
        connector: 'rest-api',
        target: 'https://api.example/orders',
    },
]) {
    test(
        scenario.name + ' 支持试连、保存、查看和修改来源',
        async ({ page }) => {
            await configurationWorkspace(page)
            const local = scenario.connector === 'document'
            if (local) await page.setViewportSize({ width: 390, height: 844 })
            const file = {
                id: 'file-1',
                name: '手册.md',
                originalName: '手册.md',
                folderId: null,
                size: 12,
                sha256: 'abc',
                state: 'READY',
                removable: true,
                audit: { creator: '管理员', createTime: now },
                version: 1,
            }
            const resource = {
                connector: scenario.connector,
                target: scenario.target,
            }
            let row = {
                ...initial,
                connector: scenario.connector,
                dynamic: false,
                catalog: '',
                name: '新来源',
                address: local ? file.name : scenario.target,
                documentId: local ? file.id : '',
                purpose: '接入检查',
            }
            let created = false
            const next = local ? 'file-2' : scenario.target + '/new'
            await page.route('**/api/dataconnection/**', async (route) => {
                const req = route.request(),
                    path = new URL(req.url()).pathname
                let data: unknown
                if (path.endsWith('/types')) data = types
                else if (path.endsWith('/file-folder/list'))
                    data = [
                        {
                            id: 'dir1',
                            parentId: null,
                            name: '项目',
                            version: 0,
                        },
                        {
                            id: 'dir2',
                            parentId: 'dir1',
                            name: '合同',
                            version: 0,
                        },
                        {
                            id: 'default',
                            parentId: null,
                            name: row.name,
                            version: 0,
                        },
                    ]
                else if (path.endsWith('/file/list')) {
                    const params = new URL(req.url()).searchParams
                    expect(params.get('allFolders')).toBe('true')
                    data =
                        params.get('query') === '不存在'
                            ? { items: [], total: 0 }
                            : { items: [file], total: 1 }
                } else if (path.endsWith('/file/quota'))
                    data = { available: true, limit: 200, used: 12, quota: 400 }
                else if (path.endsWith('/file/upload')) {
                    const params = new URL(req.url()).searchParams
                    const custom = params.get('name') === '手选.txt'
                    if (custom) expect(params.get('folderId')).toBe('dir2')
                    else expect(params.has('folderId')).toBe(false)
                    expect(params.get('documentSourceId')).toBe(
                        created ? row.id : null
                    )
                    expect(params.get('documentSourceName')).toBe(
                        !created && !custom ? row.name : null
                    )
                    data = {
                        ...file,
                        id: custom ? 'custom' : 'file-2',
                        folderId: custom ? 'dir2' : 'default',
                        name: params.get('name'),
                        originalName: params.get('name'),
                    }
                } else if (path.endsWith('/list'))
                    data = {
                        items: created ? [row] : [],
                        total: created ? 1 : 0,
                    }
                else if (path.endsWith('/resource/test')) {
                    expect(req.postDataJSON()).toEqual(
                        created ? { ...resource, target: next } : resource
                    )
                    data = true
                } else if (path.endsWith('/detail')) data = row
                else if (path.endsWith('/history'))
                    data = { items: [], total: 0 }
                else if (path.endsWith('/resource/check')) data = true
                else if (path.endsWith('/create')) {
                    expect(req.postDataJSON()).toEqual({
                        name: row.name,
                        purpose: row.purpose,
                        resource,
                    })
                    created = true
                    data = row
                } else if (path.endsWith('/update')) {
                    expect(req.postDataJSON()).toEqual({
                        name: row.name,
                        purpose: row.purpose,
                        version: 0,
                        resource: { ...resource, target: next },
                    })
                    row = {
                        ...row,
                        address: local ? '新文档.txt' : next,
                        version: 1,
                    }
                    data = row
                } else throw new Error(path)
                await route.fulfill({ json: { code: 200, msg: '成功', data } })
            })
            await page.goto('/dataconnection/data-sources')
            await page.getByRole('button', { name: '新增数据源' }).click()
            const dialog = page.getByRole('dialog')
            await dialog
                .getByRole('textbox', { name: '搜索数据源类型' })
                .fill(scenario.name)
            await dialog
                .getByRole('button', { name: new RegExp(scenario.name) })
                .click()
            await expect(
                dialog.getByText(/数据库密码|主机地址|Trino/)
            ).toHaveCount(0)
            if (local)
                await expect(
                    dialog.getByRole('button', { name: '上传文档' })
                ).toBeDisabled()
            await dialog.getByPlaceholder('请输入数据源名称').fill(row.name)
            await dialog.getByPlaceholder('说明业务用途').fill(row.purpose)
            const save = dialog.getByRole('button', { name: '保存' })
            const probe = dialog.getByRole('button', { name: '测试连接' })
            await expect(save).toBeDisabled()
            if (local) {
                const docs = dialog.getByRole('combobox', { name: '选择文档' })
                await expect(
                    dialog
                        .locator('.ont-document-field .el-select__caret')
                        .first()
                ).toBeVisible()
                await docs.click()
                await expect(
                    page.getByRole('option', { name: /手册/ })
                ).toBeVisible()
                await docs.fill('不存在')
                await expect(
                    page.getByRole('option', { name: /手册/ })
                ).toHaveCount(0)
                await expect(save).toBeDisabled()
                await docs.press('Escape')
                const input = dialog.locator('input[type=file]')
                await input.setInputFiles({
                    name: '默认.txt',
                    mimeType: 'text/plain',
                    buffer: Buffer.from('text'),
                })
                await expect(
                    dialog.getByText('已上传至「根目录 / 新来源」')
                ).toBeVisible()
                await dialog
                    .getByRole('combobox', { name: '选择上传目录' })
                    .click()
                await page
                    .getByRole('option', { name: '根目录 / 项目 / 合同' })
                    .click()
                await input.setInputFiles({
                    name: '手选.txt',
                    mimeType: 'text/plain',
                    buffer: Buffer.from('text'),
                })
                await expect(
                    dialog.getByText('已上传至「根目录 / 项目 / 合同」')
                ).toBeVisible()
                await docs.click()
                await docs.fill('手册')
                await page.getByRole('option', { name: /手册/ }).click()
            } else
                await dialog.getByPlaceholder('https://…').fill(scenario.target)
            await probe.click()
            await expect(dialog.getByText(/连接成功/)).toBeVisible()
            await save.click()
            await expect(dialog).toHaveCount(0)
            await expect(
                page.getByRole('button', { name: '浏览库表' })
            ).toHaveCount(0)
            await page
                .getByRole('button', { name: row.name, exact: true })
                .click()
            const details = page.locator('.ont-source-detail')
            await expect(details.getByText('接入检查')).toBeVisible()
            await expect(details.getByText('原始表')).toHaveCount(0)
            await expect(
                details.getByRole('tab', { name: '已添加的表' })
            ).toHaveCount(0)
            if (!local)
                await expect(
                    details.getByText('授权方式').first()
                ).toBeVisible()
            await expect(
                details.getByRole('tab', { name: '探索来源' })
            ).toHaveCount(0)
            await details
                .getByRole('tab', { name: /接口参数|文件管理|配置参数/ })
                .click()
            await details.getByRole('button', { name: '返回列表' }).click()
            await page.getByRole('button', { name: '测试连接' }).click()
            await expect(page.getByText(/连接成功/)).toBeVisible()
            await page
                .getByRole('button', { name: '编辑', exact: true })
                .click()
            if (local) {
                await dialog.locator('input[type=file]').setInputFiles({
                    name: '新文档.txt',
                    mimeType: 'text/plain',
                    buffer: Buffer.from('text'),
                })
                await expect(
                    dialog.getByText('新文档.txt', { exact: true })
                ).toBeVisible()
            } else {
                await expect(dialog.getByPlaceholder('https://…')).toHaveValue(
                    scenario.target
                )
                await dialog.getByPlaceholder('https://…').fill(next)
            }
            await probe.click()
            await expect(dialog.getByText(/连接成功/)).toBeVisible()
            await save.click()
            await expect(dialog).toHaveCount(0)
            expect(row.version).toBe(1)
        }
    )
}

test('远程授权可切换，编辑不回填，地址变更后须重新授权，可显式移除', async ({
    page,
}) => {
    await configurationWorkspace(page)
    const target = 'https://api.example/items'
    const headers = { 'X-Id': 'app', Authorization: 'Custom test-value' }
    let row = {
        ...initial,
        connector: 'rest-api',
        catalog: '',
        dynamic: false,
        address: target,
        authType: 'CUSTOM',
    }
    let created = false
    const probes: unknown[] = []
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const path = new URL(req.url()).pathname
        let data: unknown
        if (path.endsWith('/types')) data = types
        else if (path.endsWith('/list'))
            data = { items: created ? [row] : [], total: created ? 1 : 0 }
        else if (path.endsWith('/resource/test')) {
            probes.push(req.postDataJSON().auth)
            data = true
        } else if (path.endsWith('/create')) {
            expect(req.postDataJSON().resource).toEqual({
                connector: 'rest-api',
                target,
                auth: { type: 'CUSTOM', headers },
            })
            created = true
            data = row
        } else if (path.endsWith('/update')) {
            const auth =
                row.version === 0
                    ? { type: 'BEARER', secret: 'rotated' }
                    : { type: 'NONE' }
            expect(req.postDataJSON().resource).toEqual({
                connector: 'rest-api',
                target,
                auth,
            })
            row = { ...row, authType: auth.type, version: row.version + 1 }
            data = row
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: '新增数据源' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByRole('button', { name: /REST API/ }).click()
    await dialog.getByPlaceholder('请输入数据源名称').fill(row.name)
    await dialog.getByPlaceholder('说明业务用途').fill(row.purpose)
    const address = dialog.getByPlaceholder('https://…', { exact: true })
    await address.fill(target)
    const probe = dialog.getByRole('button', { name: '测试连接' })
    const save = dialog.getByRole('button', { name: '保存' })
    async function choose(name: RegExp) {
        await dialog.getByRole('combobox', { name: '授权方式' }).press('Enter')
        await page.getByRole('option', { name }).click()
    }
    async function check() {
        await probe.click()
        await expect(dialog.getByText(/连接成功/)).toBeVisible()
    }
    await choose(/Basic/)
    await expect(save).toBeDisabled()
    await dialog.getByLabel(/用户名/).fill('demo')
    await dialog.locator('input[type=password]').fill('abc')
    await check()
    await choose(/OAuth/)
    await expect(dialog.getByText(/连接成功/)).toHaveCount(0)
    await dialog
        .getByPlaceholder(/oauth\/token/)
        .fill('https://id.example/oauth/token')
    await dialog.getByLabel(/客户端 ID/).fill('client')
    await dialog.locator('input[type=password]').fill('client-pass')
    await dialog.getByPlaceholder(/scope/).fill('read docs')
    await check()
    await choose(/API Key/)
    await expect(dialog.getByLabel('请求头名称 1')).toHaveValue('X-API-Key')
    await dialog.getByLabel('请求头值 1').fill('key')
    await check()
    await choose(/自定义/)
    await dialog.getByLabel('请求头名称 1').fill('X-Id')
    await dialog.getByLabel('请求头值 1').fill('app')
    await dialog.getByRole('button', { name: '添加请求头' }).click()
    await dialog.getByLabel('请求头名称 2').fill('x-id')
    await expect(dialog.getByText('请求头名称不能重复')).toBeVisible()
    await dialog.getByLabel('请求头名称 2').fill('Authorization')
    await dialog.getByLabel('请求头值 2').fill('Custom test-value')
    await check()
    expect(probes).toEqual([
        { type: 'BASIC', principal: 'demo', secret: 'abc' },
        {
            type: 'OAUTH2',
            tokenUrl: 'https://id.example/oauth/token',
            principal: 'client',
            secret: 'client-pass',
            scope: 'read docs',
        },
        { type: 'API_KEY', headers: { 'X-API-Key': 'key' } },
        { type: 'CUSTOM', headers },
    ])
    await save.click()
    await expect(dialog).toHaveCount(0)
    const edit = page.getByRole('button', { name: '编辑', exact: true })
    await edit.click()
    await expect(dialog.getByText(/沿用已保存的授权/)).toBeVisible()
    await expect(dialog.locator('input[type=password]')).toHaveCount(0)
    await address.fill(target + '/new')
    await expect(save).toBeDisabled()
    await expect(dialog.getByText(/重新填写授权/)).toBeVisible()
    await address.fill(target)
    await dialog.getByRole('button', { name: '更换凭据' }).click()
    await expect(dialog.getByLabel('请求头值 1')).toHaveValue('')
    await choose(/Bearer/)
    await dialog.locator('input[type=password]').fill('rotated')
    await save.click()
    await expect(dialog).toHaveCount(0)
    await edit.click()
    await choose(/无需授权/)
    await expect(dialog.getByText(/保存后将移除/)).toBeVisible()
    await save.click()
    await expect(dialog).toHaveCount(0)
    expect(row.authType).toBe('NONE')
})
