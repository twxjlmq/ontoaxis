import { openDesignerTab } from './fixtures/designer'
import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

async function select(page: Page, label: string, value: string) {
    const field = page.getByRole('combobox', { name: label }).last()
    await field.press('ArrowDown')
    const id = await field.getAttribute('aria-controls')
    await page
        .locator('#' + id)
        .getByRole('option', { name: value, exact: true })
        .click()
}

test('新建嵌套分区、条件显示和浮层，预览验证折叠及打开状态', async ({
    page,
}, info) => {
    await page.setViewportSize({ width: 1540, height: 950 })
    await configurationWorkspace(page.context(), false, true)
    await page.context().route('**/api/workshop/app/list?*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items: [], total: 0, page: 1, pageSize: 20 },
            },
        })
    )
    await page.goto('/workshop/apps')
    const button = (name: string) =>
        page.getByRole('button', { name, exact: true })
    page = await openDesignerTab(page, '新建应用')
    await page.getByRole('button', { name: '空白应用' }).click()
    await button('开始搭建').click()
    await page.getByRole('textbox', { name: '应用名称' }).fill('订单跟踪')
    await button('变量').click()
    await button('添加变量').click()
    await select(page, '变量类型', '布尔值')
    await page.getByPlaceholder('输入便于识别的变量名称').fill('显示详情')
    await select(page, '初始值', '真')
    await page
        .getByRole('dialog', { name: '添加变量' })
        .getByRole('button', { name: '确定' })
        .click()
    await button('布局').click()
    await button('添加子分区').click()
    const name = page.getByPlaceholder('输入分区名称')
    await name.fill('订单详情')
    await page.getByText('允许折叠', { exact: true }).click()
    await page.getByText('默认折叠', { exact: true }).click()
    await select(page, '条件可见性', '显示详情')
    const child = page.getByRole('region', { name: '订单详情' })
    await child.getByRole('button', { name: '添加组件', exact: true }).click()
    await page
        .getByRole('dialog', { name: '添加组件' })
        .getByRole('button', { name: '文本', exact: true })
        .click()
    await page.getByPlaceholder('输入要展示的文本').fill('订单处理进度')
    await button('添加浮层').click()
    await name.fill('查看物流')
    await expect(page.getByText('抽屉位置')).toBeVisible()
    await page.getByText('弹窗', { exact: true }).click()
    await select(page, '宽度模式', '固定')
    await select(page, '打开状态变量', '显示详情')
    await page.screenshot({
        path: info.outputPath('layout.png'),
        animations: 'disabled',
    })
    await button('预览').click()
    const modal = page.getByRole('dialog', { name: '查看物流' })
    await expect(modal).toBeVisible()
    await expect(child).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(modal).toBeHidden()
    // 关闭浮层回写同一布尔变量，条件可见分区随之隐藏。
    await expect(child).toBeHidden()
    await button('退出预览').click()
    await button('预览').click()
    await expect(modal).toBeVisible()
    await expect(
        child.getByRole('button', { name: '订单详情' })
    ).toHaveAttribute('aria-expanded', 'false')
})
