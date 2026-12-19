import type { Workflow } from './use-workflow'
import type { Arrangement } from './workflow'
export const keys = [
    ['Ctrl / ⌘ + Z、 Y、Shift + Z', '撤销、重做'],
    ['Ctrl / ⌘ + S、C', '保存当前画面、复制资源标识'],
    ['Ctrl / ⌘ + A、I', '全选、反选'],
    ['←、→', '选择直接上游、下游，按住 Shift 选择全部'],
    ['Home、↑', '适应画布'],
    ['Ctrl / ⌘ + Shift + A', '布局全部节点'],
    ['L、Shift + L、Alt + L', '布局、层级、聚类层级'],
    ['G、H、V', '网格、水平、垂直'],
    ['I', '切换 Workshop 分屏'],
    ['Delete、Backspace', '从画布移出'],
    ['Esc', '取消选择、退出演示'],
    ['逗号、句号', '演示时切换画面'],
]
export function hotkey(
    e: KeyboardEvent,
    w: Workflow,
    split: () => void,
    copy: () => void,
    exit: () => void
) {
    if (
        e.defaultPrevented ||
        e.isComposing ||
        e.repeat ||
        document
            .querySelector('[role=dialog]:not([aria-hidden=true])')
            ?.getClientRects().length ||
        (e.target instanceof Element &&
            e.target.closest(
                'input,textarea,select,[contenteditable=true],[role=combobox],[role=menu],[role=dialog]'
            ))
    )
        return
    const key = e.key.toLowerCase(),
        cmd = e.ctrlKey || e.metaKey
    if (key === 'escape') exit()
    else if (w.playing.value >= 0) {
        if (key === ',' || key === '.')
            w.step(w.playing.value + (key === ',' ? -1 : 1))
        else return
    } else if (!w.source.value.size) return
    else if (cmd) {
        switch (key) {
            case 'a':
                if (e.shiftKey) w.layout('hierarchy', true)
                else w.select([...w.visible.value], true)
                break
            case 'i':
                w.select(
                    [...w.visible.value].filter(
                        (k) => !w.selection.value.includes(k)
                    ),
                    true
                )
                break
            case 's':
                w.save()
                break
            case 'z':
                w.undo(e.shiftKey)
                break
            case 'y':
                w.undo(true)
                break
            case 'c':
                if (
                    window.getSelection()?.toString() ||
                    !w.resources.value.length
                )
                    return
                copy()
                break
            default:
                return
        }
    } else if (key === 'arrowleft' || key === 'arrowright')
        w.expand(key === 'arrowleft' ? 'up' : 'down', true, e.shiftKey)
    else if (key === 'arrowup' || key === 'home') w.canvas.value?.fit()
    else if (key === 'delete' || key === 'backspace') w.remove()
    else if (key === 'i') split()
    else {
        const modes: Record<string, Arrangement> = {
            h: 'horizontal',
            v: 'vertical',
            g: 'grid',
            l: e.altKey ? 'cluster' : 'hierarchy',
        }
        if (!Object.hasOwn(modes, key)) return
        w.layout(modes[key])
    }
    e.preventDefault()
}
