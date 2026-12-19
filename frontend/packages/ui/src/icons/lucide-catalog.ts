import { shallowReactive } from 'vue'
import { base, groups } from 'virtual:ontoaxis-lucide'

const icons = shallowReactive(new Map(Object.entries(base.icons)))
const aliases = new Map(base.aliases)
const requests = new Map<string, Promise<void>>()

/** 同一分块的并发请求共用结果，失败后允许选择器重新加载。 */
function loadGroup(group: (typeof groups)[number]) {
    const pending = requests.get(group.last)
    if (pending) return pending

    const request = group
        .load()
        .then(({ default: entries }) => {
            for (const [name, icon] of Object.entries(entries)) {
                icons.set(name, icon)
            }
        })
        .catch((error) => {
            requests.delete(group.last)
            throw error
        })
    requests.set(group.last, request)
    return request
}

export function loadLucideIcon(name: string) {
    if (icons.has(name) || aliases.has(name)) return
    const group = groups.find(({ last }) => name <= last)
    return group && loadGroup(group)
}

export function getLucideIcon(name: string) {
    const icon = icons.get(aliases.get(name) ?? name)
    if (!icon) return
    return { width: base.width, height: base.height, ...icon }
}

/** 仅打开选择器时补齐目录，保持菜单字段长度限制与后端白名单一致。 */
export async function loadLucideNames() {
    await Promise.all(groups.map(loadGroup))
    return [...icons.keys()]
        .filter((name) => `lucide:${name}`.length <= 40)
        .sort()
}
