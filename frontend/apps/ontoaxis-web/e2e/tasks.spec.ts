import { expect, test } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

const now = '2026-12-16T08:00:00Z'
const task = {
    id: 'task-1',
    name: '目录连接检查',
    state: 'QUEUED',
    progress: 0,
    version: 0,
    attempt: 0,
    stage: '等待执行',
    createdAt: now,
    updatedAt: now,
    audit: { creator: '任务发起者', createTime: now },
    canCancel: true,
    canRetry: false,
    history: now + '  等待执行',
}
test('任务管理支持提交、查看日志、取消与状态搜索', async ({ page }) => {
    await configurationWorkspace(page)
    let submitted = false,
        cancelled = false
    await page.route('**/api/system/task/**', async (route) => {
        const url = new URL(route.request().url())
        if (url.pathname.endsWith('/directory-check')) {
            expect(route.request().postDataJSON().requestKey).toHaveLength(36)
            submitted = true
        }
        if (url.pathname.endsWith('/cancel')) {
            expect(route.request().postDataJSON()).toEqual({ version: 0 })
            cancelled = true
        }
        const row = cancelled
            ? {
                  ...task,
                  state: 'CANCELLED',
                  canCancel: false,
                  version: 1,
                  finishedAt: now,
                  stage: '执行已终止',
              }
            : task
        const match =
            submitted &&
            (!url.searchParams.has('state') ||
                url.searchParams.get('state') === row.state)
        const data = url.pathname.endsWith('/list')
            ? { items: match ? [row] : [], total: match ? 1 : 0 }
            : row
        await route.fulfill({ json: { code: 200, msg: '成功', data } })
    })
    await page.goto('/system/tasks')
    await page.getByRole('button', { name: '检查目录连接' }).click()
    await expect(
        page.getByRole('cell', { name: '排队中', exact: true })
    ).toBeVisible()
    await page.getByRole('button', { name: '详情' }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('执行日志')).toBeVisible()
    await expect(dialog.getByText('任务发起者')).toBeVisible()
    await expect(dialog.getByText(/^\d.*等待执行$/)).toBeVisible()
    await dialog
        .getByRole('button', { name: '关闭', exact: true })
        .last()
        .click()
    await page.getByRole('button', { name: '终止', exact: true }).click()
    await dialog.getByRole('button', { name: '确定' }).click()
    await expect(
        page.getByRole('cell', { name: '已终止', exact: true })
    ).toBeVisible()
    await page.getByRole('combobox', { name: '任务状态' }).press('Enter')
    await page.getByRole('option', { name: '成功', exact: true }).click()
    await page.getByRole('button', { name: '搜索', exact: true }).click()
    await expect(page.getByText('暂无符合条件的任务')).toBeVisible()
})

for (const readOnly of [true, false]) {
    test(
        readOnly ? '只读权限仅能查看任务' : '重试时携带版本，完成后自动刷新',
        async ({ page }) => {
            await configurationWorkspace(page, readOnly)
            let retried = false,
                waiting = true
            await page.route('**/api/system/task/**', async (route) => {
                const action = new URL(route.request().url()).pathname.endsWith(
                    '/retry'
                )
                if (action) {
                    expect(route.request().postDataJSON()).toEqual({
                        version: 4,
                    })
                    retried = true
                }
                const row = retried
                    ? {
                          ...task,
                          state: waiting ? 'QUEUED' : 'SUCCEEDED',
                          canCancel: waiting,
                          progress: waiting ? 0 : 100,
                          finishedAt: waiting ? null : now,
                      }
                    : {
                          ...task,
                          state: 'FAILED',
                          finishedAt: now,
                          canRetry: true,
                          canCancel: false,
                          version: 4,
                      }
                if (retried && !action) waiting = false
                await route.fulfill({
                    json: {
                        code: 200,
                        msg: '成功',
                        data: action ? row : { items: [row], total: 1 },
                    },
                })
            })
            await page.goto('/system/tasks')
            await expect(
                page.getByRole('cell', { name: '失败', exact: true })
            ).toBeVisible()
            if (readOnly) {
                await expect(
                    page.getByRole('button', { name: /重试|检查目录连接|终止/ })
                ).toHaveCount(0)
                return
            }
            await page
                .getByRole('button', { name: '重试', exact: true })
                .click()
            await page
                .getByRole('dialog')
                .getByRole('button', { name: '确定' })
                .click()
            await expect(
                page.getByRole('cell', { name: '成功', exact: true })
            ).toBeVisible({ timeout: 10000 })
        }
    )
}
