import { test, expect, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const audit = { creator: '小林', createTime: '2026-12-18T03:00:00Z' }
const summary = {
    id: 'demo',
    name: '出库单',
    description: '',
    version: 2,
    release: 1,
    changed: false,
    audit,
}
const variable = (id: string, kind: string, value = '') => ({
    id,
    name: id,
    kind,
    value,
    typeId: kind === 'OBJECT_SET' ? 'orders' : '',
})
const widget = (id: string, kind: string, name: string, source = '') => ({
    id,
    kind,
    name,
    source,
    fields: [],
    text: '',
    refId: '',
    version: 0,
    bindings: {},
})
const event = (kind: string, target: string, source = '') => ({
    kind,
    target,
    source,
    when: '',
})
const input = (
    kind: string,
    name: string,
    target: string,
    options: string[] = []
) => ({
    ...widget(target + 'Input', kind, name),
    control: { variable: target, options, placeholder: '', multiline: false },
})

async function open(
    page: Page,
    variables: ReturnType<typeof variable>[],
    widgets: ReturnType<typeof widget>[]
) {
    await configurationWorkspace(page.context(), false, true)
    const definition = {
        name: summary.name,
        description: '',
        variables,
        pages: [
            {
                id: 'home',
                name: '出库',
                sections: [
                    { id: 'section', name: '出库核对', columns: 2, widgets },
                ],
            },
        ],
    }
    await page.route('**/api/workshop/app/demo/run', (route) =>
        route.fulfill({
            json: { code: 200, msg: '成功', data: { summary, definition } },
        })
    )
    await page.goto('/workshop/run/demo')
}

test('表单写入运行变量，十进制保真，按钮条件和重置事件联动', async ({
    page,
}, info) => {
    const variables = [
        variable('state', 'STRING'),
        variable('number', 'NUMBER'),
        variable('note', 'STRING'),
        variable('due', 'STRING'),
        variable('locked', 'BOOLEAN', 'false'),
        variable('copy', 'STRING'),
    ]
    const widgets = [
        {
            ...input('DROPDOWN', '状态', 'state', ['待办', '结束']),
            events: [event('SET', 'copy', 'state')],
        },
        input('NUMBER_INPUT', '金额', 'number'),
        input('DATE_PICKER', '交付日期', 'due'),
        input('TEXT_INPUT', '备注', 'note'),
        input('CHECKBOX', '锁定', 'locked'),
        {
            ...widget('buttons', 'BUTTON_GROUP', '操作'),
            buttons: [
                {
                    label: '重置金额',
                    style: 'DANGER',
                    disabledWhen: 'locked',
                    events: [event('RESET', 'number')],
                },
                {
                    label: '复制备注',
                    style: 'PRIMARY',
                    disabledWhen: '',
                    events: [event('SET', 'copy', 'note')],
                },
            ],
        },
        {
            ...widget('output', 'TEXT', '预览'),
            text: '输出 {{copy}} · {{number}} · {{due}} · {{locked}}',
        },
    ]
    await open(page, variables, widgets)
    const output = page.getByText(/^输出 /)
    await page.getByRole('combobox', { name: '状态' }).press('ArrowDown')
    await page.getByRole('option', { name: '待办' }).click()
    await expect(output).toContainText('输出 待办')
    const amount = page.getByRole('textbox', { name: '金额' })
    await amount.fill('12x')
    await amount.blur()
    await expect(page.getByText('请输入有效的十进制数字')).toBeVisible()
    await expect(output).not.toContainText('12x')
    await amount.fill('9007199254740993.12')
    await amount.blur()
    await expect(output).toContainText('9007199254740993.12')
    const date = page.getByLabel('交付日期')
    await date.fill('2028-02-29')
    await date.press('Enter')
    await expect(output).toContainText('2028-02-29')
    const note = page.getByRole('textbox', { name: '备注' })
    await note.fill('加急处理')
    await note.blur()
    await page.getByRole('button', { name: '复制备注' }).click()
    await expect(output).toContainText('输出 加急处理')
    const checkbox = page.getByRole('checkbox', { name: '锁定' })
    await checkbox.press('Space')
    await expect(output).toContainText('true')
    const reset = page.getByRole('button', { name: '重置金额' })
    await expect(reset).toBeDisabled()
    await page.screenshot({
        animations: 'disabled',
        path: info.outputPath('controls.png'),
    })
    await checkbox.press('Space')
    await reset.click()
    await expect(amount).toHaveValue('')
    await expect(output).not.toContainText('9007199254740993.12')
})

async function orders(page: Page) {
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
    const field = {
        name: '单号',
        code: 'number',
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
            field,
            { ...field, name: '地区', code: 'location' },
            { ...field, name: '备注', code: 'memo', display: 'HIDDEN' },
        ],
    }
    const rows = Array.from({ length: 21 }, (_, n) => ({
        id: String(n + 1),
        businessKey: String(n + 1),
        title: '订单' + (n + 1),
        properties: {
            number: String(n + 1),
            location: '上海',
            memo: '不可见内容',
        },
        release: 1,
        version: 3,
        runId: '',
        deletionCandidate: false,
        audit,
    }))
    await page.route('**/api/object/instance/orders/schema*', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    operations: [],
                    editable: [],
                    protectedType: false,
                    searchable: [],
                    masked: [],
                    summary: type,
                    definition,
                    release: 1,
                    references: [],
                    versions: [],
                },
            },
        })
    )
    const selections: string[][] = []
    await page.route('**/api/object/instance/orders/query', (route) => {
        const q = route.request().postDataJSON()
        const ids: string[] | undefined = q.expression?.[0]?.ids
        if (ids) selections.push(ids)
        const matches = rows.filter(
            (r) =>
                (!ids || ids.includes(r.id)) &&
                r.title.includes(q.keyword ?? '')
        )
        const items = matches.slice(
            (q.page - 1) * q.pageSize,
            q.page * q.pageSize
        )
        return route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    items,
                    total: matches.length,
                    page: q.page,
                    pageSize: q.pageSize,
                },
            },
        })
    })
    return selections
}

test('名单、下拉框和对象详情共享选行，独立远程搜索可选中其他页对象', async ({
    page,
}, info) => {
    await orders(page)
    const widgets = [
        widget('list', 'LIST', '所有订单', 'all'),
        widget('picker', 'OBJECT_PICKER', '查找订单', 'all'),
        widget('detail', 'DETAIL', '所选订单', 'all'),
    ]
    await open(page, [variable('all', 'OBJECT_SET')], widgets)
    const detail = page
        .getByRole('article')
        .filter({ has: page.getByRole('heading', { name: '所选订单' }) })
    const second = page.getByRole('button', { name: '选择 订单2', exact: true })
    expect((await second.boundingBox())?.height).toBeGreaterThan(36)
    await second.click()
    await expect(detail).toContainText('订单2')
    await expect(second).toHaveAttribute('aria-pressed', 'true')
    await expect(page.getByText('不可见内容')).toHaveCount(0)
    const picker = page.getByRole('combobox', { name: '查找订单' })
    await picker.press('ArrowDown')
    await picker.fill('订单21')
    await page.getByRole('option', { name: /订单21/ }).click()
    await expect(detail).toContainText('订单21')
    await expect(second).toHaveAttribute('aria-pressed', 'false')
    await page.screenshot({
        animations: 'disabled',
        path: info.outputPath('choices.png'),
    })
    await page.getByRole('button', { name: '刷新应用数据' }).click()
    await expect(detail).toContainText('暂无选中对象')
    await picker.press('ArrowDown')
    await picker.fill('不存在的订单')
    await expect(page.getByText('没有匹配的对象')).toBeVisible()
})

test('多选器跨页保留选择并输出独立对象集合，清空输出空集', async ({ page }) => {
    const selections = await orders(page)
    const widgets = [
        {
            ...widget('many', 'OBJECT_SELECTOR', '批量选择', 'all'),
            selection: 'chosen',
            events: [event('SET', 'status', 'done')],
        },
        widget('total', 'METRIC', '选中数量', 'chosen'),
        { ...widget('changed', 'TEXT', '变更状态'), text: '当前 {{status}}' },
    ]
    await open(
        page,
        [
            variable('all', 'OBJECT_SET'),
            variable('chosen', 'OBJECT_SET'),
            variable('status', 'STRING', '选择中'),
            variable('done', 'STRING', '完成'),
        ],
        widgets
    )
    await page.getByRole('button', { name: '批量选择' }).click()
    await page
        .getByRole('checkbox', { name: '选择 订单2', exact: true })
        .click()
    await expect.poll(() => selections.at(-1)).toEqual(['2'])
    await page.getByRole('button', { name: '下一页' }).click()
    await page.getByRole('checkbox', { name: '选择 订单21' }).click()
    await expect.poll(() => selections.at(-1)).toEqual(['2', '21'])
    await page.getByRole('button', { name: '上一页' }).click()
    await expect(
        page.getByRole('checkbox', { name: '选择 订单2', exact: true })
    ).toBeChecked()
    await page.getByRole('button', { name: '清空', exact: true }).click()
    await expect.poll(() => selections.at(-1)).toEqual([])
    await expect(page.getByText('当前 选择中')).toBeVisible()
    await page.getByRole('button', { name: '完成', exact: true }).click()
    await expect(page.getByText('当前 完成')).toBeVisible()
})
