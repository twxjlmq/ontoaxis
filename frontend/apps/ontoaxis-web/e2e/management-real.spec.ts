import { expect, test } from '@playwright/test'
import type { APIRequestContext } from '@playwright/test'
import type { components } from '@ontoaxis/contract/management'

type Role = components['schemas']['Role']
type Menu = components['schemas']['Menu']

// 仅在显式指定的独立测试部署执行，创建的数据在 finally 中清理。
test('真实服务：登录后角色授权、成员、菜单及隐藏后的深链访问', async ({
    page,
    context,
}) => {
    const username = process.env.ONTOAXIS_TEST_USERNAME
    const password = process.env.ONTOAXIS_TEST_PASSWORD
    test.skip(
        process.env.ONTOAXIS_TEST_MANAGEMENT !== 'true' ||
            !username ||
            !password,
        '需要专用隔离测试部署、管理员账号及显式管理测试开关'
    )
    // 隔离本机端口验收时可桥接已注册的精确回调，不修改真实client配置。
    const callbackOrigin = process.env.ONTOAXIS_TEST_CALLBACK_ORIGIN
    const identityOrigin = process.env.ONTOAXIS_TEST_IDP_ORIGIN
    if (callbackOrigin && identityOrigin) {
        for (const origin of [callbackOrigin, identityOrigin]) {
            const parsed = new URL(origin)
            if (
                parsed.protocol !== 'http:' ||
                !['localhost', '127.0.0.1'].includes(parsed.hostname) ||
                parsed.origin !== origin
            )
                throw new Error('回调桥接仅允许本机测试origin')
        }
        await context.route(identityOrigin + '/**', async (route) => {
            const response = await route.fetch({ maxRedirects: 0 })
            const headers = { ...response.headers() }
            if (headers.location?.startsWith(callbackOrigin + '/'))
                headers.location = headers.location.replace(
                    callbackOrigin,
                    new URL(test.info().project.use.baseURL!).origin
                )
            await route.fulfill({ response, headers })
        })
    }
    if (callbackOrigin && identityOrigin) {
        const frontendOrigin = new URL(test.info().project.use.baseURL!).origin
        await context.route(frontendOrigin + '/logout', async (route) => {
            const response = await route.fetch({ maxRedirects: 0 })
            const headers = { ...response.headers() }
            const target = headers.location
            if (!target || !target.startsWith(identityOrigin + '/'))
                throw new Error('退出目标与本机身份源不一致')
            const logout = await context.request.get(target, {
                maxRedirects: 0,
            })
            expect(logout.status()).toBe(302)
            const location = logout.headers().location
            if (!location?.startsWith(callbackOrigin + '/'))
                throw new Error('退出回调与测试client配置不一致')
            headers.location = location.replace(callbackOrigin, frontendOrigin)
            await route.fulfill({ response, headers })
        })
    }
    const suffix = Date.now().toString()
    const code = `e2e_${suffix}`
    const menuIds: string[] = []
    let createdRole: Role | null = null
    let assigned = false
    let identity: components['schemas']['Identity'] | undefined
    async function post(
        request: APIRequestContext,
        path: string,
        body: unknown
    ) {
        const csrf = await (
            await request.get('/api/session/csrf')
        )
            .json()
            .then((response) => response.data)
        return request.post(path, {
            data: body,
            headers: { [csrf.headerName]: csrf.token },
        })
    }
    await page.goto('/')
    await page.getByRole('button', { name: '登录 OntoAxis' }).click()
    await page.locator('input[name="username"]').fill(username!)
    await page.locator('input[name="password"]').fill(password!)
    await page.locator('#kc-login').click()
    await expect(page.getByRole('button', { name: /^用户菜单：/ })).toBeVisible(
        {
            timeout: 20000,
        }
    )
    try {
        const current = await (
            await context.request.get('/api/session/current')
        )
            .json()
            .then((response) => response.data)
        const capabilities: string[] = await (
            await context.request.get('/api/access/current-permission/list')
        )
            .json()
            .then((response) => response.data)
        const directoryResponse = await context.request.get(
            '/api/access/identity/list',
            { params: { q: current.username } }
        )
        expect(directoryResponse.status()).toBe(200)
        const directoryIdentities = (await directoryResponse.json()).data.items
        const registered = directoryIdentities.find(
            (entry: { subject: string }) => entry.subject === current.subject
        )
        expect(registered).toBeDefined()
        expect(registered.displayName || registered.username).toBe(
            current.displayName
        )
        await page.getByRole('button', { name: /^用户菜单：/ }).click()
        await expect(page.locator('.ont-account-name')).toHaveText(
            current.displayName || current.username || '未知用户'
        )
        await page.keyboard.press('Escape')
        expect(capabilities).toContain('system:authorization:manage')
        expect(capabilities).toContain('system:menu:manage')
        const created = await post(context.request, '/api/access/role/create', {
            code,
            name: '端到端测试角色',
            enabled: true,
        })
        expect(created.status()).toBe(200)
        createdRole = await created.json().then((response) => response.data)
        expect(createdRole).not.toBeNull()
        const initialCodes: string[] = await (
            await context.request.get(
                `/api/access/role/${createdRole!.id}/permission/list`
            )
        )
            .json()
            .then((response) => response.data)
        expect(initialCodes).toEqual([])
        // 页面快照之后另一位操作者新增权限，页面差量不能将其覆盖。
        const concurrentGrant = await post(
            context.request,
            `/api/access/role/${createdRole!.id}/permission/grant`,
            { permissionCodes: ['system:authorization:manage'] }
        )
        expect(concurrentGrant.status()).toBe(200)
        const permissions = await post(
            context.request,
            `/api/access/role/${createdRole!.id}/permission/change`,
            {
                grantedPermissionCodes: ['system:menu:manage'],
                revokedPermissionCodes: [],
            }
        )
        expect(permissions.status()).toBe(200)
        createdRole = await permissions.json().then((response) => response.data)
        const actualCodes: string[] = await (
            await context.request.get(
                `/api/access/role/${createdRole!.id}/permission/list`
            )
        )
            .json()
            .then((response) => response.data)
        expect(actualCodes.sort()).toEqual([
            'system:authorization:manage',
            'system:menu:manage',
        ])
        const identities: components['schemas']['IdentityPage'] = await (
            await context.request.get(
                `/api/access/identity/list?q=${encodeURIComponent(username!)}&page=1&pageSize=20`
            )
        )
            .json()
            .then((response) => response.data)
        identity = identities.items.find(
            (item) => item.subject === current.subject
        )
        expect(identity).toBeDefined()
        const member = await post(
            context.request,
            `/api/access/role/${createdRole!.id}/member/assign`,
            { issuer: identity!.issuer, subject: identity!.subject }
        )
        expect(member.status()).toBe(200)
        createdRole = await member.json().then((response) => response.data)
        assigned = true
        const stale = await post(
            context.request,
            `/api/access/role/${createdRole!.id}/update`,
            { name: '过期请求', enabled: true, version: 0 }
        )
        expect(stale.status()).toBe(409)
        const parentResponse = await post(
            context.request,
            '/api/system/menu/create',
            {
                parentId: null,
                kind: 'DIRECTORY',
                name: `端到端目录${suffix}`,
                icon: 'lucide:database',
                sortOrder: 999,
                enabled: true,
                entryCode: null,
            }
        )
        expect(parentResponse.status()).toBe(200)
        const parent: Menu = await parentResponse
            .json()
            .then((response) => response.data)
        expect(parent.icon).toBe('lucide:database')
        menuIds.push(parent.id)
        const childResponse = await post(
            context.request,
            '/api/system/menu/create',
            {
                parentId: parent.id,
                kind: 'ENTRY',
                name: '角色测试入口',
                icon: 'User',
                sortOrder: 1,
                enabled: true,
                entryCode: 'access.roles',
            }
        )
        expect(childResponse.status()).toBe(200)
        const child: Menu = await childResponse
            .json()
            .then((response) => response.data)
        menuIds.push(child.id)
        const disabled = await post(
            context.request,
            `/api/system/menu/${parent.id}/update`,
            { ...parent, enabled: false }
        )
        expect(disabled.status()).toBe(200)
        const navigation: Menu[] = await (
            await context.request.get('/api/system/navigation/list')
        )
            .json()
            .then((response) => response.data)
        expect(navigation.some((item) => item.id === child.id)).toBe(false)
        await page.goto('/access/roles')
        await expect(
            page.getByRole('heading', { name: '角色管理', exact: true })
        ).toBeVisible()
        await page
            .getByRole('link', { name: '打开系统设置', exact: true })
            .click()
        await expect(
            page.getByRole('heading', { name: '系统设置', exact: true })
        ).toBeVisible()
        await page.getByRole('link', { name: '菜单管理', exact: true }).click()
        await expect(
            page.getByRole('heading', { name: '菜单管理', exact: true })
        ).toBeVisible()
    } finally {
        for (const id of menuIds.reverse()) {
            const menus: Menu[] = await (
                await context.request.get('/api/system/menu/list')
            )
                .json()
                .then((response) => response.data)
            const menu = menus.find((item) => item.id === id)
            if (menu)
                expect(
                    (
                        await post(
                            context.request,
                            `/api/system/menu/${id}/delete`,
                            {}
                        )
                    ).status()
                ).toBe(200)
        }
        if (createdRole) {
            if (assigned && identity) {
                const revoked = await post(
                    context.request,
                    `/api/access/role/${createdRole!.id}/member/revoke`,
                    { issuer: identity.issuer, subject: identity.subject }
                )
                expect(revoked.status()).toBe(200)
                createdRole = await revoked
                    .json()
                    .then((response) => response.data)
            }
            expect(
                (
                    await post(
                        context.request,
                        `/api/access/role/${createdRole!.id}/delete`,
                        {}
                    )
                ).status()
            ).toBe(200)
        }
    }
    await page.getByRole('button', { name: /^用户菜单：/ }).click()
    await page.getByRole('menuitem', { name: '安全退出' }).click()
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis' })
    ).toBeVisible({
        timeout: 20000,
    })
})
