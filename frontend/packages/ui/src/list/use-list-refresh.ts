import { onBeforeUnmount } from 'vue'

/** 只通知对应列表重新查询，不在标签页之间传递业务数据或权限。 */
export function notifyListChange(path: string) {
    if (!('BroadcastChannel' in window)) return
    const channel = new BroadcastChannel('ontoaxis:list:' + path)
    channel.postMessage('refresh')
    channel.close()
}

export function useListRefresh(path: string, refresh: () => void) {
    if ('BroadcastChannel' in window) {
        const channel = new BroadcastChannel('ontoaxis:list:' + path)
        channel.onmessage = ({ data }) => {
            if (data === 'refresh') refresh()
        }
        onBeforeUnmount(() => channel.close())
        return
    }
    // 不支持跨标签页通知的浏览器在列表重新可见时刷新。
    function refreshIfVisible() {
        if (document.visibilityState === 'visible') refresh()
    }
    document.addEventListener('visibilitychange', refreshIfVisible)
    onBeforeUnmount(() =>
        document.removeEventListener('visibilitychange', refreshIfVisible)
    )
}
