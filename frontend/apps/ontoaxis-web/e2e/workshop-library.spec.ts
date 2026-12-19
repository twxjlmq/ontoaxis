import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'
import { openDesignerTab } from './fixtures/designer'

async function choose(page: Page, label: string, name: string) {
    const input = page.getByRole('combobox', { name: label }).last()
    await input.press('ArrowDown')
    const id = await input.getAttribute('aria-controls')
    await page
        .locator('#' + id)
        .getByRole('option', { name, exact: true })
        .click()
}

test('组件库搜索、下拉选项和按钮组的独立事件可保存', async ({
    page: list,
}, info) => {
    await list.setViewportSize({ width: 1560, height: 980 })
    await configurationWorkspace(list.context(), false, true)
    const summary = {
        id: 'library',
        name: '工单分派',
        description: '',
        changed: true,
        release: 0,
        version: 1,
        audit: { creator: '小林', createTime: '2026-12-18T00:00:00Z' },
    }
    const initial = {
        name: summary.name,
        description: '',
        pages: [
            {
                id: 'home',
                name: '首页',
                sections: [
                    { id: 'area', name: '处理工单', columns: 2, widgets: [] },
                ],
            },
        ],
        variables: [
            {
                id: 'status',
                name: '处理状态',
                kind: 'STRING',
                typeId: '',
                value: '进行中',
            },
            {
                id: 'finished',
                name: '办结状态',
                kind: 'STRING',
                typeId: '',
                value: '已办结',
            },
        ],
    }
    let saved: unknown
    await list.context().route('**/api/workshop/app/**', (route) => {
        const action = new URL(route.request().url()).pathname.split('/').pop()
        const ok = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        if (action === 'list')
            return ok({ items: [summary], total: 1, page: 1, pageSize: 20 })
        if (action === 'detail') return ok({ definition: initial, summary })
        expect(action).toBe('update')
        saved = route.request().postDataJSON().definition
        return ok({ definition: saved, summary: { ...summary, version: 2 } })
    })
    await list.goto('/workshop/apps')
    const page = await openDesignerTab(list, summary.name)
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    const gallery = page.getByRole('dialog', { name: '添加组件' })
    await button('添加组件').first().click()
    await expect(gallery.getByRole('button', { name: '透视表' })).toBeVisible()
    await expect(
        gallery.getByRole('button', { name: '对象选择器' })
    ).toBeVisible()
    await page.screenshot({
        animations: 'disabled',
        path: info.outputPath('widget-library.png'),
    })
    await gallery.getByPlaceholder('搜索组件').fill('下拉')
    await expect(gallery.getByRole('button', { name: '透视表' })).toHaveCount(0)
    await gallery.getByRole('button', { name: '字符串下拉框' }).click()
    await choose(page, '输出变量', '处理状态')
    await page.getByPlaceholder('每行一个选项').fill('进行中\n已办结')
    await button('添加组件').first().click()
    await gallery.getByRole('button', { name: '按钮组' }).click()
    await page.getByPlaceholder('输入按钮文字').fill('办结')
    await button('添加事件').click()
    await choose(page, '事件类型', '设置变量值')
    await choose(page, '目标', '处理状态')
    await choose(page, '来源变量', '办结状态')
    await button('添加按钮').click()
    await page.getByPlaceholder('输入按钮文字').fill('重置')
    await button('添加事件').click()
    await choose(page, '事件类型', '重置变量')
    await choose(page, '目标', '处理状态')
    await button('保存草稿').click()
    await expect
        .poll(() => saved)
        .toMatchObject({
            pages: [
                {
                    sections: [
                        {
                            widgets: [
                                {
                                    kind: 'DROPDOWN',
                                    control: {
                                        variable: 'status',
                                        options: ['进行中', '已办结'],
                                    },
                                },
                                {
                                    kind: 'BUTTON_GROUP',
                                    buttons: [
                                        {
                                            label: '办结',
                                            events: [
                                                {
                                                    kind: 'SET',
                                                    target: 'status',
                                                    source: 'finished',
                                                },
                                            ],
                                        },
                                        {
                                            label: '重置',
                                            events: [
                                                {
                                                    kind: 'RESET',
                                                    target: 'status',
                                                },
                                            ],
                                        },
                                    ],
                                },
                            ],
                        },
                    ],
                },
            ],
        })
})

test('助手组件仅允许回写同类型、未被占用的对象集合', async ({ page: list }) => {
    await list.setViewportSize({ width: 1560, height: 980 })
    const context = list.context()
    await configurationWorkspace(context, false, true)
    const summary = {
        id: 'work',
        name: '工单工作台',
        description: '',
        changed: true,
        release: 0,
        version: 1,
        audit: { creator: '小林', createTime: '2026-12-18T00:00:00Z' },
    }
    const initial = {
        name: summary.name,
        description: '',
        pages: [
            {
                id: 'home',
                name: '首页',
                sections: [
                    { id: 'area', name: '咨询', columns: 2, widgets: [] },
                ],
            },
        ],
        variables: ['工单集合', '客户集合', '其他工单'].map((name, index) => ({
            name,
            id: 'v' + index,
            kind: 'OBJECT_SET',
            typeId: index === 1 ? 'customers' : 'tickets',
            value: '',
        })),
    }
    const agent = {
        ...summary,
        id: 'helper',
        name: '工单助手',
        release: 1,
        avatar: '',
        note: '',
        changed: false,
    }
    const definition = {
        name: agent.name,
        description: '',
        instructions: '查询工单',
        placeholder: '',
        temperature: 0,
        model: 'assistant',
        providerId: 'p',
        providerVersion: 0,
        avatar: '',
        starters: [],
        references: [],
        tools: [],
        variables: ['工单', '已选'].map((name) => ({
            name,
            kind: 'OBJECT_SET',
            description: '',
            visible: true,
            objectTypeId: 'tickets',
            setId: 's',
            setVersion: 1,
            value: '',
            citationFrom: '工单',
        })),
    }
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    let saved: unknown
    await context.route('**/api/workshop/app/**', (route) => {
        const action = new URL(route.request().url()).pathname.split('/').pop()
        if (action === 'list')
            return route.fulfill(
                ok({ items: [summary], total: 1, page: 1, pageSize: 20 })
            )
        if (action === 'detail')
            return route.fulfill(ok({ definition: initial, summary }))
        expect(action).toBe('update')
        saved = route.request().postDataJSON().definition
        return route.fulfill(
            ok({ definition: saved, summary: { ...summary, version: 2 } })
        )
    })
    await context.route('**/api/aip/agent/list*', (route) =>
        route.fulfill(ok({ items: [agent], total: 1, page: 1, pageSize: 20 }))
    )
    await context.route('**/api/aip/agent/helper/detail*', (route) =>
        route.fulfill(ok({ summary: agent, definition }))
    )
    await list.goto('/workshop/apps')
    const page = await openDesignerTab(list, summary.name)
    await page
        .getByRole('button', { name: '添加组件', exact: true })
        .first()
        .click()
    await page
        .getByRole('dialog', { name: '添加组件' })
        .getByRole('button', { name: 'AIP Chatbot' })
        .click()
    await choose(page, '已发布的助手', agent.name)
    await choose(page, '工单 · 对象集合输出', '工单集合')
    const target = page.getByRole('combobox', { name: '已选 · 对象集合输出' })
    await target.press('ArrowDown')
    const options = page
        .locator('#' + (await target.getAttribute('aria-controls')))
        .getByRole('option')
    await expect(options).toHaveText(['其他工单'])
    await options.click()
    await page.getByRole('button', { name: '保存草稿', exact: true }).click()
    await expect
        .poll(() => saved)
        .toMatchObject({
            pages: [
                {
                    sections: [
                        {
                            widgets: [
                                {
                                    kind: 'AGENT',
                                    bindings: {
                                        工单: '$output.v0',
                                        已选: '$output.v2',
                                    },
                                },
                            ],
                        },
                    ],
                },
            ],
        })
})
