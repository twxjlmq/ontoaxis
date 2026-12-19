import { expect, type Page } from '@playwright/test'
const audit = { creator: '小林', createTime: '2026-12-19T10:00:00+08:00' }
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (p: Page, name: string) =>
    p.getByRole('button', { name, exact: true })
export async function ticketType(page: Page) {
    const summary = {
        id: 'ticket',
        owner: '小林',
        version: 1,
        publishedVersion: 1,
        name: '工单',
        code: 'Ticket',
        description: '',
        status: 'ACTIVE',
        visibility: 'NORMAL',
        icon: '',
        color: '',
        audit,
    }
    const property = {
        code: 'number',
        name: '单号',
        type: 'STRING',
        description: '',
        required: true,
        source: 'ACTION',
        field: '',
        display: 'TEXT',
        indexed: true,
        options: [],
        defaultValue: '',
        unit: '',
        precision: 0,
        scale: 0,
        referenceTypeId: '',
    }
    const model = {
        ...summary,
        pluralName: '工单',
        identity: ['number'],
        titleProperty: 'number',
        deprecationReason: '',
        deprecationDate: '',
        replacementId: '',
        datasetId: '',
        revision: 0,
        properties: [
            property,
            { ...property, code: 'result', name: '结论' },
            { ...property, code: 'secret', name: '私密', display: 'HIDDEN' },
        ],
    }
    await page.route('**/api/object/instance/ticket/schema?release=0', (r) =>
        r.fulfill(
            ok({
                operations: [],
                editable: [],
                protectedType: false,
                searchable: [],
                masked: [],
                summary,
                definition: model,
                versions: [],
                references: [],
                release: 1,
            })
        )
    )
    await page.route('**/api/object/instance/types?*', (r) =>
        r.fulfill(ok({ items: [summary], total: 1 }))
    )
    return model
}

export async function objectSamples(page: Page, input: string) {
    await ticketType(page)
    const set = {
        id: '61ac2645-d746-4bfd-b064-f1f08da7ea72',
        name: '未结工单',
        typeId: 'ticket',
        kind: 'DYNAMIC',
        version: 2,
        description: '',
        audit,
    }
    await page.route('**/api/object/set/list?*', (r) =>
        r.fulfill(ok({ items: [set], total: 1 }))
    )
    await page.route('**/api/object/set/*/history?*', (r) =>
        r.fulfill(ok({ items: [set], total: 1 }))
    )
    await page.route('**/api/object/set/*/detail?version=2', (r) =>
        r.fulfill(
            ok({
                summary: set,
                query: {
                    search: '',
                    filters: [],
                    sort: '',
                    descending: false,
                    page: 1,
                    pageSize: 20,
                },
                ids: [],
            })
        )
    )
    const source = {
        setId: set.id,
        setVersion: 2,
        bindings: { [input]: 'number' },
        expectedProperty: 'result',
        row: 1,
        fingerprint: 'a'.repeat(64),
    }
    const previews: unknown[] = []
    await page.route('**/api/aip/evals/source/preview', (r) => {
        previews.push(r.request().postDataJSON())
        return r.fulfill(ok([source]))
    })
    return { set, source, previews }
}
export async function chooseMapping(page: Page, input: string) {
    await button(page, '从对象集合生成').click()
    await button(page, '工单 · Ticket').click()
    await page.getByRole('combobox', { name: '选择对象集合' }).click()
    await page.getByRole('option', { name: /未结工单/ }).click()
    await page.getByRole('combobox', { name: '映射输入 ' + input }).click()
    await expect(page.getByRole('option', { name: /私密/ })).toHaveCount(0)
    await page.getByRole('option', { name: /单号/ }).click()
    await page.getByRole('combobox', { name: '映射预期输出' }).click()
    await page
        .getByRole('listbox', { name: '映射预期输出' })
        .getByRole('option', { name: /结论/ })
        .click()
}
