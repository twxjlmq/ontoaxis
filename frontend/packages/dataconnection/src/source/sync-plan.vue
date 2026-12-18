<template>
    <el-button
        type="primary"
        :link="!!endpointId"
        @click="open">
        定时同步
    </el-button>
    <ont-management-dialog
        v-if="visible"
        title="定时同步"
        :description="
            (endpointName ? source.name + ' / ' + endpointName : source.name) +
            ' · 首次执行将在一个间隔后开始。修改来源或接口后需重新启用。'
        "
        width="min(94vw, 480px)"
        save-text="保存"
        :save-disabled="!plan || !valid"
        :busy="saving"
        @close="close"
        @save="save">
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <el-form
            v-if="plan"
            label-position="top"
            @submit.prevent="save"
            :disabled="saving">
            <el-alert
                v-if="!available"
                :title="
                    plan.available
                        ? '来源或接口已停用，仅可关闭计划。'
                        : '服务端未启用调度，仅可关闭计划。'
                "
                type="warning"
                :closable="false" />
            <el-form-item label="启用定时同步">
                <el-switch
                    v-model="plan.enabled"
                    aria-label="启用定时同步"
                    :disabled="!available && !plan.enabled" />
            </el-form-item>
            <el-form-item label="同步间隔（分钟）">
                <el-input-number
                    v-model="plan.intervalMinutes"
                    :min="5"
                    :max="43200"
                    :precision="0"
                    :disabled="!plan.enabled" />
            </el-form-item>
            <p>执行状态　{{ plan.outcome }}</p>
            <p v-if="plan.lastRun">上次触发　{{ date(plan.lastRun) }}</p>
            <p v-if="plan.nextRun">原定下次　{{ date(plan.nextRun) }}</p>
            <ont-record-details
                v-if="plan.audit"
                :record="plan" />
        </el-form>
        <p v-else-if="!error">正在读取同步计划…</p>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { computed, ref, onBeforeUnmount, watch } from 'vue'
import {
    ElButton,
    ElAlert,
    ElForm,
    ElFormItem,
    ElInputNumber,
    ElSwitch,
    ElMessage,
} from 'element-plus'
import { OntRecordDetails, OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import {
    getSyncPlan,
    saveSyncPlan,
    sourceDate,
    type Source,
    type SyncPlan,
} from './api'
const {
    source,
    enabled,
    endpointId,
    endpointName,
    endpointVersion = 0,
} = defineProps<{
    source: Source
    enabled: boolean
    endpointId?: string
    endpointName?: string
    endpointVersion?: number
}>()
const visible = ref(false),
    saving = ref(false),
    error = ref('')
const plan = ref<SyncPlan>()
const available = computed(
    () => plan.value?.available && enabled && source.enabled
)
const valid = computed(
    () =>
        plan.value &&
        (!plan.value.enabled ||
            (available.value && Number.isInteger(plan.value.intervalMinutes)))
)
const date = (value: string) => sourceDate.format(new Date(value))
let lastMinutes = 60
watch(() => [source.id, source.version, endpointId, endpointVersion], close)
let controller: AbortController | undefined
function close() {
    controller?.abort()
    visible.value = false
}
onBeforeUnmount(close)
async function open() {
    close()
    visible.value = true
    plan.value = undefined
    error.value = ''
    const current = (controller = new AbortController())
    try {
        const response = await getSyncPlan(
            source.id,
            endpointId,
            endpointVersion,
            current.signal
        )
        if (current.signal.aborted) return
        plan.value = response
        lastMinutes = response.intervalMinutes
    } catch (e) {
        if (!current.signal.aborted) error.value = failureMessage(e)
    }
}
async function save() {
    if (!plan.value || !valid.value || saving.value) return
    saving.value = true
    error.value = ''
    const body = {
        endpointId,
        endpointVersion,
        sourceVersion: source.version,
        intervalMinutes: plan.value.intervalMinutes ?? lastMinutes,
        enabled: plan.value.enabled,
        version: plan.value.version,
    }
    try {
        await saveSyncPlan(source.id, body)
        ElMessage.success(body.enabled ? '定时同步已启用' : '定时同步已关闭')
        close()
    } catch (e) {
        error.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
</script>
