<template>
    <el-button
        v-if="allowed && targets.length"
        text
        @click="start">
        <ont-icon name="lucide:list-checks" />
        更新提交条件
    </el-button>
    <el-drawer
        v-if="opened"
        :model-value="true"
        append-to-body
        direction="btt"
        title="更新提交条件"
        size="min(88dvh, 620px)"
        :show-close="!saving"
        :close-on-press-escape="!saving"
        :close-on-click-modal="false"
        @close="close">
        <section class="ont-criteria">
            <p>
                仅修改所选动作的对象属性条件。保留每个动作原有的审批方式、参数和规则。不同对象类型请分批更新。
            </p>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false" />
            <el-skeleton
                v-if="loading"
                animated
                :rows="4" />
            <el-form
                v-else-if="!review && properties.length"
                :disabled="copying"
                class="ont-fields"
                label-position="top">
                <el-form-item label="复制来源动作的条件">
                    <el-select
                        v-model="source"
                        aria-label="来源动作"
                        filterable
                        :disabled="copying"
                        placeholder="可选，选择同类型动作"
                        @change="copy">
                        <el-option
                            v-for="item in sources"
                            :key="item.id"
                            :label="item.name"
                            :value="item.id" />
                    </el-select>
                </el-form-item>
                <el-form-item label="当前对象属性">
                    <el-select
                        v-model="field"
                        aria-label="当前对象属性"
                        filterable
                        :disabled="copying"
                        placeholder="选择属性"
                        @change="editField">
                        <el-option
                            v-for="p in properties"
                            :key="p.code"
                            :label="p.name"
                            :value="p.code" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    v-if="!copying && property"
                    label="必须等于"
                    required>
                    <ont-action-parameter-input
                        :key="property.code"
                        :property="property"
                        v-model="value"
                        @update:model-value="source = ''" />
                </el-form-item>
                <el-button
                    :disabled="copying"
                    @click="clearCondition">
                    移除属性条件
                </el-button>
            </el-form>
            <p v-if="review">
                {{
                    done
                        ? '更新结果'
                        : '请确认以下变更。每个动作独立保存，单项失败不会撤销已保存的变更。'
                }}
            </p>
            <p v-if="review && !done">
                确认后立即发布各动作新版本，固定旧版本的引用不会自动升级。
            </p>
            <ont-data-table
                v-if="!loading"
                :data="rows"
                size="small">
                <column
                    label="动作"
                    min-width="162">
                    <template #default="{ row }">
                        {{ row.node.name }} · V{{ row.node.version }}
                    </template>
                </column>
                <column
                    label="对象类型"
                    min-width="118">
                    <template #default="{ row }">
                        {{ row.action?.typeName || '—' }}
                    </template>
                </column>
                <column
                    label="原提交条件"
                    min-width="180">
                    <template #default="{ row }">{{ previous(row) }}</template>
                </column>
                <column
                    label="新提交条件"
                    min-width="180">
                    <template #default="{ row }">
                        {{
                            review
                                ? review.rows.includes(row)
                                    ? review.label
                                    : '—'
                                : changes(row)
                                  ? proposed
                                  : '—'
                        }}
                    </template>
                </column>
                <column
                    label="审批"
                    width="108">
                    <template #default="{ row }">
                        {{
                            row.action
                                ? row.action.definition.reviewer
                                    ? '需审批'
                                    : '直接提交'
                                : '—'
                        }}
                    </template>
                </column>
                <column
                    label="状态"
                    min-width="200">
                    <template #default="{ row }">
                        <span
                            v-if="row.error"
                            class="ont-failed">
                            {{ row.error }}
                        </span>
                        <span
                            v-else-if="row.version"
                            class="ont-saved">
                            已保存 · V{{ row.version }}
                        </span>
                        <span v-else>
                            {{
                                !proposed
                                    ? '待设置'
                                    : changes(row)
                                      ? '待更新'
                                      : '无变化'
                            }}
                        </span>
                    </template>
                </column>
            </ont-data-table>
        </section>
        <template #footer>
            <el-button
                :disabled="saving"
                @click="close">
                {{ done ? '完成' : '取消' }}
            </el-button>
            <template v-if="!done">
                <el-button
                    v-if="review"
                    :disabled="saving"
                    @click="review = undefined">
                    返回修改
                </el-button>
                <el-button
                    v-if="review"
                    type="primary"
                    :loading="saving"
                    :disabled="!allowed"
                    @click="submit">
                    确认更新
                </el-button>
                <el-button
                    v-else
                    type="primary"
                    :disabled="loading || copying || !pending.length"
                    @click="preview">
                    查看更改（{{ pending.length }}）
                </el-button>
            </template>
        </template>
    </el-drawer>
</template>
<script setup lang="ts">
import {
    computed,
    defineAsyncComponent,
    onScopeDispose,
    ref,
    shallowRef,
    watch,
} from 'vue'
import {
    ElButton,
    ElDrawer,
    ElAlert,
    ElSelect,
    ElOption,
    ElForm,
    ElFormItem,
    ElTableColumn,
    ElSkeleton,
} from 'element-plus'
import {
    OntDataTable,
    OntIcon,
    usePermissions,
    notifyListChange,
} from '@ontoaxis/ui'
import { HttpError, failureMessage } from '@ontoaxis/web'
import type { Action, Property } from '@ontoaxis/object'
import type { Resource } from './api'
import type { Workflow } from './use-workflow'

const OntActionParameterInput = defineAsyncComponent(
    async () => (await import('@ontoaxis/object')).OntActionParameterInput
)
type Row = { node: Resource; action?: Action; error?: string; version?: number }
const Column = ElTableColumn<Row>
const { workflow } = defineProps<{ workflow: Workflow }>()
const emit = defineEmits<{ updated: [] }>()
const { can, canOperate } = usePermissions()
const allowed = computed(
    () =>
        canOperate('/object/actions', 'update') &&
        [
            'object:action:update',
            'object:action:read',
            'object:type:read',
            'object:link:read',
            'object:instance:read',
        ].every(can)
)
const targets = computed(() =>
    workflow.resources.value.filter((n) => n.kind === 'ACTION')
)
const rows = ref<Row[]>([])
const properties = shallowRef<Property[]>([])
const typeId = ref(''),
    source = ref(''),
    field = ref(''),
    value = ref(''),
    error = ref('')
const opened = ref(false),
    loading = ref(false),
    copying = ref(false),
    saving = ref(false),
    done = ref(false),
    removing = ref(false)
const review = shallowRef<{
    rows: Row[]
    label: string
    conditionField: string
    conditionValue: string
}>()
let request: AbortController | undefined
const sources = computed(() =>
    [...workflow.visible.value]
        .map((k) => workflow.graph.value.get(k)?.resource)
        .filter(
            (n): n is Resource =>
                n?.kind === 'ACTION' &&
                n.inputs.some(
                    (i) => i.kind === 'OBJECT' && i.id === typeId.value
                )
        )
)
const property = computed(() =>
    properties.value.find((p) => p.code === field.value)
)
const proposed = computed(() =>
    removing.value
        ? '不限制当前属性值'
        : property.value && value.value.trim()
          ? property.value.name + ' 等于 ' + value.value
          : ''
)
function previous(row: Row) {
    const d = row.action?.definition
    if (!d || d.typeId !== typeId.value || d.effect === 'CREATE') return '—'
    if (!d.conditionField) return '不限制当前属性值'
    const p = properties.value.find((p) => p.code === d.conditionField)
    return p ? p.name + ' 等于 ' + d.conditionValue : '属性不可用'
}
function changes(row: Row) {
    const d = row.action?.definition
    return (
        d &&
        !row.error &&
        proposed.value &&
        (d.conditionField !== field.value || d.conditionValue !== value.value)
    )
}
const pending = computed(() => rows.value.filter(changes))
function preview() {
    if (loading.value || copying.value || review.value || !pending.value.length)
        return
    review.value = {
        rows: [...pending.value],
        label: proposed.value,
        conditionField: field.value,
        conditionValue: value.value,
    }
}
function editField() {
    source.value = value.value = error.value = ''
    removing.value = false
}
function clearCondition() {
    editField()
    field.value = ''
    removing.value = true
}
async function read(node: Resource, signal: AbortSignal) {
    const { fetchAction } = await import('@ontoaxis/object')
    const action = await fetchAction(node.id, 0, signal)
    if (action.id !== node.id || action.version !== node.version)
        throw new Error('stale')
    return action
}
function message(e: unknown) {
    if (
        (e instanceof HttpError && e.status === 409) ||
        (e instanceof Error && e.message === 'stale')
    )
        return '版本已变化，请刷新血缘后重试'
    return failureMessage(e)
}
async function start() {
    if (!allowed.value || opened.value) return
    opened.value = loading.value = true
    review.value = undefined
    done.value = false
    field.value = typeId.value = ''
    editField()
    rows.value = targets.value.map((node) => ({ node }))
    const { signal } = (request = new AbortController())
    try {
        for (const row of rows.value) {
            if (signal.aborted) return
            try {
                const action = await read(row.node, signal)
                if (signal.aborted) return
                row.action = action
                const d = action.definition
                if (d.effect === 'CREATE') row.error = '创建动作没有当前对象'
                else if (typeId.value && d.typeId !== typeId.value)
                    row.error = '对象类型不同，已跳过'
                else typeId.value = d.typeId
            } catch (e) {
                row.error = message(e)
            }
        }
        if (!typeId.value || signal.aborted) return
        const { fetchObjectType } = await import('@ontoaxis/object')
        const type = await fetchObjectType(typeId.value, 0, signal)
        if (signal.aborted) return
        if (type.summary.id !== typeId.value) throw new Error('stale')
        properties.value = type.definition.properties.filter(
            (p) => p.display !== 'HIDDEN'
        )
        if (!properties.value.length) error.value = '当前类型没有可用属性'
        const action =
            rows.value.length === 1 ? rows.value[0].action : undefined
        if (action?.definition.conditionField) fill(action)
    } catch (e) {
        if (!signal.aborted) error.value = message(e)
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
function fill(action: Action) {
    const d = action.definition
    if (
        d.typeId !== typeId.value ||
        d.effect === 'CREATE' ||
        !d.conditionField ||
        !properties.value.some((p) => p.code === d.conditionField)
    ) {
        error.value = '该动作没有可复制的属性条件'
        source.value = ''
        return
    }
    field.value = d.conditionField
    value.value = d.conditionValue
}
async function copy(id: string) {
    const node = sources.value.find((n) => n.id === id)
    if (!node || !request || !allowed.value || copying.value || review.value)
        return
    const { signal } = request
    copying.value = true
    removing.value = false
    error.value = field.value = value.value = ''
    try {
        const action =
            rows.value.find((r) => r.action?.id === id)?.action ??
            (await read(node, signal))
        if (!signal.aborted) fill(action)
    } catch (e) {
        if (!signal.aborted) error.value = message(e)
    } finally {
        if (!signal.aborted) copying.value = false
    }
}
async function submit() {
    if (saving.value || !review.value || done.value || !request) return
    const { signal } = request
    const { rows: selected, conditionField, conditionValue } = review.value
    saving.value = true
    try {
        for (const row of selected) {
            const a = row.action
            if (!a || signal.aborted || !allowed.value) break
            try {
                const { saveAction } = await import('@ontoaxis/object')
                if (signal.aborted || !allowed.value) break
                const result = await saveAction(a.id, {
                    version: a.version,
                    definition: {
                        ...a.definition,
                        conditionField,
                        conditionValue,
                    },
                })
                row.version = result.version
            } catch (e) {
                row.error = message(e)
            }
        }
    } finally {
        saving.value = false
        done.value = true
        if (selected.some((row) => row.version))
            notifyListChange('/object/actions')
    }
}
function close() {
    if (saving.value || !opened.value) return
    request?.abort()
    const changed = rows.value.some((row) => row.version)
    opened.value = copying.value = false
    review.value = undefined
    rows.value = []
    properties.value = []
    editField()
    if (changed) emit('updated')
}
watch(allowed, (ok) => {
    if (!ok) close()
})
onScopeDispose(() => request?.abort())
</script>
<style scoped>
.ont-criteria {
    max-width: 1400px;
    margin: 0 auto;
}
p {
    margin: 0 0 16px;
    color: var(--el-text-color-regular);
}
.ont-fields {
    display: flex;
    gap: 12px;
    align-items: center;
    flex-wrap: wrap;
    margin: 12px 0;
}
.ont-fields .el-form-item {
    flex: 1 1 200px;
    min-width: 0;
}
.ont-failed {
    color: var(--el-color-danger);
}
.ont-saved {
    color: var(--el-color-success);
}
</style>
