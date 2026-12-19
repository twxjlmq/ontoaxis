import type { Page } from '@playwright/test'
import { configurationWorkspace } from './configuration'

const audit = { creator: '小林', createTime: '2026-12-18T03:00:00Z' }
const summary = {
    id: 'sales',
    name: '订单与收益',
    description: '',
    version: 1,
    release: 1,
    changed: false,
    audit,
}
const type = {
    id: 'orders',
    name: '订单',
    code: 'Order',
    description: '',
    version: 1,
    publishedVersion: 1,
    owner: '小林',
    status: 'ACTIVE',
    visibility: 'NORMAL',
    icon: 'lucide:box',
    color: '#2367CE',
    audit,
}
const field = (code: string, name: string, type = 'STRING') => ({
    name,
    code,
    type,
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
})
const definition = {
    ...type,
    pluralName: '订单',
    identity: ['number'],
    titleProperty: 'number',
    deprecationReason: '',
    deprecationDate: '',
    replacementId: '',
    datasetId: '',
    revision: 0,
    properties: [
        field('number', '单号'),
        field('day', '下单日期', 'DATE'),
        field('state', '状态'),
        field('returned', '退货数', 'INTEGER'),
        field('settled', '结算日期', 'DATE'),
        field('amount', '净收入', 'DECIMAL'),
    ],
}
export const widget = (
    id: string,
    name: string,
    kind: string,
    fields: string[],
    source = 'orders'
) => ({
    id,
    name,
    kind,
    source,
    fields,
    text: '',
    refId: '',
    version: 0,
    bindings: {},
})

export async function openChart(
    page: Page,
    chart: unknown,
    aggregate: (input: {
        id: string
        dimensions: string[]
        measure: string
    }) => unknown,
    variables: unknown[] = []
) {
    const app = {
        summary,
        definition: {
            name: summary.name,
            description: '',
            variables: [
                ...variables,
                ...['orders', 'filtered', 'ledger', 'detail'].map((id) => ({
                    id,
                    name: id,
                    typeId: ['ledger', 'detail'].includes(id)
                        ? 'income'
                        : 'orders',
                    kind: 'OBJECT_SET',
                    value: '',
                })),
            ],
            pages: [
                {
                    id: 'home',
                    name: '销售概览',
                    sections: [
                        {
                            id: 'analysis',
                            name: '混合图表',
                            columns: 1,
                            widgets: [chart],
                        },
                        {
                            id: 'totals',
                            name: '联动筛选',
                            columns: 2,
                            widgets: [
                                widget(
                                    'count',
                                    '匹配订单',
                                    'METRIC',
                                    [],
                                    'filtered'
                                ),
                                widget(
                                    'settlements',
                                    '匹配结算',
                                    'METRIC',
                                    [],
                                    'detail'
                                ),
                            ],
                        },
                    ],
                },
            ],
        },
    }

    await configurationWorkspace(page.context(), false, true)
    await page.setViewportSize({ width: 1360, height: 980 })
    const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
    await page.route('**/api/workshop/app/sales/run', (r) => r.fulfill(ok(app)))
    const latest = new Map<string, unknown>()
    for (const id of ['orders', 'income']) {
        await page.route('**/api/object/instance/' + id + '/schema*', (r) =>
            r.fulfill(
                ok({
                    operations: [],
                    editable: [],
                    protectedType: false,
                    searchable: [],
                    masked: [],
                    summary: { ...type, id },
                    definition,
                    release: 1,
                    references: [],
                    versions: [],
                })
            )
        )
        await page.route('**/api/object/instance/' + id + '/query', (r) => {
            const { filters } = r.request().postDataJSON()
            latest.set(id, filters)
            return r.fulfill(
                ok({
                    items: [],
                    page: 1,
                    pageSize: 20,
                    total: filters.length ? 8 : 42,
                })
            )
        })
        await page.route('**/api/object/instance/' + id + '/aggregate', (r) => {
            const { dimensions, measure } = r.request().postDataJSON()
            return r.fulfill(ok(aggregate({ id, dimensions, measure })))
        })
    }
    await page.goto('/workshop/run/sales')
    return latest
}
