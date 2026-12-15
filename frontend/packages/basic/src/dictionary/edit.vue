<template>
    <ont-management-dialog
        :title="value ? '编辑字典' : '新增字典'"
        description="编码保存后不可修改。上级留空表示一级选项。"
        width="min(94vw, 960px)"
        :busy="busy"
        save-text="保存字典"
        :save-disabled="!limit"
        @save="save"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="busy"
            @submit.prevent="save">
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
                            description="小写字母开头，可包含小写字母、数字、下划线和短横线。" />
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
            <el-card header-class="ont-dialog-section-heading">
                <template #header>
                    <h3>
                        字典项
                        <small v-if="limit">
                            （{{ draft.items.length }} / {{ limit }}）
                        </small>
                    </h3>
                    <el-button
                        type="primary"
                        plain
                        :disabled="draft.items.length >= limit"
                        @click="addItem">
                        <template #icon>
                            <ont-icon name="lucide:circle-plus" />
                        </template>
                        添加选项
                    </el-button>
                </template>
                <el-button
                    v-if="loadFailed"
                    @click="loadSettings">
                    <template #icon>
                        <ont-icon name="lucide:rotate-cw" />
                    </template>
                    重新加载
                </el-button>
                <el-empty
                    v-else-if="!draft.items.length"
                    description="还没有选项，可先保存字典"
                    :image-size="64" />
                <div
                    v-for="(item, i) in pageItems"
                    :key="rowKeys[start + i]"
                    class="ont-dictionary-item">
                    <el-form-item
                        label="选项名称"
                        required>
                        <el-input
                            v-model="item.name"
                            :aria-label="`选项名称 ${start + i + 1}`"
                            maxlength="80"
                            placeholder="例如：高" />
                    </el-form-item>
                    <el-form-item
                        label="选项编码"
                        required>
                        <el-input
                            v-model="item.code"
                            :aria-label="`选项编码 ${start + i + 1}`"
                            :disabled="!!item.id || hasChildren(item)"
                            maxlength="64"
                            placeholder="例如：high" />
                    </el-form-item>
                    <el-form-item label="上级选项">
                        <el-tree-select
                            v-model="item.parentCode"
                            :aria-label="`上级选项 ${start + i + 1}`"
                            :data="itemTree(draft.items, item)"
                            node-key="code"
                            :props="{ label: 'name' }"
                            check-strictly
                            filterable
                            clearable
                            :value-on-clear="null"
                            placeholder="一级选项" />
                    </el-form-item>
                    <el-form-item label="排序">
                        <el-input-number
                            v-model="item.sortOrder"
                            :aria-label="`选项排序 ${start + i + 1}`"
                            class="ont-field-control"
                            :min="0"
                            :max="100000"
                            :precision="0"
                            :value-on-clear="0"
                            controls-position="right" />
                    </el-form-item>
                    <el-form-item label="启用">
                        <el-switch
                            v-model="item.enabled"
                            :aria-label="`启用选项 ${start + i + 1}`" />
                    </el-form-item>
                    <el-form-item label="操作">
                        <el-button
                            link
                            type="danger"
                            :disabled="!limit || hasChildren(item)"
                            :aria-label="`移除选项 ${start + i + 1}`"
                            @click="removeItem(start + i)">
                            <template #icon>
                                <ont-icon name="lucide:circle-minus" />
                            </template>
                            移除
                        </el-button>
                    </el-form-item>
                </div>
                <el-pagination
                    v-if="draft.items.length > pageSize"
                    v-model:current-page="page"
                    :total="draft.items.length"
                    :page-size="pageSize"
                    layout="prev, pager, next"
                    :pager-count="5"
                    size="small" />
            </el-card>
        </el-form>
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
import { computed, onMounted, reactive, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElCard,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElSwitch,
    ElTreeSelect,
    ElEmpty,
    ElPagination,
} from 'element-plus'
import {
    OntManagementDialog,
    OntIcon,
    OntFormLabel,
    usePermissions,
} from '@ontoaxis/ui'
import { itemTree } from './tree'
import { failureMessage } from '@ontoaxis/web'
import {
    dictionaryPath,
    fetchItemLimit,
    saveDictionary,
    type Dictionary,
    type DictionaryInput,
} from './api'

defineOptions({ name: 'OntDictionaryEditor' })
const props = defineProps<{ value: Dictionary | null }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const { canOperate } = usePermissions()
const draft = reactive<DictionaryInput>({
    code: props.value?.code ?? '',
    name: props.value?.name ?? '',
    enabled: props.value?.enabled ?? true,
    sortOrder: props.value?.sortOrder ?? 0,
    version: props.value?.version,
    items: props.value?.items.map((item) => ({ ...item })) ?? [],
})
const rowKeys = ref(draft.items.map(() => Symbol()))
const pageSize = 5
const page = ref(1)
const start = computed(() => (page.value - 1) * pageSize)
const pageItems = computed(() =>
    draft.items.slice(start.value, start.value + pageSize)
)
const limit = ref(0)

const loadFailed = ref(false)
const busy = ref(false)
const error = ref('')
async function loadSettings() {
    loadFailed.value = false
    error.value = ''
    try {
        limit.value = await fetchItemLimit()
    } catch (e) {
        loadFailed.value = true
        error.value = failureMessage(e)
    }
}
type Item = DictionaryInput['items'][number]
function hasChildren(item: Item) {
    return (
        !!item.code &&
        draft.items.some((child) => child.parentCode === item.code)
    )
}
function addItem() {
    if (draft.items.length >= limit.value) return
    rowKeys.value.push(Symbol())
    draft.items.push({
        code: '',
        name: '',
        sortOrder: draft.items.length + 1,
        enabled: true,
    })
    page.value = Math.ceil(draft.items.length / pageSize)
}
function removeItem(index: number) {
    rowKeys.value.splice(index, 1)
    draft.items.splice(index, 1)
    page.value = Math.min(
        page.value,
        Math.max(1, Math.ceil(draft.items.length / pageSize))
    )
}
function validate() {
    if (!/^[a-z][a-z0-9_-]{0,63}$/.test(draft.code) || !draft.name.trim())
        return '请填写字典名称和以小写字母开头的有效编码。'
    const codes = new Set<string>()
    for (const [i, item] of draft.items.entries()) {
        if (
            !item.name.trim() ||
            !/^[a-zA-Z0-9][a-zA-Z0-9_-]{0,63}$/.test(item.code) ||
            codes.has(item.code)
        ) {
            page.value = Math.floor(i / pageSize) + 1
            return codes.has(item.code)
                ? `选项编码“${item.code}”重复。`
                : `请检查第 ${i + 1} 项的名称和编码。编码以字母或数字开头，可含下划线和短横线。`
        }
        codes.add(item.code)
    }
    return ''
}
async function save() {
    if (
        busy.value ||
        !limit.value ||
        !canOperate(dictionaryPath, props.value ? 'update' : 'create')
    )
        return
    error.value = validate()
    if (error.value) return
    busy.value = true
    try {
        await saveDictionary(props.value?.id, draft)
        emit('saved')
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
onMounted(loadSettings)
</script>
<style scoped>
.ont-dictionary-item {
    display: grid;
    grid-template-columns:
        minmax(0, 1fr) minmax(0, 1fr) minmax(0, 1fr)
        102px 46px auto;
    gap: 0 14px;
    align-items: end;
}
.ont-dictionary-item + .ont-dictionary-item {
    border-top: 1px solid var(--el-border-color-lighter);
    padding-top: 14px;
}
@media (max-width: 840px) {
    .ont-dictionary-item {
        grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
        padding-bottom: 12px;
    }
}
</style>
