import { expect, test } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

test('飞书登录绑定文档地址，拒绝、换址和重新授权后仅提交登录引用', async ({
    page,
    context,
}) => {
    await configurationWorkspace(page)
    const target = 'https://team.feishu.cn/docx/TestDoc123'
    const source = {
        id: 'guide',
        name: '操作说明',
        purpose: '支持',
        connector: 'online-document',
        catalog: '',
        address: target,
        owner: '李明',
        enabled: true,
        authType: 'FEISHU',
        documentId: '',
        parameters: {},
        dynamic: false,
        audit: { creator: '李明', createTime: '2026-12-17T00:00:00Z' },
        version: 0,
    }
    let round = 0,
        created = false
    await context.route('https://accounts.feishu.cn/**', (route) =>
        route.fulfill({ contentType: 'text/plain', body: '飞书授权测试' })
    )
    await page.route('**/api/dataconnection/data-source/**', async (route) => {
        const req = route.request()
        const url = new URL(req.url())
        const path = url.pathname
        let data: unknown
        if (path.endsWith('/types'))
            data = [
                {
                    connector: 'online-document',
                    name: '在线文档',
                    category: '文档',
                    defaultPort: 0,
                    databaseLabel: '',
                    parameters: [],
                },
            ]
        else if (path.endsWith('/list'))
            data = { items: created ? [source] : [], total: created ? 1 : 0 }
        else if (path.endsWith('/feishu/start')) {
            expect(req.postDataJSON()).toEqual({ version: 0, target })
            round++
            data = {
                loginId: 'reference-' + round,
                authorizationUrl:
                    'https://accounts.feishu.cn/open-apis/authen/v1/authorize?state=stub',
            }
        } else if (path.endsWith('/feishu/status')) {
            expect(url.searchParams.get('loginId')).toBe('reference-' + round)
            if (round === 1)
                return route.fulfill({ status: 424, json: { code: 424 } })
            data = true
        } else if (
            path.endsWith('/resource/test') ||
            path.endsWith('/create')
        ) {
            const saving = path.endsWith('/create')
            const payload = req.postDataJSON()
            expect(saving ? payload.resource : payload).toEqual({
                connector: 'online-document',
                target,
                auth: { type: 'FEISHU', loginId: 'reference-3' },
            })
            if (saving) created = true
            data = saving ? source : true
        } else throw new Error(path)
        await route.fulfill({ json: { code: 200, data, msg: '成功' } })
    })
    await page.goto('/dataconnection/data-sources')
    await page.getByRole('button', { name: '新增数据源' }).click()
    const dialog = page.getByRole('dialog')
    await dialog.getByRole('button', { name: /在线文档/ }).click()
    await dialog.getByPlaceholder('请输入数据源名称').fill(source.name)
    await dialog.getByPlaceholder('说明业务用途').fill(source.purpose)
    const address = dialog.getByPlaceholder('https://…', { exact: true })
    await address.fill(target)
    await dialog.getByRole('combobox', { name: '授权方式' }).press('Enter')
    await page.getByRole('option', { name: /飞书云文档/ }).click()
    const save = dialog.getByRole('button', { name: '保存' })
    const login = dialog.getByRole('button', { name: '登录飞书' })
    await expect(save).toBeDisabled()
    await login.click()
    await expect(dialog.getByText(/授权未完成/)).toBeVisible()
    await login.click()
    await expect(save).toBeEnabled()
    await address.fill(target + '9')
    await expect(save).toBeDisabled()
    await address.fill(target)
    await login.click()
    await expect(save).toBeEnabled()
    await dialog.getByRole('button', { name: '测试连接' }).click()
    await expect(dialog.getByText(/连接成功/)).toBeVisible()
    await save.click()
    await expect(
        page.getByRole('button', { name: source.name, exact: true })
    ).toBeVisible()
})
