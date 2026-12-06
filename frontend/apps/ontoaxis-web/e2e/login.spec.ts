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
    expect(
        await page.evaluate(() => localStorage.length + sessionStorage.length)
    ).toBe(0)
    expect((await context.request.get('/api/integration/probe')).status()).toBe(
        401
    )
    expect((await context.request.get('/api/system/users')).status()).toBe(403)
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
