import { expect, test } from './fixtures/browser'
import { mockWorkspace } from './fixtures/workspace'
import { configurationWorkspace } from './fixtures/configuration'
test('目录按部门浏览、查看授权来源与暂停本地访问', async ({ page }) => {
    await configurationWorkspace(page)
    const user = {
        id: 'who',
        username: 'alice',
        get audit() {
            return {
                updateTime: suspended
                    ? '2026-12-02T08:00:00Z'
                    : '2026-12-01T08:00:00Z',
            }
        },
        displayName: '测试成员',
        enabled: true,
    }
    const dept = {
        id: 'dept',
        name: '研发',
        path: '/研发',
        parentId: null,
        hasChildren: false,
    }
    let suspended = false
    await page.route(
        '**/api/system/identity-platform/directory/**',
        async (route) => {
            const url = new URL(route.request().url())
            let data: unknown
            if (url.pathname.endsWith('/department/list')) data = [dept]
            else if (url.pathname.endsWith('/user/list'))
                data = {
                    issuer: 'https://example.invalid',
                    users:
                        url.searchParams.get('departmentId') === 'dept'
                            ? [user]
                            : [],
                    hasMore: false,
                }
            else if (url.pathname.endsWith('/detail'))
                data = {
                    issuer: 'https://example.invalid',
                    user,
                    departments: [dept],
                    grants: suspended
                        ? []
                        : [{ name: '观察员', direct: false, groupId: 'dept' }],
                    suspended,
                    version: suspended ? 1 : 0,
                }
            else {
                expect(route.request().postDataJSON()).toEqual({
                    subject: 'who',
                    version: 0,
                    suspended: true,
                })
                suspended = true
            }
            await route.fulfill({ json: { code: 200, msg: '成功', data } })
        }
    )
    await page.goto('/system/directory')
    await page.getByRole('combobox', { name: '筛选部门' }).press('Enter')
    await page.getByText('研发', { exact: true }).click()
    await page.getByRole('button', { name: '搜索', exact: true }).click()
    await expect(
        page.getByRole('columnheader', { name: '更新时间' })
    ).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: '更新人' })
    ).toHaveCount(0)
    await expect(page.getByText(/2026年12月1日/)).toBeVisible()
    await page.getByRole('button', { name: '详情' }).click()
    await expect(page.getByText('观察员 · /研发')).toBeVisible()
    await page.getByRole('button', { name: '暂停访问' }).click()
    await page.getByRole('button', { name: '暂停访问' }).last().click()
    await expect(page.getByRole('button', { name: '恢复访问' })).toBeVisible()
    await expect(
        page
            .getByRole('dialog', { name: '用户详情' })
            .getByText(/2026年12月2日/)
    ).toBeVisible()
})
test('窄屏模式的日志查询可在失败后重试', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 })
    await page.emulateMedia({ colorScheme: 'dark' })
    await configurationWorkspace(page)
    await page.route('**/api/system/profile', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    issuer: 'https://example.invalid',
                    subject: 'me',
                    timeZone: '',
                },
            },
        })
    )
    let attempts = 0
    await page.route('**/api/system/audit/login/list**', (route) =>
        ++attempts === 1
            ? route.fulfill({
                  status: 503,
                  json: { code: 503, msg: '暂时不可用' },
              })
            : route.fulfill({
                  json: {
                      code: 200,
                      msg: '成功',
                      data: { items: [], total: 0 },
                  },
              })
    )
    await page.goto('/system/login-logs')
    await page.getByRole('button', { name: '重试' }).click()
    await expect(page.getByText('暂无匹配的日志')).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: /创建时间/ })
    ).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: '操作人' })
    ).toBeVisible()
    const more = page.getByRole('button', { name: '更多搜索' })
    const keyword = page.getByPlaceholder('用户名、资源名称或操作编码')
    await expect(page.getByPlaceholder('起始时间（设备时间）')).toHaveCount(0)
    await keyword.fill('原条件')
    await more.click()
    const advanced = page.getByRole('dialog', { name: '更多搜索' })
    const advancedKeyword =
        advanced.getByPlaceholder('用户名、资源名称或操作编码')
    await expect(advancedKeyword).toHaveValue('原条件')
    await expect(
        advanced.getByPlaceholder('起始时间（设备时间）')
    ).toBeVisible()
    await expect(advanced.getByPlaceholder('结束时间（不含）')).toBeVisible()
    await advancedKeyword.fill('取消修改')
    await advanced.getByRole('button', { name: '取消' }).click()
    await expect(keyword).toHaveValue('原条件')
    await more.click()
    await advancedKeyword.fill('登录')
    const request = page.waitForRequest((r) =>
        r.url().includes('/api/system/audit/login/list')
    )
    await advanced.getByRole('button', { name: '搜索', exact: true }).click()
    expect(new URL((await request).url()).searchParams.get('q')).toBe('登录')
    await expect(keyword).toHaveValue('登录')
    await expect(advanced).toHaveCount(0)
    expect(attempts).toBe(3)
    await page.setViewportSize({ width: 1440, height: 900 })
    await expect(more).toBeHidden()
    await expect(page.getByPlaceholder('结束时间（不含）')).toBeVisible()
    // 同一视口中模拟侧栏压缩搜索区，验证按实际容器宽度逐项收起。
    const bar = page.locator('.ont-list-search')
    await bar.evaluate((el) => (el.style.maxWidth = '650px'))
    await expect(more).toBeVisible()
    await expect(bar.getByPlaceholder('起始时间（设备时间）')).toBeVisible()
    await expect(bar.getByPlaceholder('结束时间（不含）')).toHaveCount(0)
    await more.click()
    await expect(advancedKeyword).toHaveValue('登录')
    await expect(advanced.getByPlaceholder('结束时间（不含）')).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(advanced).toHaveCount(0)
    await page.setViewportSize({ width: 390, height: 844 })
    await expect(more).toBeVisible()
    expect(
        await page.evaluate(() => document.documentElement.scrollWidth)
    ).toBeLessThanOrEqual(390)
})
test('个人中心独立于管理权限，仅保存本人时区', async ({ page }) => {
    const state = await mockWorkspace(page)
    state.allowed = false
    let timeZone = ''
    await page.route('**/api/system/profile**', async (route) => {
        if (route.request().method() === 'POST') {
            expect(route.request().postDataJSON()).toEqual({
                timeZone: 'Asia/Shanghai',
            })
            timeZone = 'Asia/Shanghai'
        }
        await route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    issuer: 'https://login.invalid/realms/test',
                    subject: 'local-user',
                    timeZone,
                },
            },
        })
    })
    await page.goto('/')
    await page.getByRole('button', { name: /用户菜单/ }).click()
    await page.getByText('个人中心', { exact: true }).click()
    await expect(
        page.getByRole('link', { name: /在 Keycloak/ })
    ).toHaveAttribute('href', 'https://login.invalid/realms/test/account/')
    const zone = page.getByRole('combobox', { name: '日志时区' })
    await zone.fill('Asia/Shanghai')
    await page.getByRole('option', { name: 'Asia/Shanghai' }).click()
    await page.getByRole('button', { name: '保存偏好' }).click()
    await expect(page.getByText('已保存显示偏好')).toBeVisible()
})

test('群组按稳定标识绑定，解绑前需要确认', async ({ page }) => {
    await mockWorkspace(page)
    const role = {
        id: '00000000-0000-4000-8000-000000000001',
        code: 'viewer',
        name: '读者',
        enabled: true,
        builtin: false,
        version: 0,
    }
    const group = {
        id: 'dept',
        name: '技术部',
        path: '/技术部',
        parentId: null,
        hasChildren: false,
    }
    let bound = false
    await page.route('**/api/system/role/**', async (route) => {
        const path = new URL(route.request().url()).pathname
        let data: unknown
        if (path.endsWith('/role/list')) data = { items: [role], total: 1 }
        else if (path.endsWith('/member/list')) data = []
        else if (path.endsWith('/group/list'))
            data = bound
                ? [
                      {
                          id: 'link',
                          path: '/技术部',
                          audit: {
                              creator: '授权管理员',
                              createTime: '2026-12-01T08:00:00Z',
                          },
                      },
                  ]
                : []
        else if (path.endsWith('/group/bind')) {
            expect(route.request().postDataJSON()).toEqual({ groupId: 'dept' })
            bound = true
        } else if (path.endsWith('/group/link/unbind')) bound = false
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.route('**/api/system/identity-platform/member/**', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: route.request().url().includes('department')
                    ? [group]
                    : {
                          users: [],
                          issuer: 'https://example.invalid',
                          hasMore: false,
                      },
            },
        })
    )
    await page.goto('/system/roles')
    async function open() {
        await page.getByRole('button', { name: '成员', exact: true }).click()
        await page.getByText('群组映射', { exact: true }).click()
    }
    await open()
    await page.getByRole('combobox', { name: '选择直属群组' }).press('Enter')
    await page
        .getByText('技术部', { exact: true })
        .filter({ visible: true })
        .click()
    await page.getByRole('button', { name: '绑定群组' }).click()
    await expect(page.getByText('已绑定群组')).toBeVisible()
    await expect(page.getByRole('dialog')).toBeHidden()
    await open()
    await expect(page.getByText('/技术部', { exact: true })).toBeVisible()
    await expect(page.getByRole('cell', { name: '授权管理员' })).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: '绑定人' })
    ).toBeVisible()
    await page.getByRole('button', { name: '解绑', exact: true }).click()
    expect(bound).toBe(true)
    await page.getByRole('button', { name: '确认解绑' }).click()
    await expect(page.getByText('已解除群组映射')).toBeVisible()
    expect(bound).toBe(false)
})
test('三类日志切换、关键词检索、时间偏好与权限隔离', async ({ page }) => {
    await configurationWorkspace(page)
    await page.route('**/api/system/profile', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: {
                    issuer: 'https://example.invalid',
                    subject: 'me',
                    timeZone: 'Asia/Shanghai',
                },
            },
        })
    )
    await page.route('**/api/system/audit/**', async (route) => {
        const url = new URL(route.request().url())
        const category = url.pathname.split('/').at(-2)
        const entry = {
            id: 'sample',
            actorIssuer: null,
            actorSubject: null,
            actor: '未认证',
            resourceType:
                category === 'operation' ? 'PIPELINE_FLOW' : 'SESSION',
            resourceId: category === 'operation' ? 'pipeline-42' : 'keycloak',
            target: null,
            resourceName: null,
            operation:
                category === 'login'
                    ? 'LOGIN_FAILURE'
                    : category === 'security'
                      ? 'ACCESS_DENIED'
                      : 'UPDATE',
            occurredAt: '2026-12-01T06:12:00Z',
        }
        const items = url.searchParams.get('q') ? [] : [entry]
        await route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: { items, total: items.length },
            },
        })
    })
    await page.goto('/system/login-logs')
    await expect(page.getByText('登录失败', { exact: true })).toBeVisible()
    await expect(page.getByText(/Asia\/Shanghai/)).toBeVisible()
    await expect(page.getByText(/14:12:00/)).toBeVisible()
    await page.getByRole('button', { name: '查看', exact: true }).click()
    await expect(page.getByRole('dialog')).toContainText('LOGIN_FAILURE')
    await page.getByRole('dialog').getByText('关闭', { exact: true }).click()
    await page.getByPlaceholder('用户名、资源名称或操作编码').fill('missing')
    await page.getByRole('button', { name: '搜索', exact: true }).click()
    await expect(page.getByText('暂无匹配的日志')).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: /创建时间/ })
    ).toBeVisible()
    await expect(
        page.getByRole('columnheader', { name: '操作人' })
    ).toBeVisible()
    await page.goto('/system/security-logs')
    await expect(page.getByText('访问被拒绝', { exact: true })).toBeVisible()
    await page.goto('/system/operation-logs')
    await expect(
        page.getByRole('cell', { name: '管道', exact: true })
    ).toBeVisible()
    await expect(page.getByRole('cell', { name: 'pipeline-42' })).toBeVisible()
    await expect(page.getByText('修改', { exact: true })).toBeVisible()
    await page.route('**/api/access/current-permission/list', (route) =>
        route.fulfill({
            json: {
                code: 200,
                msg: '成功',
                data: ['system:operation-log:read'],
            },
        })
    )
    await page.goto('/system/security-logs')
    await expect(page.getByText('没有此页面的访问权限')).toBeVisible()
})
