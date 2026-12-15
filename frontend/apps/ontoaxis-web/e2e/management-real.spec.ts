import { expect, test } from '@playwright/test'
import type { APIRequestContext } from '@playwright/test'
import type { components } from '@ontoaxis/contract/management'

type Role = components['schemas']['RoleVO']
type Menu = components['schemas']['MenuVO']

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
    let createdOperation: components['schemas']['OperationTypeVO'] | null = null
    let assigned = false
    let identity: components['schemas']['IdentityVO'] | undefined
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
            '/api/system/identity/list',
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
        expect(capabilities).toContain('system:role:read')
        expect(capabilities).toContain('system:menu:read')
        const created = await post(context.request, '/api/system/role/create', {
            code,
            name: '端到端测试角色',
            enabled: true,
        })
        expect(created.status()).toBe(200)
        createdRole = await created.json().then((response) => response.data)
        expect(createdRole).not.toBeNull()
        const initialCodes: string[] = await (
            await context.request.get(
                `/api/system/role/${createdRole!.id}/permission/list`
            )
        )
            .json()
            .then((response) => response.data)
        expect(initialCodes).toEqual([])
        // 页面快照之后另一位操作者新增权限，页面差量不能将其覆盖。
        const concurrentGrant = await post(
            context.request,
            `/api/system/role/${createdRole!.id}/permission/grant`,
            { permissionCodes: ['system:role:read'] }
        )
        expect(concurrentGrant.status()).toBe(200)
        const permissions = await post(
            context.request,
            `/api/system/role/${createdRole!.id}/permission/change`,
            {
                grantedPermissionCodes: ['system:menu:read'],
                revokedPermissionCodes: [],
            }
        )
        expect(permissions.status()).toBe(200)
        createdRole = await permissions.json().then((response) => response.data)
        const actualCodes: string[] = await (
            await context.request.get(
                `/api/system/role/${createdRole!.id}/permission/list`
            )
        )
            .json()
            .then((response) => response.data)
        expect(actualCodes.sort()).toEqual([
            'system:menu:read',
            'system:role:read',
        ])
        const identities: components['schemas']['PageDataIdentityVO'] = await (
            await context.request.get(
                `/api/system/identity/list?q=${encodeURIComponent(username!)}&page=1&pageSize=20`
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
            `/api/system/role/${createdRole!.id}/member/assign`,
            { issuer: identity!.issuer, subject: identity!.subject }
        )
        expect(member.status()).toBe(200)
        createdRole = await member.json().then((response) => response.data)
        assigned = true
        await page.getByRole('button', { name: /^站内消息/ }).click()
        const inbox = page.getByRole('dialog', { name: '站内消息' })
        await inbox
            .getByRole('button', { name: '已分配新角色' })
            .first()
            .click()
        await expect(
            inbox.getByText(/你已获得“端到端测试角色”角色/)
        ).toBeVisible()
        await page.keyboard.press('Escape')
        const stale = await post(
            context.request,
            `/api/system/role/${createdRole!.id}/update`,
            { name: '过期请求', enabled: true, version: 0 }
        )
        expect(stale.status()).toBe(409)
        const operationResponse = await post(
            context.request,
            '/api/system/operation-type/create',
            {
                code: `e2e_${suffix}`,
                name: '端到端导出',
                description: '隔离管理验收',
                enabled: true,
                sortOrder: 999,
            }
        )
        expect(operationResponse.status()).toBe(200)
        createdOperation = await operationResponse
            .json()
            .then((response) => response.data)
        const operationUpdate = await post(
            context.request,
            `/api/system/operation-type/${createdOperation!.id}/update`,
            { ...createdOperation, name: '端到端操作' }
        )
        expect(operationUpdate.status()).toBe(200)
        createdOperation = await operationUpdate
            .json()
            .then((response) => response.data)
        const parentResponse = await post(
            context.request,
            '/api/system/menu/create',
            {
                parentId: null,
                menuType: 'APPLICATION',
                name: `端到端目录${suffix}`,
                icon: 'lucide:database',
                sortOrder: 999,
                enabled: true,
                entryCode: null,
                routePath: null,
                accessPermissionCode: null,
                operations: [],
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
                menuType: 'PAGE',
                name: '角色测试入口',
                icon: 'User',
                sortOrder: 1,
                enabled: true,
                entryCode: null,
                routePath: `/e2e/${suffix}`,
                accessPermissionCode: 'system:role:read',
                operations: [
                    {
                        operationTypeId: createdOperation!.id,
                        name: '执行测试操作',
                        permissionCode: 'system:role:create',
                        enabled: true,
                        sortOrder: 0,
                    },
                ],
            }
        )
        expect(childResponse.status()).toBe(200)
        const child: Menu = await childResponse
            .json()
            .then((response) => response.data)
        menuIds.push(child.id)
        expect(child.operations[0].operationCode).toBe(`e2e_${suffix}`)
        const referencedDelete = await post(
            context.request,
            `/api/system/operation-type/${createdOperation!.id}/delete`,
            {}
        )
        expect(referencedDelete.status()).toBe(409)
        const disableOperation = await post(
            context.request,
            `/api/system/operation-type/${createdOperation!.id}/update`,
            { ...createdOperation, enabled: false }
        )
        expect(disableOperation.status()).toBe(200)
        createdOperation = await disableOperation
            .json()
            .then((response) => response.data)
        const disabledReference = await post(
            context.request,
            '/api/system/menu/create',
            {
                parentId: parent.id,
                menuType: 'PAGE',
                name: '禁止新增停用引用',
                icon: 'Menu',
                sortOrder: 999,
                enabled: true,
                entryCode: null,
                routePath: `/e2e/${suffix}/disabled`,
                accessPermissionCode: 'system:role:read',
                operations: [
                    {
                        operationTypeId: createdOperation!.id,
                        name: '停用操作',
                        permissionCode: 'system:role:create',
                        enabled: true,
                        sortOrder: 0,
                    },
                ],
            }
        )
        expect(disabledReference.status()).toBe(400)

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
        await page.goto('/system/roles')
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
        if (createdOperation)
            expect(
                (
                    await post(
                        context.request,
                        `/api/system/operation-type/${createdOperation.id}/delete`,
                        {}
                    )
                ).status()
            ).toBe(200)
        if (createdRole) {
            if (assigned && identity) {
                const revoked = await post(
                    context.request,
                    `/api/system/role/${createdRole!.id}/member/revoke`,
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
                        `/api/system/role/${createdRole!.id}/delete`,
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
