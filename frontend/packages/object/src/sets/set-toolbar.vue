<template>
    <div class="ont-set-bar">
        <saved-set-picker
            :key="generation"
            :type-id="typeId"
            v-model="active"
            @pending="reset"
            @picked="apply"
            @error="failed" />
        <el-button
            v-if="canOperate(explorerPath, 'create')"
            :disabled="disabled"
            @click="start(false)">
            保存为集合
        </el-button>
        <template v-if="active">
            <el-tag
                v-if="!latest"
                type="info">
                历史版本
            </el-tag>
            <el-button
                v-if="
                    active.summary.kind === 'STATIC' &&
                    canOperate(explorerPath, 'update') &&
                    latest
                "
                :disabled="disabled"
                @click="members">
                {{ expanding ? '只看已保存成员' : '添加其他对象' }}
            </el-button>
            <el-button
                v-if="latest && canOperate(explorerPath, 'update')"
                :disabled="disabled"
                @click="start(true)">
                更新集合
            </el-button>
        </template>
        <el-button
            v-if="deletable"
            type="danger"
            text
            @click="remove = true">
            删除集合
        </el-button>
        <el-button
            v-if="ids.length"
            link
            @click="emit('clear')">
            已选 {{ ids.length }} / 200 · 清空
        </el-button>
        <details v-if="active">
            <summary>
                集合信息 · {{ active.summary.name }} · V{{
                    active.summary.version
                }}
            </summary>
            <p>{{ active.summary.description || '未填写说明' }}</p>
            <p v-if="active.summary.kind === 'STATIC'">
                当前可访问 {{ active.ids.length }} 个成员。
            </p>
            <p v-else>按保存的查询条件动态计算，结果随数据变化。</p>
            <ont-record-details :record="active.summary" />
        </details>
        <ont-management-dialog
            v-if="editing"
            :title="updating ? '更新集合' : '保存为集合'"
            :busy="busy"
            :save-disabled="!ready"
            save-text="保存集合"
            @close="editing = false"
            @save="save">
            <el-form
                label-position="top"
                :disabled="busy"
                @submit.prevent>
                <el-form-item
                    label="集合名称"
                    required>
                    <el-input
                        v-model="name"
                        placeholder="输入集合名称"
                        :maxlength="120" />
                </el-form-item>
                <el-form-item
                    label="集合类型"
                    required>
                    <el-radio-group
                        v-model="kind"
                        :disabled="updating">
                        <el-radio-button
                            value="DYNAMIC"
                            :disabled="!dynamicAllowed">
                            动态集合
                        </el-radio-button>
                        <el-radio-button
                            value="STATIC"
                            :disabled="!ids.length">
                            静态集合
                        </el-radio-button>
                    </el-radio-group>
                </el-form-item>
                <el-form-item label="说明">
                    <el-input
                        v-model="description"
                        type="textarea"
                        :rows="3"
                        :maxlength="500"
                        placeholder="描述集合的用途" />
                </el-form-item>
            </el-form>
            <el-alert
                v-if="kind === 'STATIC'"
                :title="
                    ids.length
                        ? '仅保存已勾选的 ' +
                          ids.length +
                          ' 个对象标识，对象属性随数据更新。'
                        : '请返回结果表勾选 1 至 200 个对象。'
                "
                :closable="false"
                type="info" />
            <el-alert
                v-else
                :title="
                    '保存当前检索词、筛选和排序，成员随数据变化。检索词为“' +
                    (query.search || '不限') +
                    '”，已应用 ' +
                    query.filters.length +
                    ' 个筛选。'
                "
                :closable="false"
                type="info" />
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false" />
        </ont-management-dialog>
        <ont-management-dialog
            v-if="remove && deletable"
            title="删除集合"
            save-text="确认删除"
            :busy="busy"
            @close="remove = false"
            @save="erase">
            <p>确认删除“{{ deletable.name }}”？对象实例会保留。</p>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false" />
        </ont-management-dialog>
    </div>
</template>
<script setup lang="ts">
import { ref, computed, shallowRef, watch } from 'vue'
import {
    ElButton,
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElRadioGroup,
    ElRadioButton,
    ElTag,
} from 'element-plus'
import {
    OntManagementDialog,
    OntRecordDetails,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import SavedSetPicker from './saved-set-picker.vue'
import {
    emptyQuery,
    explorerPath,
    deleteSet,
    saveSet,
    type SavedSet,
    type SetSummary,
} from './api'
import type { Query } from '../explorer/api'
const props = defineProps<{
    typeId: string
    query: Query
    ids: string[]
    disabled: boolean
}>()
const emit = defineEmits<{
    apply: [query: Query, ids: string[]]
    pending: []
    failed: []
    clear: []
}>()
const { canOperate } = usePermissions()
const active = shallowRef<SavedSet>()
const unavailable = shallowRef<SetSummary>()
const deletable = computed(() =>
    canOperate(explorerPath, 'delete')
        ? ((latest.value ? active.value?.summary : undefined) ??
          unavailable.value)
        : undefined
)
const generation = ref(0),
    latest = ref(true),
    expanding = ref(false)
const editing = ref(false),
    updating = ref(false),
    remove = ref(false),
    busy = ref(false),
    error = ref('')
const name = ref(''),
    description = ref(''),
    kind = ref<SetSummary['kind']>('DYNAMIC')
const dynamicAllowed = computed(
    () => !props.query.expression?.some((step) => step.ids != null)
)
const ready = computed(
    () =>
        name.value.trim().length > 0 &&
        (kind.value === 'STATIC'
            ? props.ids.length > 0 && props.ids.length <= 200
            : dynamicAllowed.value)
)
watch(remove, () => {
    error.value = ''
})
function reset() {
    unavailable.value = undefined
    emit('pending')
}
function failed(_message: string, summary?: SetSummary) {
    unavailable.value = summary
    emit('failed')
}
function apply(value: SavedSet | undefined, current = true) {
    unavailable.value = undefined
    latest.value = current
    expanding.value = false
    emit('apply', value?.query || emptyQuery(), value?.ids || [])
}
function members() {
    if (!active.value) return
    expanding.value = !expanding.value
    emit(
        'apply',
        expanding.value ? emptyQuery() : active.value.query,
        props.ids
    )
}
function start(update: boolean) {
    const row = update ? active.value?.summary : undefined
    name.value = row?.name || ''
    description.value = row?.description || ''
    kind.value =
        row?.kind ||
        (props.ids.length || !dynamicAllowed.value ? 'STATIC' : 'DYNAMIC')
    updating.value = update
    editing.value = true
    error.value = ''
}
function refresh(value?: SavedSet) {
    generation.value++
    active.value = value
    editing.value = remove.value = false
    apply(value)
}
function describe(e: unknown) {
    return e instanceof HttpError && e.status === 409
        ? '集合名称冲突或版本已更新，请核对名称并重新选择集合。'
        : failureMessage(e)
}
async function save() {
    if (!ready.value || busy.value) return
    const row = updating.value ? active.value?.summary : undefined
    if (updating.value && (!row || !latest.value)) return
    busy.value = true
    error.value = ''
    try {
        const saved = await saveSet(row?.id || '', {
            typeId: props.typeId,
            name: name.value.trim(),
            description: description.value.trim(),
            kind: kind.value,
            version: row?.version || 0,
            query:
                kind.value === 'STATIC'
                    ? emptyQuery()
                    : { ...props.query, page: 1 },
            ids: kind.value === 'STATIC' ? [...props.ids] : [],
        })
        refresh(saved)
    } catch (e) {
        error.value = describe(e)
    } finally {
        busy.value = false
    }
}
async function erase() {
    if (!deletable.value || busy.value) return
    busy.value = true
    try {
        await deleteSet(deletable.value)
        refresh()
    } catch (e) {
        error.value = describe(e)
    } finally {
        busy.value = false
    }
}
</script>
<style scoped>
.ont-set-bar {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
    min-width: 0;
}
.ont-set-bar > .el-button {
    margin: 0;
}
details {
    flex-basis: 100%;
    overflow-wrap: anywhere;
    color: var(--el-text-color-regular);
    font-size: var(--el-font-size-small);
}
summary {
    cursor: pointer;
}
.el-alert + .el-alert {
    margin-top: 8px;
}
</style>
