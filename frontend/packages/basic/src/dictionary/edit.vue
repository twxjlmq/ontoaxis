<template>
    <ont-management-dialog
        :title="value ? '编辑字典' : parent ? '新增下级' : '新增字典'"
        :description="
            parent
                ? '当前上级为「' + parent.name + '」，同一上级下编码唯一。'
                : '根字典编码保存后不可修改。'
        "
        width="min(94vw, 960px)"
        :busy="busy"
        save-text="保存字典"
        :save-disabled="loading || !!loadError"
        @save="save"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="busy"
            @submit.prevent="save">
            <h3 class="section-title">当前节点</h3>
            <div class="ont-form-grid">
                <el-form-item
                    label="字典名称"
                    required>
                    <el-input
                        v-model="draft.name"
                        aria-label="字典名称"
                        maxlength="80"
                        placeholder="例如：优先级" />
                </el-form-item>
                <el-form-item
                    label="字典编码"
                    required>
                    <template #label>
                        <ont-form-label
                            label="字典编码"
                            :description="
                                parent
                                    ? '字母或数字开头，可含下划线和短横线。'
                                    : '小写字母开头，可包含小写字母、数字、下划线和短横线。'
                            " />
                    </template>
                    <el-input
                        v-model="draft.code"
                        aria-label="字典编码"
                        :disabled="!!value"
                        maxlength="64"
                        placeholder="例如：priority" />
                </el-form-item>
                <el-form-item label="排序">
                    <el-input-number
                        v-model="draft.sortOrder"
                        aria-label="字典排序"
                        :min="0"
                        :max="100000"
                        :precision="0"
                        :value-on-clear="0" />
                </el-form-item>
                <el-form-item label="启用字典">
                    <el-switch
                        v-model="draft.enabled"
                        aria-label="启用字典" />
                </el-form-item>
            </div>
            <el-form-item
                v-if="parent && value"
                label="上级节点">
                <template #label>
                    <ont-form-label
                        label="上级节点"
                        description="可选择同一字典已加载的节点。若目标未显示，请先在列表中展开对应分支。" />
                </template>
                <el-select
                    v-model="draft.parentId"
                    filterable
                    placeholder="从已展开的同一字典中选择上级">
                    <el-option
                        v-for="option in parents"
                        :key="option.id"
                        :value="option.id"
                        :label="option.label" />
                </el-select>
            </el-form-item>
            <el-form-item label="备注">
                <el-input
                    type="textarea"
                    v-model="draft.remark"
                    maxlength="500"
                    show-word-limit
                    placeholder="填写节点说明（可选）" />
            </el-form-item>
            <section aria-label="子选项">
                <div class="option-heading">
                    <h3 class="section-title">子选项</h3>
                    <el-button
                        v-if="canOperate(dictionaryPath, 'create')"
                        type="primary"
                        plain
                        :disabled="loading || !!loadError"
                        @click="addChild">
                        <template #icon>
                            <ont-icon name="lucide:plus" />
                        </template>
                        添加选项
                    </el-button>
                </div>
                <p class="hint">
                    这里只编辑直接下级。每次最多保存 100
                    条选项变更，已有选项可在树表中删除。
                </p>
                <p
                    v-if="!rows.length && !loadError"
                    class="hint">
                    {{ loading ? '正在加载子选项…' : '暂无子选项' }}
                </p>
                <div
                    v-for="({ item, key }, index) in rows"
                    :key="key"
                    class="option-row">
                    <el-form-item
                        label="选项名称"
                        required>
                        <el-input
                            v-model="item.name"
                            :aria-label="'选项名称 ' + (index + 1)"
                            maxlength="80"
                            placeholder="输入名称" />
                    </el-form-item>
                    <el-form-item
                        label="选项编码"
                        required>
                        <el-input
                            v-model="item.code"
                            :aria-label="'选项编码 ' + (index + 1)"
                            maxlength="64"
                            :disabled="!!item.id"
                            placeholder="字母或数字开头" />
                    </el-form-item>
                    <el-form-item label="排序">
                        <el-input-number
                            v-model="item.sortOrder"
                            :aria-label="'选项排序 ' + (index + 1)"
                            :min="0"
                            :max="100000"
                            :precision="0"
                            :value-on-clear="0"
                            controls-position="right" />
                    </el-form-item>
                    <el-form-item label="启用">
                        <el-switch
                            v-model="item.enabled"
                            :aria-label="'启用选项 ' + (index + 1)" />
                    </el-form-item>
                    <el-form-item label="备注">
                        <el-input
                            v-model="item.remark"
                            :aria-label="'选项备注 ' + (index + 1)"
                            maxlength="500"
                            placeholder="选填" />
                    </el-form-item>
                    <el-button
                        v-if="!item.id"
                        type="danger"
                        link
                        :aria-label="'移除选项 ' + (index + 1)"
                        @click="rows.splice(index, 1)">
                        移除
                    </el-button>
                </div>
                <el-alert
                    v-if="loadError"
                    type="error"
                    :title="loadError"
                    :closable="false" />
                <el-button
                    v-if="more || loadError"
                    :loading="loading"
                    @click="loadChildren">
                    {{ loadError ? '重试' : '加载更多选项' }}
                </el-button>
            </section>
        </el-form>
        <ont-record-details
            v-if="value?.audit"
            :record="value" />
        <template #footer>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false" />
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElSwitch,
    ElSelect,
    ElOption,
} from 'element-plus'
import {
    OntRecordDetails,
    OntIcon,
    OntManagementDialog,
    OntFormLabel,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    dictionaryPath,
    saveDictionary,
    fetchDictionaries,
    type Dictionary,
    type DictionaryInput,
} from './api'

defineOptions({ name: 'OntDictionaryEditor' })
const props = defineProps<{
    value: Dictionary | null
    siblingCount: number
    parent: Dictionary | null
    parents: { id: string; label: string }[]
}>()
const emit = defineEmits<{ close: []; saved: [node: Dictionary] }>()
const { canOperate } = usePermissions()
const draft = reactive<DictionaryInput>({
    code: props.value?.code ?? '',
    name: props.value?.name ?? '',
    enabled: props.value?.enabled ?? true,
    sortOrder: props.value?.sortOrder ?? nextOrder(props.siblingCount),
    parentId: props.parent?.id ?? null,
    remark: props.value?.remark ?? '',
})
const busy = ref(false)
const error = ref('')
type Child = NonNullable<DictionaryInput['children']>[number]
type EditRow = { key: symbol; item: Child; original?: Child }
const rows = ref<EditRow[]>([])
const loading = ref(false)
const loadError = ref('')
const more = ref(false)
let page = 0
let childTotal = 0

function nextOrder(count: number) {
    return Math.min(count + 1, 100000)
}

function addChild() {
    const added = rows.value.filter((row) => !row.original)
    // 移除中间草稿后，跳过仍由其他草稿占用的序号，不修改手动排序。
    const used = new Set(added.map((row) => row.item.sortOrder))
    let sortOrder = nextOrder(childTotal + added.length)
    while (sortOrder < 100000 && used.has(sortOrder)) sortOrder++
    const next = { name: '', code: '', enabled: true, sortOrder, remark: '' }
    const firstSaved = rows.value.findIndex((row) => row.original)
    rows.value.splice(firstSaved < 0 ? rows.value.length : firstSaved, 0, {
        key: Symbol(),
        item: next,
    })
}
async function loadChildren() {
    if (!props.value || loading.value) return
    loading.value = true
    loadError.value = ''
    try {
        const result = await fetchDictionaries('', page + 1, props.value.id)
        for (const {
            id,
            name,
            code,
            sortOrder,
            enabled,
            remark,
        } of result.items) {
            const item = { id, name, code, sortOrder, enabled, remark }
            rows.value.push({ key: Symbol(), item, original: { ...item } })
        }
        page++
        childTotal = result.total
        more.value = page * 20 < childTotal
    } catch (e) {
        loadError.value = failureMessage(e)
    } finally {
        loading.value = false
    }
}
onMounted(() => {
    if (props.value) void loadChildren()
})
function changes() {
    return rows.value
        .filter(
            ({ item, original }) =>
                !original ||
                item.name !== original.name ||
                item.enabled !== original.enabled ||
                item.sortOrder !== original.sortOrder ||
                item.remark !== original.remark
        )
        .map((row) => row.item)
}
function validate() {
    const codes = new Set<string>()
    for (const [i, { item }] of rows.value.entries()) {
        if (
            !item.name.trim() ||
            !/^[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}$/.test(item.code)
        )
            return '请检查第 ' + (i + 1) + ' 个子选项的名称和编码。'
        if (codes.has(item.code)) return '子选项编码“' + item.code + '”重复。'
        codes.add(item.code)
    }
    if (changes().length > 100)
        return '每次最多保存 100 条子选项变更，请分批保存。'

    const pattern = props.parent
        ? /^[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}$/
        : /^[a-z][a-z0-9_-]{0,63}$/
    return pattern.test(draft.code) && draft.name.trim()
        ? ''
        : '请填写名称和有效编码。'
}
async function save() {
    if (
        busy.value ||
        loading.value ||
        !!loadError.value ||
        !canOperate(dictionaryPath, props.value ? 'update' : 'create')
    )
        return
    error.value = validate()
    if (error.value) return
    busy.value = true
    try {
        const saved = await saveDictionary(props.value?.id, {
            ...draft,
            children: changes(),
        })
        emit('saved', saved)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>

<style scoped>
.section-title {
    font-size: var(--el-font-size-medium);
    margin: 0 0 12px;
}
.option-heading {
    display: flex;
    align-items: center;
    justify-content: space-between;
    border-top: 1px solid var(--el-border-color-light);
    padding-top: 16px;
}
.option-heading .section-title {
    margin: 0;
}
.hint {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
    margin: 8px 0 14px;
}
.option-row {
    display: grid;
    grid-template-columns:
        minmax(0, 1fr) minmax(0, 1fr) 110px 52px minmax(0, 1fr)
        44px;
    gap: 0 12px;
    align-items: center;
}
.option-row :deep(.el-input-number) {
    width: 100%;
}
@media (max-width: 800px) {
    .option-row {
        grid-template-columns: repeat(2, minmax(0, 1fr));
        border-top: 1px solid var(--el-border-color-lighter);
        padding-top: 12px;
    }
}
</style>
