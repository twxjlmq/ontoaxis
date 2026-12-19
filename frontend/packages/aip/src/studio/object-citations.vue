<template>
    <details
        v-if="permitted"
        open>
        <summary>检索到的对象</summary>
        <section
            v-for="group in groups"
            :key="group.name">
            <small>
                {{ group.name }} · 展示 {{ group.items.length }} 个对象
            </small>
            <el-button
                v-for="row in group.items"
                :key="row.typeId + row.id"
                title="查看对象当前版本"
                link
                type="primary"
                @click="open(row)">
                {{ row.title || row.id }}
            </el-button>
        </section>
    </details>
    <ont-management-dialog
        v-if="selected && permitted"
        title="对象详情"
        description="按当前权限读取最新对象数据，本窗口中的详情不会自动发送给模型。"
        @close="close">
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button
                link
                @click="open(selected)">
                重试
            </el-button>
        </el-alert>
        <el-skeleton
            v-else-if="!detail"
            animated />
        <template v-else>
            <strong>
                {{ detail.instance.title || detail.instance.businessKey }}
            </strong>
            <p>
                业务主键 · {{ detail.instance.businessKey }}　对象版本 · V{{
                    detail.instance.version
                }}
            </p>
            <el-descriptions
                :column="1"
                border>
                <el-descriptions-item
                    v-for="p in visible"
                    :key="p.code"
                    :label="p.name">
                    {{ detail.instance.properties[p.code] ?? '—' }}
                </el-descriptions-item>
            </el-descriptions>
        </template>
        <template #footer><el-button @click="close">关闭</el-button></template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, shallowRef, onScopeDispose, watch } from 'vue'
import {
    ElButton,
    ElAlert,
    ElSkeleton,
    ElDescriptions,
    ElDescriptionsItem,
} from 'element-plus'
import { OntManagementDialog, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { useTools } from '../tools/bindings'
import type { Answer } from './run-api'
import { visibleFields } from './visible-fields'
type Citation = Answer['objectCitations'][number]
const props = defineProps<{ rows: Citation[] }>()
const emit = defineEmits<{ select: [row: Citation] }>()
const { can } = usePermissions(),
    tools = useTools()
const permitted = computed(
    () => can('object:type:read') && can('object:instance:read')
)
const groups = computed(() => {
    const result = new Map<string, { name: string; items: Citation[] }>()
    for (const r of props.rows) {
        if (!result.has(r.name)) result.set(r.name, { name: r.name, items: [] })
        const group = result.get(r.name)
        if (
            group &&
            !group.items.some((x) => x.id === r.id && x.typeId === r.typeId)
        )
            group.items.push(r)
    }
    return [...result.values()]
})
const selected = shallowRef<Citation>(),
    error = ref(''),
    detail = shallowRef<Awaited<ReturnType<typeof tools.fetchObject>>>()
const visible = shallowRef<Awaited<ReturnType<typeof visibleFields>>>([])
let controller: AbortController | undefined
async function open(row: Citation) {
    close()
    const active = (controller = new AbortController())
    selected.value = row
    try {
        const [data, fields] = await Promise.all([
            tools.fetchObject(row.typeId, row.id, active.signal),
            visibleFields(tools, row.typeId, active.signal),
        ])
        if (active.signal.aborted) return
        const codes = new Set(
            data.definition.properties
                .filter((p) => p.display !== 'HIDDEN')
                .map((p) => p.code)
        )
        visible.value = fields.filter((p) => codes.has(p.code))
        detail.value = data
        if (data.instance.id === row.id) emit('select', row)
    } catch (e) {
        if (!active.signal.aborted) error.value = failureMessage(e)
    }
}
function close() {
    controller?.abort()
    detail.value = selected.value = undefined
    error.value = ''
}
watch(permitted, close)
onScopeDispose(close)
</script>
<style scoped>
summary {
    cursor: pointer;
}
section {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    margin: 8px 0;
}
small {
    color: var(--el-text-color-secondary);
}
</style>
