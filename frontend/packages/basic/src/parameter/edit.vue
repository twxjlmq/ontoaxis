<template>
    <ont-management-dialog
        title="编辑系统参数"
        :description="parameter.description"
        :busy="busy"
        save-text="保存参数"
        :save-disabled="!valid"
        @save="save"
        width="min(94vw, 480px)"
        @close="emit('close')">
        <el-form
            label-position="top"
            :disabled="busy"
            @submit.prevent="save">
            <el-form-item
                :label="parameter.name"
                required>
                <el-space wrap>
                    <el-input-number
                        v-model="value"
                        :min="parameter.minimum"
                        :max="parameter.maximum"
                        :step="1"
                        step-strictly
                        :aria-label="parameter.name"
                        placeholder="请输入整数" />
                    <el-button
                        link
                        type="primary"
                        :disabled="busy || value === parameter.defaultValue"
                        @click="value = parameter.defaultValue">
                        <template #icon>
                            <ont-icon name="lucide:rotate-ccw" />
                        </template>
                        恢复默认
                    </el-button>
                </el-space>
                <p class="ont-field-help">
                    允许范围 {{ parameter.minimum }} –
                    {{ parameter.maximum }}，默认值
                    {{ parameter.defaultValue }}。
                </p>
            </el-form-item>
            <el-alert
                v-if="error"
                :title="error"
                type="error"
                show-icon
                :closable="false" />
        </el-form>
        <ont-record-details
            v-if="parameter?.audit"
            :record="parameter" />
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElForm,
    ElFormItem,
    ElButton,
    ElInputNumber,
    ElSpace,
} from 'element-plus'
import {
    OntRecordDetails,
    OntManagementDialog,
    OntIcon,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage, HttpError } from '@ontoaxis/web'
import { updateParameter, parameterPath, type SystemParameter } from './api'
defineOptions({ name: 'OntSystemParameterEditor' })
const props = defineProps<{ parameter: SystemParameter }>()
const emit = defineEmits<{ close: []; saved: [value: SystemParameter] }>()
const { canOperate } = usePermissions()
const value = ref(props.parameter.value)
const error = ref('')
const busy = ref(false)
const valid = computed(
    () =>
        Number.isInteger(value.value) &&
        value.value !== props.parameter.value &&
        canOperate(parameterPath, 'update')
)
async function save() {
    if (!valid.value || busy.value) return
    busy.value = true
    error.value = ''
    try {
        emit('saved', await updateParameter(props.parameter, value.value))
    } catch (e) {
        error.value =
            e instanceof HttpError && e.status === 409
                ? '参数已被其他人修改。请取消编辑，刷新参数后重试。'
                : failureMessage(e)
    } finally {
        busy.value = false
    }
}
</script>
