import { relative, resolve, sep } from 'node:path'
import { fileURLToPath } from 'node:url'
import spawn from 'cross-spawn'

const root = fileURLToPath(new URL('../../', import.meta.url))
const args = process.argv.slice(2)
const check = args[0] === '--check'
const all = check || args[0] === '--write'
const goal = `spring-javaformat:${check ? 'validate' : 'apply'}`

/** 使用参数数组调用 Maven，避免把文件名当成 shell 命令拼接。 */
function runMaven(extraArgs) {
    const result = spawn.sync(
        'mvn',
        ['-B', '-q', '-f', 'backend/pom.xml', ...extraArgs, goal],
        {
            cwd: root,
            stdio: 'inherit',
        }
    )
    if (result.error) console.error(result.error.message)
    if (result.error || result.status !== 0) process.exit(result.status || 1)
}

if (all) {
    runMaven([])
} else {
    if (args.length === 0)
        throw new Error('需要文件列表，或指定 --write / --check')
    const modules = new Map()
    for (const file of args) {
        const path = relative(root, resolve(file)).split(sep).join('/')
        const match =
            /^backend\/([^/]+(?:\/[^/]+)?)\/src\/(main|test)\/java\/(.+\.java)$/.exec(
                path
            )
        if (!match || !/^[\w/-]+\.java$/.test(match[3])) {
            throw new Error(`不支持的 Java 源码路径：${path}`)
        }
        const includes = modules.get(match[1]) || new Set()
        includes.add(match[3])
        modules.set(match[1], includes)
    }
    // 按模块和源码根相对路径筛选，避免同名类导致无关源码被格式化。
    for (const [module, includes] of modules) {
        runMaven([
            '-pl',
            module,
            `-Dspring-javaformat.includes=${[...includes].join(',')}`,
        ])
    }
}
