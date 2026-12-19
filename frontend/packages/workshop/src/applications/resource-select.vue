<template>
    <el-select
        :model-value="selection || undefined"
        :placeholder="'搜索' + label"
        :aria-label="label"
        filterable
        remote
        :remote-method="search"
        :loading="loading"
        :disabled="disabled"
        @visible-change="toggle"
        @change="choose">
        <template #label="{ label: selectedLabel }">
            {{ current || selectedLabel }}
        </template>
        <el-option
            v-if="
                selection &&
                !data?.items.some(
                    (item) => key(item.id, item.version) === selection
                )
            "
            :value="selection"
            :label="current || '正在加载已选资源…'"
            hidden />
        <el-option
            v-for="item in data?.items"
            :key="key(item.id, item.version)"
            :value="key(item.id, item.version)"
            :disabled="item.disabled"
            :label="item.label" />
        <template #empty>
            <el-button
                v-if="error"
                text
                @click="refresh">
                查询失败，重新加载
            </el-button>
            <p v-else>暂无可用的{{ label }}</p>
        </template>
        <template
            v-if="data && data.total > size"
            #footer>
            <el-pagination
                v-model:current-page="page"
                :page-size="size"
                :total="data.total"
                layout="prev,pager,next" />
        </template>
    </el-select>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import { ElButton, ElSelect, ElOption, ElPagination } from 'element-plus'
import { useWorkshopApi } from '../runtime/api'
import { useLoad } from './use-load'
const { kind, typeId, selected, selectedVersion } = defineProps<{
    kind: 'OBJECT_SET' | 'ACTION' | 'FUNCTION'
    typeId?: string
    selected: string
    selectedVersion?: number
    current?: string
    label: string
    disabled?: boolean
}>()
const emit = defineEmits<{
    choose: [id: string, version: number, name: string]
}>()
const api = useWorkshopApi()
const query = ref(''),
    page = ref(1),
    visible = ref(false)
const size = computed(() => (kind === 'OBJECT_SET' ? 50 : 20))
function key(id: string, version?: number) {
    return selectedVersion === undefined ? id : id + '@' + version
}
const selection = computed(() =>
    selected ? key(selected, selectedVersion) : ''
)
function search(q: string) {
    query.value = q
    page.value = 1
}
function toggle(open: boolean) {
    visible.value = open
    if (open) search('')
}
async function options(signal: AbortSignal) {
    const q = query.value,
        p = page.value
    if (kind === 'OBJECT_SET') {
        const r = await api.listTypes(q, p, signal)
        return {
            total: r.total,
            items: r.items.map((a) => ({
                id: a.id,
                name: a.name,
                label: a.name + ' · ' + a.code,
                version: a.publishedVersion,
                disabled: !a.publishedVersion,
            })),
        }
    }
    if (kind === 'ACTION') {
        const r = await api.fetchActions(q, p, signal, typeId)
        return {
            total: r.total,
            items: r.items.map((a) => ({
                id: a.id,
                name: a.definition.name,
                label: a.definition.name + ' · V' + a.version,
                version: a.version,
                disabled:
                    a.definition.status === 'DEPRECATED' ||
                    a.definition.typeId !== typeId,
            })),
        }
    }
    const r = await api.fetchFunctions(q, p, signal)
    return {
        total: r.total,
        items: r.items.map((a) => ({
            id: a.id,
            name: a.name,
            label: a.name + (a.release ? ' · V' + a.release : ' · 未发布'),
            version: a.release,
            disabled: !a.release,
        })),
    }
}
const { data, loading, error, refresh } = useLoad((signal) =>
    visible.value ? options(signal) : undefined
)
function choose(id: string) {
    const selectedOption = data.value?.items.find(
        (o) => key(o.id, o.version) === id
    )
    if (selectedOption && !selectedOption.disabled)
        emit(
            'choose',
            selectedOption.id,
            selectedOption.version,
            selectedOption.name
        )
}
</script>
<style scoped>
p {
    margin: 14px;
    text-align: center;
    color: var(--el-text-color-secondary);
}
</style>
