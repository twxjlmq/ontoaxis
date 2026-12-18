import { expect, test } from '@playwright/test'
import { expectActionIcons } from './fixtures/actions'
import { configurationWorkspace } from './fixtures/configuration'
const dictionary = {
    id: 'priority',
    code: 'priority',
    name: '优先级',
    enabled: true,
    sortOrder: 0,
    hasChildren: false,
}
const parameters = [
    {
        id: 'types',
        code: 'operation-type.limit',
        name: '操作类型总数上限',
        description: '新增操作类型时生效，包含内置类型和停用类型。',
        minimum: 14,
        maximum: 500,
        defaultValue: 500,
        value: 500,
    },
]
test('记录修改后缺少更新人时不显示创建人', async ({ page }) => {
    await configurationWorkspace(page)
    const updateTime = '2026-12-06T08:00:00Z'
    const item = {
        ...dictionary,
        audit: {
            creator: '字典创建人',
            createTime: '2026-12-01T08:00:00Z',
            updater: null,
            updateTime,
        },
    }
    await page.route('**/api/system/dictionary/list**', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items: [item], total: 1, page: 1, pageSize: 20 },
            },
        })
    )
    await page.goto('/system/dictionaries')
    const button = page.getByTitle('查看创建与更新信息')
    await expect(button).toHaveText('—')
    await button.click()
    await expect(page.getByText('字典创建人')).toBeVisible()
})

test('按同级总数预填排序，搜索和子项分页不影响结果', async ({ page }) => {
    await configurationWorkspace(page)
    await page.route('**/api/system/dictionary/list**', (route) => {
        const params = new URL(route.request().url()).searchParams
        const child = params.has('parentId')
        const total = child ? 25 : params.get('query') ? 1 : 10
        const items = child
            ? Array.from({ length: 20 }, (_, i) => ({
                  ...dictionary,
                  id: String(i),
                  code: 'child' + i,
                  parentId: dictionary.id,
                  sortOrder: i + 1,
              }))
            : [
                  {
                      ...dictionary,
                      hasChildren: true,
                      sortOrder: 42,
                      audit: {
                          updater: '测试人员',
                          updateTime: '2026-12-01T08:00:00Z',
                      },
                  },
              ]
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items, total, page: 1, pageSize: 20 },
            },
        })
    })
    await page.goto('/system/dictionaries')
    await expect(
        page.getByRole('columnheader', { name: '更新人' })
    ).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: '更新时间' })
    ).toBeVisible()
    await expect(page.getByRole('button', { name: '测试人员' })).toBeVisible()
    await expect(
        page.getByRole('cell', { name: /2026年12月1日/ })
    ).toBeVisible()
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    const dialog = page.getByRole('dialog')
    const order = dialog.getByRole('spinbutton', { name: '字典排序' })
    const search = page.getByPlaceholder('输入根字典编码或名称')
    await search.fill('优先级')
    const filtered = page.waitForResponse(
        (r) => new URL(r.url()).searchParams.get('query') === '优先级'
    )
    await search.press('Enter')
    await filtered
    await button('新增字典').click()
    await expect(order).toHaveValue('11')
    await button('取消').click()
    await button('新增下级').click()
    await expect(order).toHaveValue('26')
    await button('取消').click()
    await button('编辑').click()
    await expect(order).toHaveValue('42')
    await button('添加选项').click()
    await expect(
        dialog.getByRole('spinbutton', { name: '选项排序 1', exact: true })
    ).toHaveValue('26')
})

test('新增和编辑时一次提交父项及多个子选项', async ({ page }) => {
    await configurationWorkspace(page)
    const writes: Record<string, unknown>[] = []
    const children = [
        {
            ...dictionary,
            id: 'a',
            code: 'a',
            name: '高',
            parentId: dictionary.id,
            hasChildren: true,
        },
        {
            ...dictionary,
            id: 'b',
            code: 'b',
            name: '低',
            parentId: dictionary.id,
        },
    ]
    await page.route('**/api/system/dictionary/**', async (route) => {
        const url = new URL(route.request().url())
        let data: unknown
        if (url.pathname.endsWith('/list')) {
            const items = url.searchParams.has('parentId')
                ? children
                : writes.length
                  ? [{ ...dictionary, hasChildren: true }]
                  : []
            data = { items, total: items.length, page: 1, pageSize: 20 }
        } else {
            writes.push(route.request().postDataJSON())
            data = dictionary
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/dictionaries')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    const dialog = page.getByRole('dialog')
    const field = (name: string) =>
        dialog.getByRole('textbox', { name, exact: true })
    await button('新增字典').click()
    await field('字典名称').fill('优先级')
    await field('字典编码').fill('priority')
    for (const i of [1, 2]) {
        await button('添加选项').click()
        await field('选项名称 ' + i).fill(i === 1 ? '高' : '低')
        await field('选项编码 ' + i).fill('a')
    }
    await button('保存字典').click()
    await expect(dialog.getByRole('alert')).toContainText('重复')
    expect(writes).toHaveLength(0)
    await field('选项编码 2').fill('b')
    await button('保存字典').click()
    await expect(dialog).not.toBeVisible()
    expect(writes[0]).toMatchObject({
        code: 'priority',
        sortOrder: 1,
        children: [
            { name: '高', code: 'a', sortOrder: 1 },
            { name: '低', code: 'b', sortOrder: 2 },
        ],
    })
    await button('编辑').click()
    await expect(field('选项编码 1')).toBeDisabled()
    await field('选项名称 1').fill('紧急')
    await field('字典名称').fill('紧急程度')
    await button('添加选项').click()
    await field('选项名称 1').fill('普通')
    await field('选项编码 1').fill('c')
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await button('保存字典').click()
    await expect(dialog).not.toBeVisible()
    expect(writes).toHaveLength(2)
    expect(writes[1]).toMatchObject({
        name: '紧急程度',
        children: [
            { name: '普通', code: 'c', sortOrder: 3 },
            { id: 'a', name: '紧急', code: 'a' },
        ],
    })
})

test('逐级新增字典节点、展开与停用', async ({ page }) => {
    await configurationWorkspace(page)
    await page.setViewportSize({ width: 1440, height: 960 })
    const rows = new Map<
        string,
        typeof dictionary & { parentId: string | null }
    >()
    await page.route('**/api/system/dictionary/**', async (route) => {
        const url = new URL(route.request().url())
        let data: unknown
        if (url.pathname.endsWith('/list')) {
            const items = [...rows.values()].filter(
                (row) => row.parentId === url.searchParams.get('parentId')
            )
            data = { items, total: items.length, page: 1, pageSize: 20 }
        } else {
            const body = route.request().postDataJSON()
            expect(body).not.toHaveProperty('items')
            const row = { ...dictionary, ...body, id: body.code }
            if (row.parentId) rows.get(row.parentId)!.hasChildren = true
            rows.set(row.id, row)
            data = row
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/dictionaries')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    const dialog = page.getByRole('dialog')
    const field = (name: string) =>
        dialog.getByRole('textbox', { name, exact: true })
    for (const [name, code, parent] of [
        ['地区', 'region', ''],
        ['广东省', '44', '地区'],
        ['广州市', '4401', '广东省'],
    ]) {
        if (parent)
            await page
                .getByRole('row')
                .filter({ hasText: parent })
                .getByRole('button', { name: '新增下级' })
                .click()
        else await button('新增字典').click()
        await field('字典名称').fill(name)
        await field('字典编码').fill(code)
        await button('保存字典').click()
        await expect(dialog).not.toBeVisible()
        await expect(page.getByText(name, { exact: true })).toBeVisible()
    }
    expect(rows.get('4401')?.parentId).toBe('44')
    await page.reload()
    await button('展开地区').click()
    await button('展开广东省').click()
    await page
        .getByRole('row')
        .filter({ hasText: '广州市' })
        .getByRole('button', { name: '编辑' })
        .click()
    await expect(field('字典编码')).toBeDisabled()
    await expect(dialog).toContainText('地区 (region) / 广东省 (44)')
    await dialog.locator('.el-switch').click()
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await button('保存字典').click()
    await expect(dialog).not.toBeVisible()
    expect(rows.get('4401')?.enabled).toBe(false)
})

test('分支加载失败可重试，分页追加下级并保护父节点', async ({ page }) => {
    await configurationWorkspace(page)
    let attempts = 0
    await page.route('**/api/system/dictionary/list**', (route) => {
        const params = new URL(route.request().url()).searchParams
        const child = params.has('parentId')
        if (child && ++attempts === 1)
            return route.fulfill({
                status: 500,
                json: { code: 500, msg: '加载失败' },
            })
        const offset = Number(params.get('page')) === 1 ? 0 : 20
        const items = child
            ? Array.from({ length: offset ? 1 : 20 }, (_, i) => ({
                  ...dictionary,
                  id: String(offset + i),
                  parentId: dictionary.id,
                  code: String(offset + i),
                  name: '条目' + (offset + i),
              }))
            : [{ ...dictionary, hasChildren: true }]
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items, total: child ? 21 : 1 },
            },
        })
    })
    await page.goto('/system/dictionaries')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await expect(button('删除')).toBeDisabled()
    await button('展开优先级').click()
    await expect(
        page.getByText('操作未完成，请检查输入或稍后重试。')
    ).toBeVisible()
    await button('展开优先级').click()
    await button('加载更多下级').click()
    await expect(page.getByText('条目0', { exact: true })).toBeVisible()
    await expect(page.getByText('条目20', { exact: true })).toBeVisible()
    await expect(button('加载更多下级')).toHaveCount(0)
})

test('字典删除遇到引用冲突时刷新后重新确认', async ({ page }) => {
    await configurationWorkspace(page)
    let attempts = 0
    const deletes: unknown[] = []
    await page.route('**/api/system/dictionary/list**', (route) => {
        const items =
            attempts < 2
                ? [
                      {
                          ...dictionary,
                          name: attempts ? '紧急程度' : '优先级',
                      },
                  ]
                : []
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items, total: items.length },
            },
        })
    })
    await page.route('**/api/system/dictionary/priority/delete', (route) => {
        deletes.push(route.request().postDataJSON())
        attempts++
        return attempts === 1
            ? route.fulfill({
                  status: 409,
                  json: { code: 409, msg: '引用冲突' },
              })
            : route.fulfill({ json: { code: 200, msg: '成功' } })
    })
    await page.goto('/system/dictionaries')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await button('删除').click()
    await expect(page.getByRole('dialog')).toContainText('优先级')
    await button('确认删除').click()
    await expect(page.getByRole('alert')).toContainText('刷新后重试')
    await button('重试').click()
    await expect(page.getByText('紧急程度', { exact: true })).toBeVisible()
    expect(deletes).toEqual([{}])
    await button('删除').click()
    await expect(page.getByRole('dialog')).toContainText('紧急程度')
    await button('确认删除').click()
    await expect(page.getByText('暂无字典', { exact: true })).toBeVisible()
    expect(deletes).toEqual([{}, {}])
})

test('参数范围、写入失败、刷新与恢复默认', async ({ page }) => {
    await configurationWorkspace(page)
    await page.setViewportSize({ width: 1440, height: 960 })
    await page.emulateMedia({ colorScheme: 'dark' })
    const rows = structuredClone(parameters)
    let writes = 0
    await page.route('**/api/system/parameter/**', async (route) => {
        if (route.request().method() === 'GET')
            return route.fulfill({
                json: { code: 200, msg: '成功', data: rows },
            })
        writes++
        const body = route.request().postDataJSON()
        expect(body).not.toHaveProperty('version')
        if (writes === 1) {
            rows[0].value = 42
            return route.fulfill({
                status: 409,
                json: { code: 409, msg: '冲突' },
            })
        }
        rows[0].value = body.value
        await route.fulfill({ json: { code: 200, msg: '成功', data: rows[0] } })
    })
    await page.goto('/system/parameters')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await expectActionIcons(page.getByRole('main'), ['刷新参数', '编辑'])
    await expect(
        page
            .getByRole('row')
            .filter({ hasText: '操作类型总数上限' })
            .getByRole('cell')
            .nth(1)
    ).toHaveText('500')
    await page.screenshot({
        path: '../.local/system-parameters.png',
        animations: 'disabled',
    })
    await button('编辑').first().click()
    const dialog = page.getByRole('dialog')
    const input = dialog.getByRole('spinbutton')
    await expect(input).toHaveAttribute('aria-valuemax', '500')
    await input.fill('50')
    await input.blur()
    await button('保存参数').click()
    await expect(dialog.getByRole('alert')).toContainText('刷新参数')
    await expect(input).toHaveValue('50')
    await button('取消').click()
    await button('刷新参数').click()
    await expect(page.getByText('42', { exact: true })).toBeVisible()
    await page.setViewportSize({ width: 390, height: 844 })
    await button('编辑').first().click()
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await page.screenshot({
        path: '../.local/system-parameters-mobile.png',
        animations: 'disabled',
    })
    await button('恢复默认').click()
    await expect(input).toHaveValue('500')
    expect(writes).toBe(1)
    await button('保存参数').click()
    await expect(dialog).not.toBeVisible()
    expect(writes).toBe(2)
    expect(rows[0].value).toBe(500)
})

test('只读权限仍可查看字典和参数，不能执行写操作', async ({ page }) => {
    await configurationWorkspace(page, true)
    await page.route('**/api/system/dictionary/list**', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items: [dictionary], total: 1 },
            },
        })
    )
    await page.route('**/api/system/parameter/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: parameters } })
    )
    await page.goto('/system/dictionaries')
    await expect(
        page.getByRole('button', { name: '查看', exact: true })
    ).toBeVisible()
    await expect(
        page.getByRole('button', { name: /新增字典|编辑|删除|发布/ })
    ).toHaveCount(0)
    await page.goto('/system/parameters')
    await expect(page.getByText('操作类型总数上限')).toBeVisible()
    await expect(page.getByRole('button', { name: '编辑' })).toHaveCount(0)
})
