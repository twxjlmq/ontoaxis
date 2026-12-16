<template>
    <ont-management-dialog
        :title="value ? '编辑字典' : parent ? '新增下级' : '新增字典'"
        :description="
            parent
                ? '当前上级为「' + parent.name + '」，同一上级下编码唯一。'
                : '根字典编码保存后不可修改。'
        "
        width="min(94vw, 600px)"
        :busy="busy"
        save-text="保存字典"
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
import { reactive, ref } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElInput,
    ElInputNumber,
    ElSwitch,
    ElSelect,
    ElOption,
} from 'element-plus'
import { OntManagementDialog, OntFormLabel, usePermissions } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    dictionaryPath,
    saveDictionary,
    type Dictionary,
    type DictionaryInput,
} from './api'

defineOptions({ name: 'OntDictionaryEditor' })
const props = defineProps<{
    value: Dictionary | null
    parent: Dictionary | null
    parents: { id: string; label: string }[]
}>()
const emit = defineEmits<{ close: []; saved: [node: Dictionary] }>()
const { canOperate } = usePermissions()
const draft = reactive<DictionaryInput>({
    code: props.value?.code ?? '',
    name: props.value?.name ?? '',
    enabled: props.value?.enabled ?? true,
    sortOrder: props.value?.sortOrder ?? 0,
    parentId: props.parent?.id ?? null,
    remark: props.value?.remark ?? '',
})
const busy = ref(false)
const error = ref('')
function validate() {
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
        !canOperate(dictionaryPath, props.value ? 'update' : 'create')
    )
        return
    error.value = validate()
    if (error.value) return
    busy.value = true
    try {
        const saved = await saveDictionary(props.value?.id, draft)
        emit('saved', saved)
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
