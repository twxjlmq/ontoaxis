import { expect, test, type Page } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const metadata = {
    code: 'Order',
    name: '订单',
    description: '订单信息',
    icon: 'lucide:box',
    color: '#3366FF',
    status: 'ACTIVE',
    visibility: 'NORMAL',
}
const summary = {
    ...metadata,
    id: 'orders',
    owner: '张三',
    version: 1,
    publishedVersion: 1,
    audit: { creator: '张三', createTime: '2026-12-18T10:00:00+08:00' },
}
const properties = [
    ['orderId', '订单号'],
    ['phone', '联系电话'],
    ['note', '订单备注'],
    ['ownerId', '负责人'],
    ['secret', '内部编码'],
].map(([code, name]) => ({
    code,
    name,
    type: 'STRING',
    source: code === 'ownerId' ? 'DATASET' : 'ACTION',
    field: '',
    required: true,
    options: [],
    defaultValue: '',
    precision: 0,
    scale: 0,
    unit: '',
    description: '',
    display: code === 'secret' ? 'HIDDEN' : 'TEXT',
    indexed: false,
    referenceTypeId: '',
}))
const definition = {
    ...metadata,
    pluralName: '订单',
    deprecationReason: '',
    deprecationDate: '',
    replacementId: '',
    titleProperty: 'orderId',
    identity: ['orderId'],
    datasetId: '',
    revision: 0,
    properties,
}
const ok = (data: unknown) => ({ json: { code: 200, msg: '成功', data } })
const button = (page: Page, name: string) =>
    page.getByRole('button', { name, exact: true })
async function open(page: Page, authorized = true, extra: string[] = []) {
    page.setDefaultTimeout(6500)
    await configurationWorkspace(page, false)
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill(
            ok([
                'object:type:read',
                'object:type:update',
                'system:role:read',
                ...(authorized ? ['object:type:security'] : []),
                ...extra,
            ])
        )
    )
    await page.route('**/api/object/type/list?*', (route) =>
        route.fulfill(ok({ items: [summary], total: 1 }))
    )
    await page.route('**/api/object/type/orders/detail*', (route) =>
        route.fulfill(
            ok({
                summary,
                definition,
                release: 1,
                references: [],
                versions: [],
            })
        )
    )
    await page.route('**/api/system/role/list?*', (route) =>
        route.fulfill(
            ok({
                items: [
                    {
                        id: '31f77fe5-b91f-4101-8da1-c1f4ba6b78b2',
                        code: 'sales',
                        name: '销售人员',
                        enabled: true,
                    },
                ],
                total: 1,
            })
        )
    )
    const events: string[] = []
    await page.route('**/api/object/security/orders**', (route) => {
        const request = route.request()
        const operation = new URL(request.url()).pathname.split('/').pop()!
        events.push(operation)
        const initial = {
            stale: false,
            version: 0,
            typeVersion: 1,
            enabled: false,
            rules: [],
            masks: [],
        }
        if (operation === 'orders') return route.fulfill(ok(initial))
        const body = request.postDataJSON()
        if (operation === 'preview') {
            expect(body).toMatchObject({
                subjectKind: 'USER',
                subject: '',
                objectId: '',
                policy: { enabled: true },
            })
            return route.fulfill(
                ok({
                    allowed: true,
                    reason: '可能访问部分订单',
                    rules: ['销售员本人'],
                    plain: ['note'],
                    masked: ['phone'],
                    searchable: ['note'],
                    operations: ['EDIT'],
                    editable: ['note'],
                })
            )
        }
        expect(operation).toBe('save')
        expect(body).toEqual({
            version: 0,
            typeVersion: 1,
            enabled: true,
            rules: [
                {
                    name: '销售员本人',
                    subjectKind: 'ROLE',
                    subject: '31f77fe5-b91f-4101-8da1-c1f4ba6b78b2',
                    subjectName: '销售人员',
                    operations: ['EDIT'],
                    editable: ['note'],
                    match: 'ALL',
                    groups: [
                        {
                            match: 'ALL',
                            conditions: [
                                {
                                    property: 'ownerId',
                                    operator: 'EQ',
                                    source: 'USER',
                                    values: [],
                                },
                            ],
                        },
                    ],
                    plain: ['note'],
                    masked: ['phone'],
                },
            ],
            masks: [
                {
                    property: 'phone',
                    kind: 'CUSTOM',
                    prefix: 0,
                    suffix: 0,
                    symbol: '#',
                },
            ],
        })
        return route.fulfill(
            ok({ ...body, version: 1, stale: false, audit: summary.audit })
        )
    })
    await page.goto('/object/types')
    await button(page, '订单').click()
    await expect(page.getByRole('tab', { name: '属性' })).toBeVisible()
    return events
}
async function choose(page: Page, label: string, option: string) {
    const field = page.getByRole('combobox', { name: label, exact: true })
    await field.press('ArrowDown')
    await page
        .getByRole('listbox', { name: label, exact: true })
        .getByRole('option', { name: option, exact: true })
        .click()
    if ((await field.getAttribute('aria-expanded')) === 'true')
        await field.press('Escape')
}
test('安全策略按对象条件授权，脱敏预览与保存均使用当前草稿', async ({
    page,
}) => {
    const events = await open(page)
    await page.getByRole('tab', { name: '安全' }).click()
    await page.getByText('未启用', { exact: true }).click()
    await expect(page.getByText(/当前没有授权规则/)).toBeVisible()
    await expect(
        page.getByRole('tabpanel', { name: '安全' }).getByText('内部编码')
    ).not.toBeVisible()
    await button(page, '添加规则').click()
    await page.getByRole('textbox', { name: '规则名称' }).fill('销售员本人')
    await choose(page, '选择角色', '销售人员')
    await choose(page, '条件属性', '负责人 · ownerId')
    await choose(page, '比较来源', '当前用户')
    await choose(page, '明文属性', '订单备注 · note')
    await choose(page, '脱敏属性', '联系电话 · phone')
    await page.getByText('修改对象', { exact: true }).click()
    await choose(page, '可写属性', '订单备注 · note')
    if (process.env.ONTOAXIS_SECURITY_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('write-rule.png'),
            animations: 'disabled',
        })
    await button(page, '应用更改').click()
    await button(page, '完全遮盖').click()
    await choose(page, '脱敏方式', '自定义')
    await page.getByRole('textbox', { name: '替换字符' }).fill('#')
    await button(page, '应用更改').click()
    await expect(button(page, '自定义')).toBeVisible()
    if (process.env.ONTOAXIS_SECURITY_SHOTS === '1')
        await page.screenshot({
            path: test.info().outputPath('security.png'),
            animations: 'disabled',
        })
    await button(page, '预览权限').click()
    await expect(page.getByRole('radio', { name: '其他用户' })).toBeDisabled()
    await button(page, '检查权限').click()
    await expect(page.getByText('可能访问部分订单')).toBeVisible()
    await expect(
        page.getByRole('dialog').getByText(/可申请操作.*修改对象/)
    ).toBeVisible()
    await expect(
        page
            .getByRole('dialog')
            .getByRole('row')
            .filter({ hasText: '联系电话' })
    ).toContainText('脱敏')
    await page
        .getByRole('dialog')
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await button(page, '查看策略更改').click()
    expect(events).toEqual(['orders', 'preview'])
    await button(page, '保存并生效').click()
    await expect(page.getByText('安全策略已生效')).toBeVisible()
    await expect(button(page, '查看策略更改')).toBeDisabled()
    expect(events).toEqual(['orders', 'preview', 'save'])
})
test('缺少策略权限时不展示安全页或请求策略', async ({ page }) => {
    const events = await open(page, false)
    await expect(page.getByRole('tab', { name: '安全' })).toHaveCount(0)
    expect(events).toEqual([])
})

test('类型变更后显示策略失效，允许重新校验并保存原有配置', async ({ page }) => {
    await open(page)
    const previous = {
        version: 2,
        typeVersion: 1,
        enabled: true,
        rules: [],
        masks: [],
    }
    await page.route('**/api/object/security/orders', (route) =>
        route.fulfill(ok({ ...previous, stale: true }))
    )
    await page.route('**/api/object/security/orders/save', (route) => {
        expect(route.request().postDataJSON()).toEqual(previous)
        return route.fulfill(ok({ ...previous, version: 3, stale: false }))
    })
    await page.getByRole('tab', { name: '安全' }).click()
    await expect(page.getByText(/原策略已失效/)).toBeVisible()
    await button(page, '重新校验并保存').click()
    await expect(page.getByText(/重新校验全部规则/)).toBeVisible()
    await button(page, '保存并生效').click()
    await expect(button(page, '查看策略更改')).toBeDisabled()
    await expect(page.getByText(/原策略已失效/)).toHaveCount(0)
})
test('窄屏切换页签保护安全草稿，冲突保留未保存的修改', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await open(page)
    await page.route('**/api/object/security/orders/save', (route) =>
        route.fulfill({ status: 409, json: { code: 409, msg: '冲突' } })
    )
    await page.getByRole('tab', { name: '安全' }).click()
    await page.getByText('未启用', { exact: true }).click()
    await page.getByRole('tab', { name: '概述' }).click()
    await button(page, '继续编辑').click()
    await button(page, '查看策略更改').click()
    await button(page, '保存并生效').click()
    await expect(page.getByText(/已保留当前修改/)).toBeVisible()
    await button(page, '取消').click()
    await expect(button(page, '放弃更改')).toBeVisible()
})

test('机器应用选择使用客户端标识，切换预览身份清除原结果', async ({ page }) => {
    await open(page, true, [
        'system:role:authorize',
        'system:directory:read',
        'system:machine-application:read',
    ])
    await page.route('**/api/access/machine-application/list?*', (r) =>
        r.fulfill(
            ok({
                items: [
                    {
                        id: 'record-id',
                        name: '销售助手',
                        clientId: 'sales-assistant',
                    },
                    {
                        id: 'revoked',
                        name: '已停用应用',
                        clientId: 'revoked-app',
                        revokedAt: '2026-12-01',
                    },
                ],
                total: 2,
            })
        )
    )
    await page.route('**/api/object/security/orders/preview', (r) => {
        const body = r.request().postDataJSON()
        expect(body).toMatchObject({
            subjectKind: 'APPLICATION',
            subject: 'sales-assistant',
            policy: {
                rules: [
                    {
                        name: '应用查订单',
                        groups: [],
                        subjectKind: 'APPLICATION',
                        subject: 'sales-assistant',
                        operations: [],
                        editable: [],
                        plain: ['orderId'],
                        masked: [],
                    },
                ],
            },
        })
        return r.fulfill(
            ok({
                allowed: true,
                reason: '机器应用规则命中',
                rules: ['应用查订单'],
                plain: ['orderId'],
                masked: [],
                searchable: ['orderId'],
                operations: [],
                editable: [],
            })
        )
    })
    await page.getByRole('tab', { name: '安全' }).click()
    await page.getByText('未启用', { exact: true }).click()
    await button(page, '添加规则').click()
    await page.getByRole('textbox', { name: '规则名称' }).fill('应用查订单')
    await page.getByText('修改对象', { exact: true }).click()
    await choose(page, '授权对象', '机器应用')
    await expect(
        page.getByRole('checkbox', { name: '修改对象' })
    ).toBeDisabled()
    await expect(
        page.getByRole('checkbox', { name: '修改对象' })
    ).not.toBeChecked()
    await choose(page, '选择机器应用', '销售助手')
    await page.getByText('全部对象', { exact: true }).click()
    await choose(page, '明文属性', '订单号 · orderId')
    await button(page, '应用更改').click()
    await button(page, '预览权限').click()
    const preview = page.getByRole('dialog', { name: '预览权限' })
    await preview.getByText('机器应用', { exact: true }).click()
    await expect(button(page, '检查权限')).toBeDisabled()
    await choose(page, '选择机器应用', '销售助手')
    await button(page, '检查权限').click()
    await expect(preview.getByText('机器应用规则命中')).toBeVisible()
    await preview.getByText('本人', { exact: true }).click()
    await expect(preview.getByText('机器应用规则命中')).toHaveCount(0)
})

test('规则不能授权写入数据集字段或脱敏属性，撤销操作后清空可写项', async ({
    page,
}) => {
    await open(page)
    await page.getByRole('tab', { name: '安全' }).click()
    await page.getByText('未启用', { exact: true }).click()
    await button(page, '添加规则').click()
    await choose(page, '明文属性', '负责人 · ownerId')
    await choose(page, '明文属性', '订单号 · orderId')
    await choose(page, '明文属性', '订单备注 · note')
    await choose(page, '脱敏属性', '联系电话 · phone')
    const edit = page.getByText('修改对象', { exact: true })
    await edit.click()
    const field = page.getByRole('combobox', { name: '可写属性' })
    await field.press('ArrowDown')
    const options = page
        .getByRole('listbox', { name: '可写属性' })
        .getByRole('option')
    await expect(options).toHaveCount(1)
    await expect(options.first()).toContainText('订单备注')
    await options.first().click()
    await field.press('Escape')
    await edit.click()
    await expect(field).toHaveCount(0)
    await edit.click()
    await field.press('ArrowDown')
    await expect(options.first()).toHaveAttribute('aria-selected', 'false')
})
