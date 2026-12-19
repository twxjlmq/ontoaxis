import { execFileSync, spawnSync } from 'node:child_process'
import {
    cpSync,
    existsSync,
    globSync,
    mkdirSync,
    mkdtempSync,
    readFileSync,
    realpathSync,
    rmSync,
    symlinkSync,
} from 'node:fs'
import { tmpdir } from 'node:os'
import { dirname, join, sep } from 'node:path'
import { fileURLToPath } from 'node:url'

const root = fileURLToPath(new URL('../../', import.meta.url))

/** 导出完整索引，包含未改动的依赖源码，排除未暂存的修改和新增文件。 */
function exportFrontend(repository, destination) {
    const paths = execFileSync('git', ['ls-files', '-z', '--', 'frontend/'], {
        cwd: repository,
    })
    const prefix = destination.replaceAll(sep, '/') + '/'
    execFileSync(
        'git',
        ['checkout-index', '--prefix=' + prefix, '-z', '--stdin'],
        {
            cwd: repository,
            input: paths,
        }
    )
}

/** 仅复用已安装的外部依赖。直接链接整个 node_modules 会让工作区包指回未暂存的源码。 */
function linkDependencies(source, snapshot) {
    const manifests = globSync(
        ['package.json', '{apps,packages}/*/package.json'],
        {
            cwd: snapshot,
        }
    )
    const packages = new Map()
    for (const path of manifests) {
        const manifest = JSON.parse(readFileSync(join(snapshot, path), 'utf8'))
        packages.set(manifest.name, { directory: dirname(path), manifest })
    }
    for (const { directory, manifest } of packages.values()) {
        const modules = join(directory, 'node_modules')
        const dependencies = {
            ...manifest.dependencies,
            ...manifest.devDependencies,
            ...manifest.peerDependencies,
        }
        for (const [name, version] of Object.entries(dependencies)) {
            if (!/^(?:@[\w.-]+\/)?[\w-][\w.-]*$/.test(name)) {
                throw new Error('无效的依赖名 ' + name)
            }
            const target = join(snapshot, modules, name)
            let origin
            if (version.startsWith('workspace:')) {
                const local = packages.get(name)
                if (!local) throw new Error('暂存区缺少工作区包 ' + name)
                origin = join(snapshot, local.directory)
            } else {
                origin = realpathSync(join(source, modules, name))
            }
            mkdirSync(dirname(target), { recursive: true })
            symlinkSync(origin, target, 'junction')
        }
    }
    const bin = join(source, 'node_modules/.bin')
    if (existsSync(bin))
        cpSync(bin, join(snapshot, 'node_modules/.bin'), { recursive: true })
}

export function checkStaged(repository, { chunksOnly = false } = {}) {
    const changes = execFileSync(
        'git',
        [
            'diff',
            '--cached',
            '--name-only',
            '--no-renames',
            '-z',
            '--',
            'frontend/',
        ],
        { cwd: repository }
    )
    const checks = chunksOnly ? [] : ['typecheck:app', 'typecheck:e2e']
    if (changes.length) checks.push('check:chunks')
    if (!checks.length) {
        console.log('暂存区无前端变更，跳过分块检查。')
        return 0
    }

    const temp = mkdtempSync(join(tmpdir(), 'ontoaxis-staged-'))
    try {
        exportFrontend(repository, temp)
        const frontend = join(temp, 'frontend')
        linkDependencies(join(repository, 'frontend'), frontend)
        // 直接执行暂存的脚本，避免 pnpm 在临时目录中自动安装依赖。
        for (const check of checks) {
            const cwd =
                check === 'check:chunks'
                    ? join(frontend, 'apps/ontoaxis-web')
                    : frontend
            const result = spawnSync(process.execPath, ['--run', check], {
                cwd,
                stdio: 'inherit',
            })
            if (result.error) throw result.error
            if (result.status !== 0) return result.status || 1
        }
        return 0
    } finally {
        rmSync(temp, { recursive: true, force: true, maxRetries: 3 })
    }
}

if (import.meta.main ?? process.argv[1] === fileURLToPath(import.meta.url)) {
    process.exitCode = checkStaged(root, {
        chunksOnly: process.argv.includes('--chunks-only'),
    })
}
