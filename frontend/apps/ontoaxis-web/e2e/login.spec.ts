import { expect, test } from '@playwright/test'

test('Keycloak 登录、最小身份、CSRF 及退出形成真实浏览器闭环', async ({
    page,
    context,
}) => {
    const username = process.env.ONTOAXIS_TEST_USERNAME
    const password = process.env.ONTOAXIS_TEST_PASSWORD
    test.skip(
        !username || !password,
        '需要通过环境变量提供专用测试账号，不在仓库保存密码'
    )

    const anonymous = await context.request.get('/api/session/current')
    expect(anonymous.status()).toBe(401)
    await page.goto('/')
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis' })
    ).toBeVisible()
    await page.getByRole('button', { name: '登录 OntoAxis' }).click()
    await expect(page.locator('input[name="username"]')).toBeVisible()
    expect(new URL(page.url()).searchParams.get('code_challenge_method')).toBe(
        'S256'
    )
    await page.locator('input[name="username"]').fill(username!)
    await page.locator('input[name="password"]').fill(password!)
    await page.locator('#kc-login').click()
    await expect(page.getByRole('button', { name: /^用户菜单：/ })).toBeVisible(
        {
            timeout: 20000,
        }
    )
    await expect(page.getByRole('heading', { name: /你好/ })).toBeVisible()

    const current = await context.request.get('/api/session/current')
    expect(current.status()).toBe(200)
    const user = await current.json().then((response) => response.data)
    expect(user.username).toBe(username)
    expect(Object.keys(user).sort()).toEqual([
        'administrator',
        'displayName',
        'subject',
        'username',
    ])
    expect(current.headers()['cache-control']).toContain('no-store')
    // 离开首页进入 Keycloak 时 Vue Router 会保存滚动坐标。只允许该项，断言失败也不输出存储内容。
    const onlyScrollPositions = await page.evaluate(() => {
        const key = 'vue-router:scroll'
        if (
            localStorage.length ||
            Object.keys(sessionStorage).some((name) => name !== key)
        )
            return false
        const positions = JSON.parse(sessionStorage.getItem(key) ?? '{}')
        return Object.entries(positions).every(
            ([route, point]) =>
                /^-?\d+\/$/.test(route) &&
                !!point &&
                typeof point === 'object' &&
                Object.keys(point).length === 2 &&
                'left' in point &&
                'top' in point &&
                Number.isFinite(point.left) &&
                Number.isFinite(point.top)
        )
    })
    expect(onlyScrollPositions).toBe(true)
    expect((await context.request.get('/api/integration/probe')).status()).toBe(
        401
    )
    // 登录后系统命名空间内未映射的地址由 MVC 返回 404，未开放的命名空间由安全链拒绝。
    expect((await context.request.get('/api/system/users')).status()).toBe(404)
    expect((await context.request.get('/api/unknown')).status()).toBe(403)
    expect((await context.request.post('/logout')).status()).toBe(403)
    await page.screenshot({ path: '../.local/login-success.png' })

    await page.getByRole('button', { name: /^用户菜单：/ }).click()
    await page.getByRole('menuitem', { name: '安全退出' }).click()
    await expect(
        page.getByRole('button', { name: '登录 OntoAxis' })
    ).toBeVisible({
        timeout: 20000,
    })
    expect((await context.request.get('/api/session/current')).status()).toBe(
        401
    )
})

test('未关联的授权回调不会形成认证会话', async ({ page, context }) => {
    await page.goto('/login/oauth2/code/keycloak?code=invalid&state=unmatched')
    await expect(page.getByRole('alert')).toContainText('登录未完成')
    expect((await context.request.get('/api/session/current')).status()).toBe(
        401
    )
})
