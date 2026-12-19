import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { scanScripts } from './scripts.mjs'
import { inspect } from './rules.mjs'

const root = fileURLToPath(new URL('../../../', import.meta.url))
const maxBuffer = 64 * 1024 * 1024

function isSource(path) {
    if (/\/(?:target|node_modules|dist|__tests__)\//.test(path)) return false
    if (/\.(?:generated|d|test|spec)\.[^.]+$/.test(path)) return false
    return (
        /^backend\/.+\/src\/main\/java\/.+\.java$/.test(path) ||
        /^frontend\/(?:apps|packages)\/[^/]+\/src\/.+\.(?:[cm]?[jt]sx?|vue)$/.test(
            path
        )
    )
}

function git(cwd, args, input) {
    return execFileSync('git', args, { cwd, input, maxBuffer })
}

function workingFiles(cwd) {
    const paths = git(cwd, [
        'ls-files',
        '-z',
        '--cached',
        '--others',
        '--exclude-standard',
    ])
        .toString()
        .split('\0')
    const files = []
    for (const path of new Set(paths)) {
        if (!isSource(path) || !existsSync(join(cwd, path))) continue
        files.push({ path, source: readFileSync(join(cwd, path), 'utf8') })
    }
    return files
}

// 用对象 ID 读取暂存版本。文件名可以包含空格、换行和中文，内容长度按字节计算。
function stagedFiles(cwd) {
    const changes = git(cwd, [
        'diff',
        '--cached',
        '--raw',
        '--no-abbrev',
        '-z',
        '--no-renames',
        '--diff-filter=ACMT',
    ])
        .toString()
        .split('\0')
    const files = []
    for (let i = 0; i + 1 < changes.length; i += 2) {
        const path = changes[i + 1]
        const [, mode, , id] = changes[i].split(' ')
        if (isSource(path) && mode.startsWith('100')) files.push({ path, id })
    }
    if (!files.length) return []
    const ids = files.map((file) => file.id).join('\n')
    const blobs = git(cwd, ['cat-file', '--batch'], ids + '\n')
    let offset = 0
    for (const file of files) {
        const end = blobs.indexOf(10, offset)
        const [id, type, size] = blobs.toString('ascii', offset, end).split(' ')
        if (id !== file.id || type !== 'blob' || !/^\d+$/.test(size))
            throw new Error('无法读取暂存文件 ' + file.path)
        offset = end + 1 + Number(size)
        file.source = blobs.toString('utf8', end + 1, offset)
        offset++
    }
    return files
}

// 一次启动 JDK 解析所有 Java 文件，不加载业务依赖或执行注解处理器。
function scanJava(files) {
    if (!files.length) return
    const java = process.env.JAVA_HOME
        ? join(process.env.JAVA_HOME, 'bin', 'java')
        : 'java'
    const scanner = fileURLToPath(
        new URL('./Readability.java', import.meta.url)
    )
    const input = files
        .map((file) => Buffer.from(file.source).toString('base64') + '\n')
        .join('')
    const output = execFileSync(java, ['-Dfile.encoding=UTF-8', scanner], {
        input,
        maxBuffer,
        encoding: 'utf8',
    })
    for (const record of output.split(/\r?\n/)) {
        if (!record) continue
        const [index, line, rule, ...args] = record.split('\t')
        const file = files[Number(index)]
        if (rule === 'syntax')
            throw new Error(
                file.path +
                    ':' +
                    line +
                    ' Java 语法解析失败，请核对源码和 JDK 版本'
            )
        file.facts.push([Number(line), rule, ...args])
    }
}

export function check(cwd, staged, review) {
    const files = staged ? stagedFiles(cwd) : workingFiles(cwd)
    const java = []
    for (const file of files) {
        file.facts = []
        if (file.path.endsWith('.java')) java.push(file)
        else scanScripts(file)
    }
    scanJava(java)
    let errors = 0
    let warnings = 0
    for (const file of files) {
        for (const { line, code, warning, message } of inspect(file.facts)) {
            if (warning) warnings++
            else errors++
            if (!warning || review || staged)
                console.log(
                    file.path + ':' + line,
                    warning ? '建议' : '错误',
                    code,
                    message
                )
        }
    }
    console.log(
        '可读性检查',
        files.length,
        '个文件，错误',
        errors,
        '项，建议复核',
        warnings,
        '项'
    )
    if (warnings && !review && !staged)
        console.log(
            '运行 pnpm --dir frontend check:readability --review 查看复核位置'
        )
    return errors
}

if (import.meta.main ?? process.argv[1] === fileURLToPath(import.meta.url)) {
    const args = process.argv.slice(2)
    if (args.some((value) => !['--staged', '--review'].includes(value)))
        throw new Error('仅支持 --staged 和 --review')
    if (check(root, args.includes('--staged'), args.includes('--review')))
        process.exitCode = 1
}
