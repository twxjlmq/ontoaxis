import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

async function choose(page: Page, name: string, label: string) {
    const control = page.getByRole('combobox', { name }).last()
    await control.press('ArrowDown')
    const id = await control.getAttribute('aria-controls')
    await page
        .locator('#' + id)
        .getByRole('option', { name: label, exact: true })
        .click()
}

async function addWidget(page: Page, kind: string, name: string) {
    await page
        .getByRole('button', { name: '添加组件', exact: true })
        .first()
        .click()
    await page
        .getByRole('dialog', { name: '添加组件' })
        .getByRole('button', { name: kind, exact: true })
        .click()
    await page.getByPlaceholder('输入组件名称').fill(name)
}

test('编辑变量转换与按钮事件，排序保存后预览文本联动', async ({
    page,
}, info) => {
    await page.setViewportSize({ width: 1580, height: 990 })
    await configurationWorkspace(page, false, true)
    const summary = {
        id: 'demo',
        name: '订单流程',
        version: 1,
        release: 0,
        changed: true,
        description: '',
        audit: { creator: '小林', createTime: '2026-12-18T00:00:00Z' },
    }
    const variable = (id: string, name: string, value: string) => ({
        id,
        name,
        value,
        typeId: '',
        kind: 'STRING',
    })
    const initial = {
        name: summary.name,
        description: '',
        pages: [
            {
                id: 'home',
                name: '首页',
                sections: [
                    { id: 'main', name: '状态', columns: 2, widgets: [] },
                ],
            },
        ],
        variables: [
            variable('status', '当前状态', 'open'),
            variable('done', '完成状态', 'done'),
        ],
    }
    let saved: unknown
    await page.route('**/api/workshop/app/**', (route) => {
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
    await page.goto('/workshop/apps/design/demo')
    await page.getByRole('button', { name: '变量', exact: true }).click()
    await page.getByRole('button', { name: '添加变量', exact: true }).click()
    const dialog = page.getByRole('dialog', { name: '添加变量' })
    await choose(page, '变量类型', '字符串')
    await choose(page, '值的来源', '变量转换')
    await choose(page, '转换操作', '转大写')
    await choose(page, '输入变量', '当前状态')
    await dialog.getByPlaceholder('输入便于识别的变量名称').fill('显示状态')
    await expect(dialog.getByText('计算结果 · OPEN')).toBeVisible()
    await dialog.getByRole('button', { name: '确定' }).click()
    await addWidget(page, '文本', '订单状态')
    await choose(page, '插入变量', '显示状态')
    await addWidget(page, '按钮', '完成订单')
    const add = page.getByRole('button', { name: '添加事件' })
    await add.click()
    await choose(page, '事件类型', '设置变量值')
    await choose(page, '目标', '当前状态')
    await choose(page, '来源变量', '完成状态')
    await add.click()
    await choose(page, '事件类型', '重置变量')
    await choose(page, '目标', '当前状态')
    await page.getByRole('button', { name: '上移事件' }).last().click()
    await page.screenshot({
        animations: 'disabled',
        path: info.outputPath('event-editor.png'),
    })
    const save = page.getByRole('button', { name: '保存草稿' })
    await save.click()
    await expect(save).toBeDisabled()
    await expect
        .poll(() => saved)
        .toMatchObject({
            variables: expect.arrayContaining([
                expect.objectContaining({
                    transform: { kind: 'UPPER', left: 'status', right: '' },
                }),
            ]),
            pages: [
                {
                    sections: [
                        {
                            widgets: [
                                { kind: 'TEXT' },
                                {
                                    kind: 'BUTTON',
                                    events: [
                                        { kind: 'RESET', target: 'status' },
                                        {
                                            kind: 'SET',
                                            target: 'status',
                                            source: 'done',
                                        },
                                    ],
                                },
                            ],
                        },
                    ],
                },
            ],
        })
    await page.getByRole('button', { name: '预览', exact: true }).click()
    await expect(page.getByText('OPEN', { exact: true })).toBeVisible()
    await page.getByRole('button', { name: '完成订单', exact: true }).click()
    await expect(page.getByText('DONE', { exact: true })).toBeVisible()
})
