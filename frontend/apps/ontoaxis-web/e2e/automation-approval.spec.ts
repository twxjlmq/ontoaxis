import { test, expect } from '@playwright/test'
import { configurationWorkspace } from './fixtures/configuration'

test('自动化审批展示前级意见，处理后刷新当前审批和执行状态', async ({
    page,
}) => {
    await configurationWorkspace(page, false, true)
    const review = {
        id: 'approval-1',
        runId: 'run-1',
        ruleName: '库存告警',
        release: 3,
        stepName: '逐级复核',
        triggerType: 'OBJECT_SET',
        followingSteps: ['标记库存不足', '发送通知'],
        level: 2,
        levels: 2,
        applicant: '发起人',
        status: 'PENDING',
        canDecide: true,
        executionStatus: 'PENDING',
        createTime: '2026-12-18T01:00:00Z',
        decisions: [
            {
                subject: 'first',
                name: '张经理',
                approve: true,
                comment: '库存已核实',
                decidedAt: '2026-12-18T02:00:00Z',
            },
        ],
    }
    const submissions: unknown[] = []
    await page.route('**/api/automation/**', (route) => {
        const request = route.request()
        const path = new URL(request.url()).pathname
        const reply = (data: unknown) =>
            route.fulfill({ json: { code: 200, msg: '成功', data } })
        if (path === '/api/automation/action-review/list')
            return reply({ items: [], total: 0, page: 1, pageSize: 20 })
        if (path === '/api/automation/approval/list')
            return reply({ items: [review], total: 1, page: 1, pageSize: 20 })
        if (
            path === '/api/automation/approval/approval-1/decide' &&
            request.method() === 'POST'
        ) {
            submissions.push(request.postDataJSON())
            review.status = 'REJECTED'
            review.canDecide = false
            review.executionStatus = 'SKIPPED'
            review.decisions.push({
                subject: 'second',
                name: '李经理',
                approve: false,
                comment: '无需告警',
                decidedAt: '2026-12-18T03:00:00Z',
            })
            return reply(null)
        }
        return route.abort()
    })
    await page.goto('/automation/approvals')
    await page.getByText('自动化审批', { exact: true }).click()
    await expect(page.getByText('逐级复核 · 2/2 级')).toBeVisible()
    await page.getByRole('button', { name: '处理', exact: true }).click()
    const dialog = page.getByRole('dialog')
    await expect(dialog.getByText('对象集合条件')).toBeVisible()
    await expect(dialog.getByText('标记库存不足 → 发送通知')).toBeVisible()
    await expect(dialog.getByText('库存已核实')).toBeVisible()
    const input = dialog.getByRole('textbox')
    await expect(input).toHaveValue('')
    await input.fill('无需告警')
    await dialog.getByRole('button', { name: '拒绝' }).click()
    await expect(page.getByText('已拒绝', { exact: true })).toBeVisible()
    await expect(page.getByText('已跳过', { exact: true })).toBeVisible()
    expect(submissions).toEqual([{ approve: false, comment: '无需告警' }])
    await page.getByRole('button', { name: '详情', exact: true }).click()
    await expect(dialog.getByText('无需告警')).toBeVisible()
    await expect(
        dialog.getByRole('button', { name: '通过', exact: true })
    ).toHaveCount(0)
})
