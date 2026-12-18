import { openDesignerTab } from './fixtures/designer'
import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

async function capture(page: Page, file: string) {
    if (process.env.ONTOAXIS_LOGIC_SCREENSHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath(file + '.png'),
            animations: 'disabled',
        })
}

async function workspace(page: Page, readOnly = false, releases = 0) {
    await configurationWorkspace(page.context(), readOnly)
    const audit = { creator: '小林', createTime: '2026-12-18T02:00:00Z' }
    const summary = {
        id: 'f',
        name: '计算金额',
        code: 'total',
        description: '示例',
        owner: 'u',
        version: 1,
        release: releases,
        changed: true,
        audit,
    }
    let definition: unknown = {
        name: summary.name,
        code: summary.code,
        description: '示例',
        inputs: [{ name: 'count', type: 'NUMBER', description: '数量' }],
        blocks: [
            {
                name: 'amount',
                operator: 'MULTIPLY',
                arguments: [
                    { kind: 'REF', value: 'count' },
                    { kind: 'NUMBER', value: '5' },
                ],
            },
        ],
        outputType: 'NUMBER',
        tests: [],
    }
    const run = {
        id: 'r',
        functionId: 'f',
        version: 1,
        release: 0,
        mode: 'PREVIEW',
        status: 'SUCCEEDED',
        caller: 'u',
        message: '',
        elapsedUs: 75,
        audit,
    }
    const writes = new Map<string, unknown>()
    let deleted = false
    await page.context().route('**/api/logic/function/**', (route) => {
        const request = route.request()
        const action = new URL(request.url()).pathname.split('/').pop() ?? ''
        const reply = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        if (request.method() === 'POST')
            writes.set(action, request.postDataJSON())
        switch (action) {
            case 'list':
                return reply({
                    items: deleted ? [] : [summary],
                    total: deleted ? 0 : 1,
                })
            case 'create':
            case 'update':
                definition = request.postDataJSON().definition
                summary.name = request.postDataJSON().definition.name
                if (action === 'update') summary.version++
                return reply({ summary, definition })
            case 'publish':
                summary.version++
                summary.release = 1
                summary.changed = false
                return reply({ summary, definition })
            case 'delete':
                deleted = true
                return reply(null)
            case 'detail': {
                const release = Number(
                    new URL(request.url()).searchParams.get('release')
                )
                return reply({
                    summary: {
                        ...summary,
                        release: release || summary.release,
                    },
                    definition,
                })
            }
            case 'runs':
                return reply({ items: [run], total: 1 })
            case 'preview':
            case 'execute':
            case 'test': {
                const passed =
                    action !== 'test' ||
                    request.postDataJSON().definition.tests[0].expected === '15'
                return reply({
                    run: {
                        ...run,
                        mode: action.toUpperCase(),
                        status: passed ? 'SUCCEEDED' : 'FAILED',
                    },
                    value: '15',
                    steps:
                        action === 'preview'
                            ? [
                                  {
                                      name: 'amount',
                                      type: 'NUMBER',
                                      value: '15',
                                      elapsedUs: 20,
                                  },
                              ]
                            : [],
                    assertions:
                        action === 'test'
                            ? [
                                  {
                                      name: '测试 1',
                                      passed,
                                      actual: '15',
                                      message: passed
                                          ? '通过'
                                          : '结果与预期不一致',
                                  },
                              ]
                            : [],
                })
            }
            default:
                return route.fulfill({ status: 404 })
        }
    })
    await page.goto('/logic/functions')
    return writes
}
test('独立设计页保留原列表查询，刷新后仍打开同一函数', async ({ page }) => {
    await workspace(page)
    const search = page.getByRole('textbox', { name: '搜索函数' })
    await search.fill('金额')
    await search.press('Enter')
    const designer = await openDesignerTab(page, '计算金额')
    await expect(designer).toHaveURL('/logic/functions/design/f')
    await expect(designer.getByLabel('输入名称')).toHaveValue('count')
    await designer.reload()
    await expect(designer.getByLabel('输入名称')).toHaveValue('count')
    await designer.getByRole('button', { name: '返回函数' }).click()
    await expect.poll(() => designer.isClosed()).toBe(true)
    await expect(search).toHaveValue('金额')
})

test('只读用户直接访问新建设计页时不可创建', async ({ page }) => {
    await workspace(page, true)
    await page.goto('/logic/functions/design')
    await expect(page.getByText('没有新建权限')).toBeVisible()
    await page.getByRole('button', { name: '返回列表' }).click()
    await expect(page).toHaveURL('/logic/functions')
    await expect(page.getByRole('button', { name: '计算金额' })).toBeVisible()
})

test('试算、单元测试、发布、指定版本执行与历史', async ({ page }) => {
    const writes = await workspace(page)
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    page = await openDesignerTab(page, '计算金额')
    await page.getByLabel('运行输入 count').fill('3')
    await button('试算草稿').click()
    await expect(page.getByText('数字 · 20 μs')).toBeVisible()
    await capture(page, 'designer')
    expect(writes.get('preview')).toMatchObject({
        version: 1,
        inputs: { count: '3' },
    })
    await button('将结果保存为单元测试').click()
    await expect(page.getByLabel('期望输出')).toHaveValue('15')
    await button('运行全部').click()
    await expect(page.getByText('通过 1 / 1')).toBeVisible()
    await page.getByLabel('输入名称').fill('units')
    await page.getByLabel('输入名称').blur()
    await button('保存草稿').click()
    await button('发布').click()
    await button('确认发布').click()
    await page.getByRole('combobox', { name: '查看版本' }).press('Enter')
    await page.getByRole('option', { name: '已发布 V1' }).click()
    await page.getByLabel('运行输入 units').fill('3')
    await button('执行 V1').click()
    await expect(page.getByText('75 μs')).toBeVisible()
    expect(writes.get('update')).toMatchObject({
        definition: {
            tests: [{ inputs: { units: '3' }, expected: '15' }],
            blocks: [
                {
                    arguments: [
                        { kind: 'REF', value: 'units' },
                        { kind: 'NUMBER', value: '5' },
                    ],
                },
            ],
        },
    })
    expect(writes.get('execute')).toEqual({
        release: 1,
        inputs: { units: '3' },
    })
    await button('运行历史').click()
    await expect(page.getByText('草稿试算')).toBeVisible()
    await capture(page, 'history')
})
test('创建函数，常量和步骤引用，未发布可删除', async ({ page }) => {
    const writes = await workspace(page)
    const list = page
    page = await openDesignerTab(list, '新建函数')
    await page.getByLabel('函数名称').fill('商品金额')
    await page.getByLabel('API 名称', { exact: true }).fill('price')
    await page.getByRole('button', { name: '创建', exact: true }).click()
    await expect(page).toHaveURL('/logic/functions/design/f')
    await expect(list.getByRole('button', { name: '商品金额' })).toBeVisible()
    await page.getByText('添加输入').click()
    await page.getByRole('button', { name: '添加步骤' }).click()
    await page.getByRole('combobox', { name: '选择运算' }).click()
    await page.getByRole('option', { name: '乘 · MULTIPLY' }).click()
    await page.getByRole('combobox', { name: '选择引用' }).first().click()
    await page.getByRole('option', { name: 'input1 · 数字' }).click()
    await page.getByRole('combobox', { name: '参数来源' }).last().press('Enter')
    await page.getByRole('option', { name: '数字', exact: true }).click()
    await page.getByLabel('右值常量').fill('5')
    await page.getByRole('button', { name: '保存草稿' }).click()
    await expect(page.getByRole('button', { name: '保存草稿' })).toBeDisabled()
    await page.getByRole('button', { name: '返回函数' }).click()
    await expect.poll(() => page.isClosed()).toBe(true)
    page = list
    expect(writes.get('update')).toMatchObject({
        definition: {
            code: 'price',
            blocks: [
                {
                    operator: 'MULTIPLY',
                    arguments: [
                        { kind: 'REF', value: 'input1' },
                        { kind: 'NUMBER', value: '5' },
                    ],
                },
            ],
        },
    })
    await page.getByRole('button', { name: '删除', exact: true }).click()
    await page.getByRole('button', { name: '确认删除' }).click()
    await expect(page.getByText('暂无匹配的函数')).toBeVisible()
})
test('只读权限与暗色布局', async ({ page }) => {
    await workspace(page, true)
    await expect(page.getByRole('button', { name: '新建函数' })).toHaveCount(0)
    page = await openDesignerTab(page, '计算金额')
    await page.emulateMedia({ colorScheme: 'dark' })
    await expect(page.getByLabel('输入名称')).toBeDisabled()
    await expect(page.getByText('没有执行函数权限')).toBeVisible()
    await capture(page, 'readonly')
    await page.setViewportSize({ width: 820, height: 720 })
    await expect(page.getByText('调试器')).toBeVisible()
    await capture(page, 'narrow')
})
test('历史版本之间可直接切换，离开有更改的草稿需确认', async ({ page }) => {
    await workspace(page, false, 2)
    page = await openDesignerTab(page, '计算金额')
    const versions = page.getByRole('combobox', { name: '查看版本' })
    for (const name of ['已发布 V1', '已发布 V2', '当前草稿']) {
        await versions.press('Enter')
        await page.getByRole('option', { name }).click()
        if (name !== '当前草稿') {
            await expect(
                page.getByRole('button', { name: '执行 ' + name.slice(-2) })
            ).toBeVisible()
            await expect(page.getByLabel('输入名称')).toBeDisabled()
        }
    }
    await page.getByLabel('输入说明').fill('尚未保存')
    await page.getByRole('button', { name: '返回函数' }).click()
    await page.getByRole('button', { name: '取消' }).click()
    await expect(page.getByLabel('输入说明')).toHaveValue('尚未保存')
    await page.getByRole('button', { name: '返回函数' }).click()
    await page.getByRole('button', { name: '放弃更改' }).click()
    await expect.poll(() => page.isClosed()).toBe(true)
})
test('失败时清理旧结果，隐藏原始异常并显示未通过测试的实际值', async ({
    page,
}) => {
    await workspace(page)
    page = await openDesignerTab(page, '计算金额')
    await page.getByLabel('运行输入 count').fill('3')
    const preview = page.getByRole('button', { name: '试算草稿' })
    await preview.click()
    await expect(page.getByText('数字 · 20 μs')).toBeVisible()
    await page
        .context()
        .route(
            '**/api/logic/function/f/preview',
            (route) =>
                route.fulfill({ status: 422, json: { msg: '原始错误信息' } }),
            { times: 1 }
        )
    await preview.click()
    await expect(
        page.getByRole('button', { name: '查看运行历史' })
    ).toBeVisible()
    await expect(page.getByText('原始错误信息')).toHaveCount(0)
    await expect(page.getByText('数字 · 20 μs')).toHaveCount(0)
    await preview.click()
    await page.getByRole('button', { name: '将结果保存为单元测试' }).click()
    await page.getByLabel('期望输出').fill('16')
    await page.getByRole('button', { name: '运行全部' }).click()
    await expect(page.getByText('通过 0 / 1')).toBeVisible()
    await expect(page.getByText('结果与预期不一致')).toBeVisible()
    await expect(page.getByText('实际输出 "15"')).toBeVisible()
})
