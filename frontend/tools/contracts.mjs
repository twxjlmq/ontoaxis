import { readFile, writeFile } from 'node:fs/promises'
import { fileURLToPath } from 'node:url'
import spawn from 'cross-spawn'
import openapiTS, { astToString } from 'openapi-typescript'

const root = fileURLToPath(new URL('../../', import.meta.url))
const mode = process.argv[2]
if (!['--update', '--check'].includes(mode)) {
    throw new Error('指定 --update 更新契约，或 --check 只检查一致性')
}
const update = mode === '--update'
// 参数数组交给跨平台进程调用器，不拼接 shell；测试配置不连接数据库或身份平台。
const result = spawn.sync(
    'mvn',
    [
        '-B',
        '-q',
        '-f',
        'backend/pom.xml',
        '-Dtest=OpenApiContractTest',
        '-Dsurefire.failIfNoSpecifiedTests=false',
        ...(update ? ['-Dontoaxis.openapi.update=true'] : []),
        'test',
    ],
    { cwd: root, stdio: 'inherit' }
)
if (result.error) console.error(result.error.message)
if (result.error || result.status !== 0) process.exit(result.status || 1)

for (const group of ['session', 'management']) {
    const schema = new URL(
        `../../docs/contracts/${group}.openapi.json`,
        import.meta.url
    )
    const output = new URL(
        `../packages/contract/src/${group}.generated.ts`,
        import.meta.url
    )
    const generated =
        '/**\n * Generated from Controller OpenAPI by openapi-typescript.\n * Do not edit directly; run pnpm generate:contract.\n */\n\n' +
        astToString(await openapiTS(schema))
    if (update) {
        await writeFile(output, generated, 'utf8')
    } else if (
        (await readFile(output, 'utf8')).replaceAll('\r\n', '\n') !== generated
    ) {
        throw new Error(
            `${group} TypeScript 契约已过期，请运行 pnpm generate:contract`
        )
    }
}
console.log(
    update
        ? 'OpenAPI 与 TypeScript 契约已更新'
        : 'OpenAPI 与 TypeScript 契约一致'
)
