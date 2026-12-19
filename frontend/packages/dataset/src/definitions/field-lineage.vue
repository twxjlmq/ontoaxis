<template>
    <section>
        <header>
            <strong>字段血缘 · V{{ detail.revision }}</strong>
            <el-input
                v-model="q"
                clearable
                aria-label="搜索列或来源"
                placeholder="搜索列或来源" />
            <el-select
                v-model="baseline"
                clearable
                aria-label="对比血缘版本"
                placeholder="选择对比版本"
                :disabled="!others.length"
                @clear="changes = false">
                <el-option
                    v-for="v in others"
                    :key="v.revision"
                    :value="v.revision"
                    :label="'V' + v.revision" />
            </el-select>
            <el-checkbox
                v-if="baseline"
                v-model="changes">
                仅显示差异
            </el-checkbox>
        </header>
        <p v-if="baseline">
            以 V{{ baseline }} 为基准查看 V{{ detail.revision }}
            的差异。按字段名匹配，改名显示为移除和新增。
        </p>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false">
            <el-button
                link
                @click="retry++">
                重试
            </el-button>
        </el-alert>
        <p
            v-else-if="loading"
            role="status">
            正在追溯字段来源…
        </p>
        <template v-else>
            <el-alert
                v-if="incomplete"
                type="warning"
                title="部分来源未知。仅展示已确认的依赖，不能据此排除其他影响。"
                :closable="false" />
            <el-alert
                v-if="impactError"
                type="error"
                :title="'对象属性加载失败。' + impactError"
                :closable="false">
                <el-button
                    link
                    @click="retryImpact++">
                    重试
                </el-button>
            </el-alert>
            <el-alert
                v-if="impacts.length >= 500"
                type="warning"
                title="已达到 500 条对象属性显示上限，影响范围可能不完整。"
                :closable="false" />
            <ont-data-table
                row-key="field"
                :data="visible"
                empty-text="没有符合条件的字段">
                <column
                    label="数据集字段"
                    min-width="158">
                    <template #default="{ row }">
                        <strong>{{ row.field }}</strong>
                        <div v-if="baseline">
                            <el-tag
                                v-for="reason in row.reasons"
                                :key="reason"
                                :type="
                                    reason === '来源未知' ? 'warning' : 'info'
                                ">
                                {{ reason }}
                            </el-tag>
                        </div>
                    </template>
                </column>
                <column
                    v-if="baseline"
                    :label="'基准 V' + baseline"
                    min-width="222">
                    <template #default="{ row }">
                        <field-path
                            v-if="row.before"
                            :trace="row.before" />
                        <span v-else>该版无此字段</span>
                    </template>
                </column>
                <column
                    :label="'来源与处理节点 · V' + detail.revision"
                    min-width="222">
                    <template #default="{ row }">
                        <field-path
                            v-if="row.after"
                            :trace="row.after" />
                        <span v-else>该版无此字段</span>
                    </template>
                </column>
                <column
                    v-if="canImpact"
                    :label="'关联对象属性 · V' + detail.revision"
                    min-width="178">
                    <template #default="{ row }">
                        <span v-if="!row.after">—</span>
                        <span v-else-if="impactLoading">正在加载…</span>
                        <span v-else-if="impactError">未知</span>
                        <template v-else-if="row.properties.length">
                            <div
                                v-for="property in row.properties"
                                :key="property">
                                {{ property }}
                            </div>
                        </template>
                        <span v-else>
                            {{ impacts.length >= 500 ? '未知' : '无可见映射' }}
                        </span>
                    </template>
                </column>
            </ont-data-table>
            <p v-if="canImpact">
                仅显示当前可见且仍绑定 V{{ detail.revision }}
                的对象属性。可在资源血缘图继续核对关联的动作、函数和应用。
            </p>
        </template>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, watch, shallowRef } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCheckbox,
    ElInput,
    ElOption,
    ElSelect,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import { OntDataTable, usePermissions } from '@ontoaxis/ui'
import {
    loadFieldImpact,
    loadFieldTrace,
    errorMessage,
    type FieldImpact,
    type FieldTrace,
    type Detail,
} from './api'
import FieldPath from './field-path.vue'
const { detail } = defineProps<{ detail: Detail }>()
const { can } = usePermissions()
const canImpact = computed(() => can('object:type:read'))
const others = computed(() =>
    detail.versions.filter((v) => v.revision !== detail.revision)
)
const baseline = ref<number>(),
    q = ref(''),
    changes = ref(false)
const retry = ref(0),
    loading = ref(false),
    error = ref('')
const retryImpact = ref(0),
    impactLoading = ref(false),
    impactError = ref('')
const current = shallowRef<FieldTrace[]>([]),
    previous = shallowRef<FieldTrace[]>([]),
    impacts = shallowRef<FieldImpact[]>([])
const incomplete = computed(() =>
    [...current.value, ...previous.value].some((f) => !f.complete)
)
watch(
    [baseline, retry],
    async ([revision], _, cleanup) => {
        const controller = new AbortController()
        cleanup(() => controller.abort())
        const signal = controller.signal
        error.value = ''
        loading.value = true
        previous.value = []
        try {
            const [after, before] = await Promise.all([
                loadFieldTrace(detail.summary.id, detail.revision, signal),
                revision
                    ? loadFieldTrace(detail.summary.id, revision, signal)
                    : [],
            ])
            if (!signal.aborted) {
                current.value = after
                previous.value = before
            }
        } catch (e) {
            if (!signal.aborted) error.value = errorMessage(e)
        } finally {
            if (!signal.aborted) loading.value = false
        }
    },
    { immediate: true }
)
watch(
    [canImpact, retryImpact],
    async ([permitted], _, cleanup) => {
        impacts.value = []
        impactError.value = ''
        if (!permitted) return
        const controller = new AbortController()
        cleanup(() => controller.abort())
        const signal = controller.signal
        impactLoading.value = true
        try {
            const rows = await loadFieldImpact(
                detail.summary.id,
                detail.revision,
                signal
            )
            if (!signal.aborted) impacts.value = rows
        } catch (e) {
            if (!signal.aborted) impactError.value = errorMessage(e)
        } finally {
            if (!signal.aborted) impactLoading.value = false
        }
    },
    { immediate: true }
)
function differences(a?: FieldTrace, b?: FieldTrace) {
    if (!a) return ['新增']
    if (!b) return ['移除']
    const reasons: string[] = []
    if (a.type !== b.type) reasons.push('类型变化')
    if (!a.complete || !b.complete) reasons.push('来源未知')
    else if (
        JSON.stringify([...a.sources].sort()) !==
        JSON.stringify([...b.sources].sort())
    )
        reasons.push('来源变化')
    if (JSON.stringify(a.nodes) !== JSON.stringify(b.nodes))
        reasons.push('路径变化')
    return reasons
}
const rows = computed(() => {
    const afterMap = new Map(current.value.map((f) => [f.field, f]))
    const beforeMap = new Map(previous.value.map((f) => [f.field, f]))
    const mapped = new Map<string, string[]>()
    for (const p of impacts.value) {
        const props = mapped.get(p.field) ?? []
        props.push(p.typeCode + '.' + p.property + ' · V' + p.release)
        mapped.set(p.field, props)
    }
    return [...new Set([...afterMap.keys(), ...beforeMap.keys()])].map(
        (field) => {
            const before = beforeMap.get(field),
                after = afterMap.get(field)
            return {
                field,
                before,
                after,
                reasons: baseline.value ? differences(before, after) : [],
                properties: mapped.get(field) ?? [],
            }
        }
    )
})
const visible = computed(() => {
    const keyword = q.value.trim().toLowerCase()
    return rows.value.filter(
        (row) =>
            (!baseline.value || !changes.value || row.reasons.length) &&
            [
                row.field,
                ...(row.before?.sources ?? []),
                ...(row.after?.sources ?? []),
            ].some((s) => s.toLowerCase().includes(keyword))
    )
})
const Column = ElTableColumn<(typeof rows.value)[number]>
</script>
<style scoped>
header {
    margin-top: 16px;
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
    margin-bottom: 16px;
}
.el-input {
    width: min(220px, 100%);
}
.el-select {
    width: min(160px, 100%);
}
.el-alert {
    margin-bottom: 12px;
}
.el-tag {
    margin: 4px 4px 0 0;
}
p {
    line-height: 1.6;
    color: var(--el-text-color-regular);
}
</style>
