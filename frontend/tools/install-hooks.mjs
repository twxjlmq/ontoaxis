import { existsSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

// 支持根目录 .git 目录及 worktree 的 .git 文件；不自行初始化仓库。
const root = fileURLToPath(new URL('../../', import.meta.url))
if (process.env.CI || process.env.HUSKY === '0') {
    console.log('跳过 Git hooks 安装：CI 或 HUSKY=0')
} else if (!existsSync(new URL('../../.git', import.meta.url))) {
    console.log(
        '尚未初始化 Git；初始化后执行 pnpm --dir frontend hooks:install'
    )
} else {
    process.chdir(root)
    const { default: husky } = await import('husky')
    const error = husky('.husky')
    if (error) {
        console.error(error)
        process.exitCode = 1
    }
}
