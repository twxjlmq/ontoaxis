import {
    computed,
    onBeforeUnmount,
    onMounted,
    ref,
    shallowRef,
    watch,
} from 'vue'
import { ElMessage } from 'element-plus'
import { failureMessage, HttpError } from '@ontoaxis/web'
import {
    evaluate,
    fetchFunction,
    publishFunction,
    saveFunction,
    type Definition,
    type Detail,
    type Result,
} from './api'
import { blank, validate, values } from './operators'

export function useFunction(id: string, onSaved: (id: string) => void) {
    const detail = shallowRef<Detail>()
    const draft = ref<Definition>(blank()),
        release = ref(0)
    const busy = ref(false),
        error = ref(''),
        result = shallowRef<Result>()
    const current = computed(() => detail.value?.summary)
    const latestRelease = ref(0)
    const stored = ref(JSON.stringify(draft.value))
    const dirty = computed(() => JSON.stringify(draft.value) !== stored.value)
    const inputs = ref<Record<string, string>>({})
    const request = new AbortController()
    onBeforeUnmount(() => request.abort())
    onMounted(() => {
        if (id) void load(0)
    })
    watch(
        [draft, inputs],
        () => {
            result.value = undefined
            error.value = ''
        },
        { deep: true }
    )

    function accept(data: Detail) {
        detail.value = data
        latestRelease.value = Math.max(
            latestRelease.value,
            data.summary.release
        )
        draft.value = structuredClone(data.definition)
        stored.value = JSON.stringify(data.definition)
        inputs.value = values(data.definition, inputs.value)
    }

    async function perform(action: () => Promise<void>) {
        if (busy.value) return
        busy.value = true
        error.value = ''
        try {
            await action()
        } catch (e) {
            error.value =
                e instanceof HttpError && e.status === 422
                    ? '请检查输入类型、步骤引用、运算范围和单元测试。试算或执行失败时可在运行历史查看原因。'
                    : failureMessage(e)
        } finally {
            busy.value = false
        }
    }
    function load(version: number) {
        return perform(async () => {
            const data = await fetchFunction(
                current.value?.id ?? id,
                version,
                request.signal
            )
            inputs.value = {}
            accept(data)
            release.value = version
        })
    }
    function save() {
        return perform(async () => {
            error.value = validate(draft.value, false)
            if (error.value) return
            const data = await saveFunction(draft.value, current.value)
            accept(data)
            onSaved(data.summary.id)
            ElMessage.success('草稿已保存')
        })
    }
    function publish() {
        return perform(async () => {
            if (!current.value || dirty.value || release.value) return
            error.value = validate(draft.value, true)
            if (error.value) return
            const published = await publishFunction(current.value)
            accept(published)
            onSaved(current.value.id)
            ElMessage.success('已发布 V' + current.value.release)
        })
    }
    function evaluateFunction(test = false) {
        return perform(async () => {
            result.value = undefined
            error.value = validate(draft.value, true)
            if (error.value || !current.value) return
            const mode = release.value ? 'execute' : test ? 'test' : 'preview'
            const argumentsByName = values(draft.value, inputs.value)
            result.value = await evaluate(
                current.value,
                draft.value,
                argumentsByName,
                mode,
                release.value
            )
        })
    }
    return {
        current,
        draft,
        release,
        latestRelease,
        inputs,
        result,
        error,
        busy,
        dirty,
        load,
        save,
        publish,
        evaluateFunction,
    }
}
