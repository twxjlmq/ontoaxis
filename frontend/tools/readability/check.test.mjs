import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join } from 'node:path'
import { test } from 'node:test'
import { check } from './check.mjs'
import { scanScripts } from './scripts.mjs'
import { inspect } from './rules.mjs'

const javaPath = 'backend/module/src/main/java/Example.java'
const vuePath = 'frontend/apps/example/src/页面 详情.vue'
const scriptPath = 'frontend/packages/example/src/view.ts'
const longId = 'currentSelectedObjectSetIdentifier'.repeat(3)

function scriptResults(source, path = scriptPath) {
    const file = { source, path, facts: [] }
    scanScripts(file)
    return inspect(file.facts)
}

test('Vue 两种脚本按原文件行号定位，忽略模板、注释、字符串和链式调用', () => {
    const source = [
        '<template><button @click="open()">foo()</button></template>',
        '<script lang="ts">',
        'function doSomething() { return "load(); save()" }',
        '</script>',
        '<script setup lang="ts">',
        '// load(); save()',
        'const confirm = () => (save(), notify())',
        'const result = rows.filter(Boolean).map(toOption).sort()',
        'load(); save()',
        '</script>',
    ].join('\n')
    const results = scriptResults(source, vuePath)
    assert.deepEqual(results.map((r) => [r.code, r.line]).sort(), [
        ['LAMBDA', 7],
        ['LINE', 9],
        ['NAME', 3],
    ])
})

test('区分长嵌套、链式调用和短转换，泛称只提示', () => {
    const results = scriptResults(
        [
            'const run = () => display(format(' + longId + '))',
            'const result = display(\n format(\n load(' + longId + ')))',
            'const values = rows.map(x => convert(x))',
            'const title = text.trim().split(",").join(" ")',
        ].join('\n')
    )
    assert.deepEqual(
        results.filter((r) => !r.warning).map((r) => r.code),
        ['ARG']
    )
    assert.deepEqual(
        results
            .filter((r) => r.warning)
            .map((r) => r.code)
            .sort(),
        ['ARG', 'NAME']
    )
})

test('同作用域连续三次纯转发，保留实际计算、分支、循环和不同作用域', () => {
    const source = [
        'function queryUsers(id) { return fetchUsers(id) }',
        'const fetchUsers = id => readUsers(id)',
        'const readUsers = id => lookupUsers(id, false)',
        'function lookupUsers(id, cached) { return db.find(id) }',
        'function retryFetch(id) { return id && queryUsers(id) }',
        'function transform(id) { return queryUsers(id.trim()) }',
        'function recursive() { return recursive() }',
        'class Reader { queryUsers(id) { return this.fetchUsers(id) } }',
    ].join('\n')
    const findings = scriptResults(source)
    assert.equal(findings.length, 1)
    assert.match(
        findings[0].message,
        /queryUsers → fetchUsers → readUsers → lookupUsers/
    )
})

test('长回调只提示一次，声明和赋值同样检查，短链与显式块体可通过', () => {
    const source = [
        'const update = x => display(format(load(' + longId + ')))',
        'const a=first(), b=second()',
        'start = read(); end = read()',
        'const refresh = x => {',
        '    const changes = clean(x)',
        '    return save(changes)',
        '}',
    ].join('\n')
    const findings = scriptResults(source)
    assert.deepEqual(findings.map((r) => r.code).sort(), [
        'LAMBDA',
        'LINE',
        'LINE',
    ])
})

test('无法解析的文件不得静默通过', () => {
    assert.throws(() => scriptResults('const invalid = ;'), /view\.ts:1/)
    assert.throws(
        () => scriptResults('<script setup>', vuePath),
        /页面 详情\.vue/
    )
})

// 在测试进程中隔离 Git 传给钩子的环境，所有写操作仅作用于独立临时仓库。
function repository(t) {
    for (const key of Object.keys(process.env)) {
        if (key.startsWith('GIT_')) delete process.env[key]
    }
    const cwd = mkdtempSync(join(tmpdir(), 'ontoaxis-readability-'))
    t.after(() => rmSync(cwd, { recursive: true, force: true }))
    function git(...args) {
        execFileSync('git', args, { cwd })
    }
    function write(path, source) {
        const name = join(cwd, path)
        mkdirSync(dirname(name), { recursive: true })
        writeFileSync(name, source)
    }
    process.env.GIT_CONFIG_NOSYSTEM = '1'
    process.env.GIT_CONFIG_GLOBAL = join(cwd, 'empty.gitconfig')
    git('init', '-q')
    git('config', 'core.autocrlf', 'false')
    const log = t.mock.method(console, 'log', () => {})
    function scan(staged) {
        log.mock.resetCalls()
        const errors = check(cwd, staged, true)
        const output = log.mock.calls
            .map((c) => c.arguments.join(' '))
            .join('\n')
        return { errors, output }
    }
    return { git, write, scan }
}

test('暂存检查只读取索引，支持部分暂存、中文路径、删除、重命名与生成文件', (t) => {
    const { git, write, scan } = repository(t)
    write(scriptPath, 'function doIt() {}')
    write('example.txt', 'function doSomething() {}')
    git('add', '.')
    git(
        '-c',
        'user.name=test',
        '-c',
        'user.email=test@example.invalid',
        'commit',
        '--no-verify',
        '-qm',
        'fixture'
    )
    const renamed = 'frontend/packages/example/src/renamed.ts'
    git('mv', 'example.txt', renamed)
    git('rm', '-q', scriptPath)
    assert.ok(scan(true).output.includes(renamed + ':1 错误 NAME'))
    git('rm', '-q', '-f', renamed)
    write(vuePath, '<script setup>\nload(); save()\n</script>')
    write(
        'frontend/packages/example/src/api.generated.ts',
        'function doIt() {}'
    )
    write('backend/module/src/test/java/Example.java', 'bad syntax')
    git('add', '.')
    write(vuePath, '<script setup>\nload()\n</script>')
    const staged = scan(true)
    assert.equal(staged.errors, 1)
    assert.ok(staged.output.includes(vuePath + ':2 错误 LINE'))
    assert.equal(scan(false).errors, 0)
    git('add', '.')
    write(vuePath, '<script setup>load(); save()</script>')
    assert.equal(scan(true).errors, 0)
    assert.equal(scan(false).errors, 1)
})

test('Java 重载直达、事务边界、覆盖方法和链式调用，识别多步 lambda 与嵌套入参', (t) => {
    const { git, write, scan } = repository(t)
    write(
        javaPath,
        [
            'class Example {',
            ' int load() { return load(1); }',
            ' int load(int n) { return this.read(n); }',
            ' int read(int n) { return lookup(n); }',
            ' int lookup(int n) { return n+1; }',
            ' @Transactional int boundary() { return load(); }',
            ' @Override public void doIt() { save(); notifyUser(); }',
            ' void handleData() {',
            '   items.stream().map(x -> save(clean(load(x)))).toList();',
            '   items.stream().map(x -> { int y=clean(x); return y; }).toList();',
            '   log(payload.format(' + longId + ').trim());',
            '   display(format(read(' + longId + ')));',
            ' }',
            '}',
        ].join('\n')
    )
    git('add', '.')
    const { errors, output } = scan(true)
    assert.equal(errors, 5, output)
    for (const expected of [
        '2 错误 FORWARD',
        '7 错误 LINE',
        '8 错误 NAME',
        '9 错误 LAMBDA',
        '12 错误 ARG',
    ]) {
        assert.ok(output.includes(javaPath + ':' + expected), output)
    }
    write(javaPath, 'class Bad { int n = ; }')
    assert.throws(() => scan(false), /Example\.java:1/)
})
