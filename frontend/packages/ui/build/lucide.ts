import { globSync, readFileSync } from 'node:fs'
import { createRequire } from 'node:module'
import type { IconifyJSON } from '@iconify-json/lucide'

const catalogId = 'virtual:ontoaxis-lucide'
const requireIcons = createRequire(import.meta.url)

/** 收集界面直接引用的图标和仅由服务端菜单提供的常用图标。其余编码仍可按需加载。 */
function collectCommonNames() {
    const names = new Set(['calculator', 'cable', 'git-fork', 'layers'])
    const root = new URL('../../../', import.meta.url)
    const sources = globSync('{apps,packages}/*/src/**/*.{vue,ts}', {
        cwd: root,
    })
    for (const source of sources) {
        const text = readFileSync(new URL(source, root), 'utf8')
        for (const match of text.matchAll(/lucide:([a-z0-9-]+)/g)) {
            names.add(match[1])
        }
    }
    return names
}

/** 从锁定的离线目录生成常用图标和按名称排序的分块，不向浏览器暴露文件系统路径。 */
export function lucideCatalogPlugin() {
    const catalog: IconifyJSON = requireIcons('@iconify-json/lucide/icons.json')
    const commonNames = collectCommonNames()
    // 旧版名称只用于界面回显，不加入菜单可选目录。
    const aliases: [string, string][] = []
    for (const [alias, { parent }] of Object.entries(catalog.aliases ?? {})) {
        if (commonNames.has(alias)) {
            aliases.push([alias, parent])
            commonNames.add(parent)
        }
    }
    const common: IconifyJSON['icons'] = {}
    const other = []
    for (const name of Object.keys(catalog.icons).sort()) {
        if (commonNames.has(name)) common[name] = catalog.icons[name]
        else other.push(name)
    }

    const modules = new Map<string, string>()
    const groups = []
    const groupSize = 300
    for (let start = 0; start < other.length; start += groupSize) {
        const names = other.slice(start, start + groupSize)
        const id = catalogId + '-' + start
        const icons = Object.fromEntries(
            names.map((name) => [name, catalog.icons[name]])
        )
        modules.set(id, 'export default ' + JSON.stringify(icons))
        groups.push(
            `{last: ${JSON.stringify(names.at(-1))}, load: () => import('${id}')}`
        )
    }
    const base = {
        width: catalog.width,
        height: catalog.height,
        icons: common,
        aliases,
    }
    modules.set(
        catalogId,
        `export const base = ${JSON.stringify(base)}
        export const groups = [${groups.join(',')}]`
    )

    return {
        name: 'ontoaxis-lucide',
        resolveId(id: string) {
            if (modules.has(id)) return '\0' + id
        },
        load(id: string) {
            if (id.startsWith('\0')) return modules.get(id.slice(1))
        },
    }
}
