import { expect, test as base } from '@playwright/test'

export { expect, type Page } from '@playwright/test'

// 监听整个上下文，覆盖从列表新开的设计器和关闭前发生的异常。
export const test = base.extend({
    context: async ({ context }, use) => {
        const problems = new Set<string>()
        context.on('console', (message) => {
            if (message.type() === 'warning') problems.add(message.text())
        })
        context.on('weberror', (event) => {
            problems.add(event.error().message)
        })
        // Chrome 的布局循环只触发窗口 error 事件，不一定会触发 Playwright 的 weberror。
        await context.addInitScript(() => {
            window.addEventListener('error', (event) => {
                if (event.message?.startsWith('ResizeObserver loop')) {
                    console.warn(event.message)
                }
            })
        })
        await use(context)
        expect([...problems], '页面出现控制台警告或未处理异常').toEqual([])
    },
})
