<template>
    <ont-management-dialog
        title="编辑元数据"
        description="数据集名称由 Pipeline Builder 的输出节点确定。要重命名，请修改输出节点后重新部署。"
        width="min(96vw,1040px)"
        :busy="saving"
        save-text="保存"
        :save-disabled="!ready"
        @close="emit('close')"
        @save="save">
        <el-form
            label-position="top"
            @submit.prevent>
            <el-form-item label="描述">
                <el-input
                    v-model="form.description"
                    type="textarea"
                    maxlength="1000" />
            </el-form-item>
        </el-form>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <h3>列信息</h3>
        <p>
            为保持既有映射兼容，已设置的单位、时间口径与必填、唯一约束会保留。
        </p>
        <ont-data-table
            :data="form.fields"
            row-key="name"
            max-height="300"
            empty-text="没有可编辑的列">
            <field-column
                label="字段"
                min-width="148"
                show-overflow-tooltip>
                <template #default="{ row, $index }">
                    {{ row.name }}
                    <div class="type">
                        {{ detail.plan.fields[$index]?.type }}
                    </div>
                </template>
            </field-column>
            <field-column
                label="描述"
                min-width="155">
                <template #default="{ row }">
                    <el-input
                        v-model="row.meaning"
                        :aria-label="row.name + ' 描述'"
                        :maxlength="200" />
                </template>
            </field-column>
            <field-column
                label="单位"
                min-width="110">
                <template #default="{ row, $index }">
                    <el-input
                        v-model="row.unit"
                        :disabled="!!detail.fields[$index].unit.trim()"
                        :aria-label="row.name + ' 单位'"
                        :maxlength="40" />
                </template>
            </field-column>
            <field-column
                label="时间口径"
                min-width="135">
                <template #default="{ row, $index }">
                    <el-input
                        v-model="row.timeBasis"
                        :disabled="!!detail.fields[$index].timeBasis.trim()"
                        :aria-label="row.name + ' 时间口径'"
                        :maxlength="100" />
                </template>
            </field-column>
            <field-column
                label="必填"
                width="70">
                <template #default="{ row, $index }">
                    <el-checkbox
                        v-model="row.required"
                        :disabled="!!detail.fields[$index].required"
                        :aria-label="row.name + ' 必填'" />
                </template>
            </field-column>
            <field-column
                label="唯一"
                width="70">
                <template #default="{ row, $index }">
                    <el-checkbox
                        v-model="row.unique"
                        :disabled="!!detail.fields[$index].unique"
                        :aria-label="row.name + ' 唯一'" />
                </template>
            </field-column>
        </ont-data-table>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElInput,
    ElTableColumn,
    ElAlert,
    ElCheckbox,
} from 'element-plus'
import { OntManagementDialog, OntDataTable } from '@ontoaxis/ui'
import { update, errorMessage, type Detail, type Release } from './api'
const { detail } = defineProps<{ detail: Detail }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const form = reactive<Release>({
    name: detail.name,
    grain: detail.grain,
    category: detail.category,
    description: detail.description,
    flowId: detail.plan.flowId,
    release: detail.plan.release,
    version: detail.summary.version,
    fields: detail.fields.map((field) => ({ ...field })),
})
const FieldColumn = ElTableColumn<Release['fields'][number]>
const error = ref(''),
    saving = ref(false)
const ready = computed(
    () =>
        !!form.name.trim() &&
        form.fields.length > 0 &&
        form.fields.every((f) => !!f.meaning.trim())
)
async function save() {
    if (!ready.value || saving.value) return
    saving.value = true
    error.value = ''
    try {
        await update(detail.summary.id, form)
        emit('saved')
    } catch (e) {
        error.value = errorMessage(e)
    } finally {
        saving.value = false
    }
}
</script>
<style scoped>
.type {
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
</style>
