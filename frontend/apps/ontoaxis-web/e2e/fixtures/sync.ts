import { expect, type Page } from '@playwright/test'
export async function syncDataset(page: Page) {
    const columns = [
        { name: 'row_id', type: 'BIGINT' },
        { name: 'changed', type: 'integer' },
        { name: 'title', type: 'VARCHAR' },
        { name: 'amount', type: 'DECIMAL' },
    ]
    await page.route(
        '**/api/dataset/definition/customers/detail?revision=2',
        (route) =>
            route.fulfill({
                json: {
                    code: 200,
                    msg: '成功',
                    data: {
                        name: '客户明细',
                        revision: 2,
                        grain: '客户',
                        versions: [],
                        plan: { fields: columns },
                        fields: columns.map((c) => ({
                            ...c,
                            meaning: '',
                            unit: '',
                            required: true,
                            unique: false,
                        })),
                    },
                },
            })
    )
}
export async function chooseCursor(page: Page, name: string) {
    const field = page.getByRole('combobox', { name: '同步方式与游标列' })
    await expect(field).toBeEnabled()
    await field.press('Enter')
    await expect(page.getByRole('option')).toHaveCount(3)
    await page.getByRole('option', { name: new RegExp(name) }).click()
}
