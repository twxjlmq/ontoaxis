import { onBeforeUnmount, shallowRef, type Ref } from 'vue'

/** 页面内导航复用确认弹窗，刷新和关闭标签页交给浏览器提示。 */
export function useUnsavedChanges(
    dirty: Readonly<Ref<boolean>>,
    busy: Readonly<Ref<boolean>>,
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
) {
    const discard = shallowRef<(confirmed: boolean) => void>()
    async function canLeave() {
        if (busy.value || discard.value) return false
        if (!dirty.value) return true
        return new Promise<boolean>((done) => (discard.value = done))
    }
    function resolve(confirmed: boolean) {
        discard.value?.(confirmed)
        discard.value = undefined
    }
    function beforeUnload(event: BeforeUnloadEvent) {
        if (dirty.value || busy.value) event.preventDefault()
    }
    registerLeaveGuard(canLeave)
    window.addEventListener('beforeunload', beforeUnload)
    onBeforeUnmount(() => {
        window.removeEventListener('beforeunload', beforeUnload)
        resolve(false)
    })
    return { discard, resolve, canLeave }
}
