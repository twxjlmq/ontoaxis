import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import {
    mkdirSync,
    mkdtempSync,
    readFileSync,
    rmSync,
    writeFileSync,
} from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import test from 'node:test'
import { checkStaged } from './check-staged.mjs'

test('暂存检查隔离工作区源码、跨包引用、未跟踪文件和暂存删除', (t) => {
    for (const key of Object.keys(process.env)) {
        if (key.startsWith('GIT_')) delete process.env[key]
    }
    const repository = mkdtempSync(join(tmpdir(), 'ontoaxis-index-test-'))
    t.after(() => rmSync(repository, { recursive: true, force: true }))
    process.env.GIT_CONFIG_NOSYSTEM = '1'
    process.env.GIT_CONFIG_GLOBAL = join(repository, 'empty.gitconfig')
    function git(...args) {
        return execFileSync('git', args, { cwd: repository, encoding: 'utf8' })
    }
    function write(path, text) {
        const file = join(repository, path)
        mkdirSync(dirname(file), { recursive: true })
        writeFileSync(file, text)
    }
    git('init', '-q')
    git('config', 'core.autocrlf', 'false')
    const app = 'frontend/apps/ontoaxis-web'
    const shared = 'frontend/packages/ui/公共 组件.mjs'
    write(
        'frontend/package.json',
        JSON.stringify({
            name: 'workspace',
            scripts: {
                'typecheck:app': 'node check.mjs',
                'typecheck:e2e': 'node check.mjs',
            },
        })
    )
    write('frontend/check.mjs', "import './packages/ui/公共 组件.mjs'")
    write(
        'frontend/packages/ui/package.json',
        JSON.stringify({
            name: '@ontoaxis/ui',
            exports: './公共 组件.mjs',
        })
    )
    write(
        app + '/package.json',
        JSON.stringify({
            name: '@ontoaxis/app',
            dependencies: { '@ontoaxis/ui': 'workspace:*' },
            scripts: { 'check:chunks': 'node check.mjs' },
        })
    )
    write(
        app + '/check.mjs',
        `
        import { existsSync } from 'node:fs'
        import status from '@ontoaxis/ui'
        if (existsSync('deleted.ts') || existsSync('untracked.ts')) process.exit(2)
        process.exitCode = status
    `
    )
    write(shared, 'export default 0')
    write(app + '/deleted.ts', 'old')
    git('add', 'frontend')
    git(
        '-c',
        'user.name=Test',
        '-c',
        'user.email=test@example.invalid',
        'commit',
        '-qm',
        'baseline'
    )
    git('rm', '-q', '--cached', app + '/deleted.ts')
    write(app + '/untracked.ts', 'untracked')
    write(shared, 'invalid syntax')
    const before = git('write-tree')
    assert.equal(checkStaged(repository), 0)
    assert.equal(git('write-tree'), before)
    assert.equal(
        readFileSync(join(repository, shared), 'utf8'),
        'invalid syntax'
    )

    // 暂存版本让检查失败，工作区已经修好也不能覆盖失败状态。
    write(shared, 'export default 1')
    git('add', shared)
    write(shared, 'export default 0')
    const staged = git('write-tree')
    assert.notEqual(checkStaged(repository, { chunksOnly: true }), 0)
    assert.equal(git('write-tree'), staged)
    assert.equal(
        readFileSync(join(repository, shared), 'utf8'),
        'export default 0'
    )
})
