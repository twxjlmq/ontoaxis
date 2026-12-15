import { expect, test, type Page } from '@playwright/test'
import { expectActionIcons } from './fixtures/actions'
import { mockWorkspace, managementNavigation } from './fixtures/workspace'

async function configurationWorkspace(page: Page, readOnly = false) {
    await mockWorkspace(page)
    const pages = [
        {
            resource: 'dictionary',
            path: 'dictionaries',
            name: '字典管理',
            icon: 'lucide:book-open',
            actions: ['create', 'update', 'publish', 'delete'],
        },
        {
            resource: 'parameter',
            path: 'parameters',
            name: '系统参数',
            icon: 'lucide:sliders-horizontal',
            actions: ['update'],
        },
    ].map(({ resource, path, name, icon, actions }, i) => ({
        id: path,
        parentId: 'system',
        menuType: 'PAGE',
        name,
        icon,
        enabled: true,
        entryCode: 'system.' + path,
        sortOrder: i,
        version: 0,
        routePath: '/system/' + path,
        accessPermissionCode: 'system:' + resource + ':read',
        operations: actions.map((action, index) => ({
            operationTypeId: action,
            operationCode: action,
            name: action,
            enabled: true,
            sortOrder: index,
            permissionCode: 'system:' + resource + ':' + action,
        })),
    }))
    const capabilities = pages.flatMap((row) => [
        row.accessPermissionCode,
        ...(readOnly ? [] : row.operations.map((op) => op.permissionCode)),
    ])
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({ json: { code: 200, msg: '成功', data: capabilities } })
    )
    await page.route('**/api/system/navigation/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: [(managementNavigation as unknown[])[0], ...pages],
            },
        })
    )
}

const dictionary = {
    id: 'priority',
    code: 'priority',
    name: '优先级',
    version: 0,
    publishedVersion: 0,
    enabled: true,
    sortOrder: 0,
    items: [
        { id: 'high', code: 'high', name: '高', enabled: true, sortOrder: 1 },
        { id: 'low', code: 'low', name: '低', enabled: true, sortOrder: 2 },
    ],
}
const parameters = [
    {
        id: 'limit',
        code: 'dictionary.item-limit',
        name: '单个字典的选项上限',
        description: '新增字典或增加选项时生效。降低上限不会删除已有选项。',
        minimum: 1,
        maximum: 200,
        defaultValue: 100,
        value: 100,
        version: 0,
    },
    {
        id: 'types',
        code: 'operation-type.limit',
        name: '操作类型总数上限',
        description: '新增操作类型时生效，包含内置类型和停用类型。',
        minimum: 14,
        maximum: 500,
        defaultValue: 500,
        value: 500,
        version: 0,
    },
]
test('字典选项校验、发布保护、停用与历史快照', async ({ page }) => {
    await configurationWorkspace(page)
    await page.setViewportSize({ width: 1440, height: 960 })
    let current: typeof dictionary | null = null
    let release: typeof dictionary | null = null
    let writes = 0
    await page.route('**/api/system/dictionary/**', async (route) => {
        const url = new URL(route.request().url())
        const path = url.pathname
        let data: unknown
        if (path.endsWith('/list'))
            data = {
                items: current ? [current] : [],
                total: current ? 1 : 0,
                page: 1,
                pageSize: 20,
            }
        else if (path.endsWith('/item-limit')) data = 2
        else if (path.endsWith('/releases'))
            data = { items: [release], total: 1, page: 1, pageSize: 1 }
        else {
            writes++
            const body = route.request().postDataJSON()
            if (path.endsWith('/create')) {
                expect(body.code).toBe('priority')
                expect(
                    body.items.map((item: { code: string }) => item.code)
                ).toEqual(['high', 'low'])
                current = structuredClone(dictionary)
            } else if (path.endsWith('/publish')) {
                expect(body).toEqual({ version: 0 })
                current = { ...dictionary, version: 1, publishedVersion: 1 }
                release = structuredClone(current)
            } else if (path.endsWith('/update')) {
                expect(body.version).toBe(1)
                expect(body.items[0].id).toBe('high')
                expect(body.items[0].enabled).toBe(false)
                current = {
                    ...dictionary,
                    ...body,
                    version: 2,
                    publishedVersion: 1,
                }
            } else throw new Error('意外请求 ' + path)
            data = current
        }
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/dictionaries')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    await button('新增字典').click()
    const dialog = page.getByRole('dialog')
    const field = (name: string) =>
        dialog.getByRole('textbox', { name, exact: true })
    await field('字典名称').fill('优先级')
    await field('字典编码').fill('priority')
    for (const i of [1, 2]) {
        await button('添加选项').click()
        await field('选项名称 ' + i).fill(i === 1 ? '高' : '低')
        await field('选项编码 ' + i).fill('high')
    }
    await expect(button('添加选项')).toBeDisabled()
    await button('保存字典').click()
    await expect(dialog.getByRole('alert')).toContainText('重复')
    expect(writes).toBe(0)
    await field('选项编码 2').fill('low')
    await button('移除选项 1').click()
    await expect(field('选项编码 1')).toHaveValue('low')
    await expect(field('选项名称 1')).toHaveValue('低')
    await field('选项编码 1').fill('high')
    await field('选项名称 1').fill('高')
    await button('添加选项').click()
    await field('选项编码 2').fill('low')
    await field('选项名称 2').fill('低')
    await button('保存字典').click()
    await expect(dialog).not.toBeVisible()
    await expectActionIcons(page.getByRole('main'), [
        '新增字典',
        '编辑',
        '查看',
        '删除',
        '发布',
    ])
    await button('发布').click()
    await button('确认发布').click()
    await expect(button('删除')).toBeDisabled()
    await expect(button('发布')).toBeDisabled()
    await button('编辑').click()
    await expect(field('字典编码')).toBeDisabled()
    await expect(button('移除选项 1')).toBeDisabled()
    const enabled = page.getByRole('switch', { name: '启用选项 1' })
    await dialog.locator('.el-switch').filter({ has: enabled }).click()
    await expect(enabled).not.toBeChecked()
    await field('选项名称 1').fill('紧急')
    await expect(page.getByText('已发布版本 V1', { exact: true })).toHaveCount(
        0
    )
    await page.screenshot({
        path: '../.local/dictionary-edit.png',
        animations: 'disabled',
    })
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(page.locator('body')).toHaveJSProperty('scrollWidth', 390)
    await page.screenshot({
        path: '../.local/dictionary-mobile.png',
        animations: 'disabled',
    })
    await button('保存字典').click()
    await expect(page.getByText(/有修改/)).toBeVisible()
    await button('查看').click()
    await expect(dialog.getByText('紧急', { exact: true })).toBeVisible()
    await dialog.getByRole('tab', { name: '发布历史' }).click()
    await expect(dialog.getByText('高', { exact: true })).toBeVisible()
    await expect(dialog.getByText('紧急', { exact: true })).toHaveCount(0)
    await button('关闭').click()
    expect(writes).toBe(3)
})

test('字典删除遇到版本冲突时先刷新，再由用户确认新版', async ({ page }) => {
    await configurationWorkspace(page)
    let version = 0
    const deletes: unknown[] = []
    await page.route('**/api/system/dictionary/list**', (route) => {
        const items =
            version < 2
                ? [
                      {
                          ...dictionary,
                          version,
                          name: version ? '紧急程度' : '优先级',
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
        version++
        return version === 1
            ? route.fulfill({
                  status: 409,
                  json: { code: 409, msg: '版本冲突' },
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
    expect(deletes).toEqual([{ version: 0 }])
    await button('删除').click()
    await expect(page.getByRole('dialog')).toContainText('紧急程度')
    await button('确认删除').click()
    await expect(page.getByText('暂无字典', { exact: true })).toBeVisible()
    expect(deletes).toEqual([{ version: 0 }, { version: 1 }])
})

test('参数范围、版本冲突、刷新与恢复默认', async ({ page }) => {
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
        expect(body.version).toBe(rows[0].version)
        if (writes === 1) {
            rows[0].version++
            rows[0].value = 42
            return route.fulfill({
                status: 409,
                json: { code: 409, msg: '冲突' },
            })
        }
        rows[0].version++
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
            .filter({ hasText: '单个字典的选项上限' })
            .getByRole('cell')
            .nth(1)
    ).toHaveText('100')
    await page.screenshot({
        path: '../.local/system-parameters.png',
        animations: 'disabled',
    })
    await button('编辑').first().click()
    const dialog = page.getByRole('dialog')
    const input = dialog.getByRole('spinbutton')
    await expect(input).toHaveAttribute('aria-valuemax', '200')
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
    await expect(input).toHaveValue('100')
    expect(writes).toBe(1)
    await button('保存参数').click()
    await expect(dialog).not.toBeVisible()
    expect(writes).toBe(2)
    expect(rows[0].value).toBe(100)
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
