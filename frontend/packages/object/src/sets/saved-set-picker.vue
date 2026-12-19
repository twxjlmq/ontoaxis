<template>
    <div
        v-if="allowed && typeId"
        class="ont-set-picker">
        <resource-select
            :key="typeId"
            :value="current?.id || configured"
            :label="
                current
                    ? caption(current)
                    : configured
                      ? '已配置集合 · V' + version
                      : ''
            "
            placeholder="选择对象集合"
            :query="options"
            @change="choose" />
        <resource-select
            v-if="current"
            :key="current.id + ':' + current.version"
            :value="String(version)"
            :label="'V' + version"
            placeholder="集合版本"
            paged-only
            :query="history"
            @change="switchVersion" />
        <span v-if="loading">正在读取集合…</span>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                @click="read">
                重新读取
            </el-button>
        </el-alert>
    </div>
</template>
<script setup lang="ts">
import {
    computed,
    onScopeDispose,
    ref,
    shallowRef,
    watch,
    onMounted,
} from 'vue'
import { ElAlert, ElButton } from 'element-plus'
import { usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import ResourceSelect from '../actions/resource-select.vue'
import { kinds, listSets, readSet, type SavedSet, type SetSummary } from './api'
const props = defineProps<{
    typeId: string
    initialId?: string
    initialVersion?: number
}>()
const selected = defineModel<SavedSet>()
const emit = defineEmits<{
    picked: [value: SavedSet | undefined, latest: boolean]
    pending: []
    error: [message: string, summary?: SetSummary]
}>()
const { can } = usePermissions()
const allowed = computed(
    () =>
        can('object:set:read') &&
        can('object:type:read') &&
        can('object:instance:read')
)
const current = shallowRef<SetSummary | undefined>(selected.value?.summary)
const configured = ref(props.initialId || '')
const version = ref(current.value?.version || props.initialVersion || 0),
    error = ref(''),
    loading = ref(false)
let active: AbortController | undefined
function caption(row: SetSummary) {
    return row.name + ' · ' + kinds[row.kind]
}
async function options(q: string, page: number, signal: AbortSignal) {
    const data = await listSets(props.typeId, q, page, signal)
    return {
        total: data.total,
        items: data.items.map((row) => ({
            id: row.id,
            name: caption(row),
            row,
        })),
    }
}
async function history(_q: string, page: number, signal: AbortSignal) {
    const id = current.value?.id
    if (!id) throw new Error('No active set')
    const data = await listSets(props.typeId, '', page, signal, id)
    return {
        total: data.total,
        items: data.items.map((row) => ({
            id: String(row.version),
            name: 'V' + row.version + ' · ' + row.name,
            version: row.version,
        })),
    }
}
function choose(item?: { row: SetSummary }) {
    active?.abort()
    configured.value = ''
    current.value = item?.row
    version.value = item?.row.version || 0
    loading.value = false
    error.value = ''
    if (current.value) void read()
    else {
        selected.value = undefined
        emit('picked', undefined, true)
    }
}
function switchVersion(item?: { version: number }) {
    if (!current.value) return
    version.value = item?.version || current.value.version
    void read()
}
async function read() {
    const next = current.value
    const id = next?.id || configured.value
    if (!id || !allowed.value) return
    active?.abort()
    const controller = (active = new AbortController())
    selected.value = undefined
    emit('pending')
    loading.value = true
    error.value = ''
    try {
        const data = await readSet(id, version.value, controller.signal)
        if (controller.signal.aborted) return
        if (data.summary.typeId !== props.typeId)
            throw new Error('Invalid object type')
        if (!next) current.value = data.summary
        selected.value = data
        emit('picked', data, next?.version === version.value)
    } catch (e) {
        if (!controller.signal.aborted) {
            error.value = failureMessage(e)
            emit(
                'error',
                error.value,
                version.value === next?.version ? next : undefined
            )
        }
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
watch(
    () => props.typeId,
    () => choose()
)
watch(allowed, (allow) => {
    if (allow) void read()
    else {
        active?.abort()
        selected.value = undefined
        emit('error', '没有集合读取权限')
    }
})
onMounted(() => {
    if (configured.value && !current.value) void read()
})
onScopeDispose(() => active?.abort())
</script>
<style scoped>
.ont-set-picker {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
    min-width: 0;
    max-width: 100%;
}
.ont-set-picker :deep(.el-select) {
    flex: 1 1 210px;
    width: 220px;
    min-width: 0;
    max-width: 100%;
}
.ont-set-picker :deep(.el-select + .el-select) {
    flex-basis: 132px;
    width: 148px;
}
</style>
