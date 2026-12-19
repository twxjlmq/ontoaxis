<template>
    <section class="ont-schedule">
        <strong>
            <ont-icon name="lucide:clock" />
            定时同步
        </strong>
        <template v-if="schedule">
            <span v-if="schedule.intervalMinutes">
                每 {{ schedule.intervalMinutes }} 分钟 · V{{ schedule.release }}
                · 全量
            </span>
            <span v-else>已关闭</span>
            <span v-if="schedule.nextRun">
                下次执行 {{ date.format(new Date(schedule.nextRun)) }}
            </span>
            <span v-if="schedule.lastResult">
                最近结果 {{ schedule.lastResult }}
            </span>
            <el-button
                v-if="editable"
                type="primary"
                link
                @click="open">
                设置
            </el-button>
        </template>
        <span
            v-else-if="error"
            role="alert">
            {{ error }}
            <el-button
                link
                type="primary"
                @click="load">
                重试
            </el-button>
        </span>
        <span v-else>加载中…</span>
        <ont-management-dialog
            v-if="show && editable && schedule"
            title="定时同步"
            :description="
                '按对象类型 V' +
                release +
                ' 执行全量同步，成功后清空增量进度。更改映射后请重新检查计划。'
            "
            save-text="保存"
            :busy="saving"
            :save-disabled="enabled && !valid"
            @save="save"
            @close="show = false">
            <el-form
                label-position="top"
                @submit.prevent>
                <el-form-item label="启用定时同步">
                    <el-switch v-model="enabled" />
                </el-form-item>
                <el-form-item
                    v-if="enabled"
                    label="执行间隔（分钟）"
                    required>
                    <el-input-number
                        v-model="interval"
                        :min="15"
                        :max="10080"
                        :precision="0"
                        placeholder="15 到 10080" />
                </el-form-item>
            </el-form>
            <el-alert
                v-if="saveError"
                type="error"
                :title="saveError"
                :closable="false" />
        </ont-management-dialog>
    </section>
</template>
<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import {
    ElForm,
    ElFormItem,
    ElInputNumber,
    ElSwitch,
    ElButton,
    ElAlert,
} from 'element-plus'
import { OntIcon, OntManagementDialog } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { date } from '../types/api'
import { fetchSchedule, saveSchedule, type Schedule } from './api'
const { typeId, release, editable } = defineProps<{
    typeId: string
    release: number
    editable: boolean
}>()
const schedule = ref<Schedule>(),
    error = ref(''),
    saveError = ref(''),
    show = ref(false)
const saving = ref(false),
    enabled = ref(false),
    interval = ref(60)
const valid = computed(
    () =>
        Number.isInteger(interval.value) &&
        interval.value >= 15 &&
        interval.value <= 10080
)
const controller = new AbortController()
async function load() {
    error.value = ''
    try {
        schedule.value = await fetchSchedule(typeId, controller.signal)
    } catch (e) {
        error.value = failureMessage(e)
    }
}
function open() {
    enabled.value = !!schedule.value?.intervalMinutes
    interval.value = schedule.value?.intervalMinutes || 60
    saveError.value = ''
    show.value = true
}
async function save() {
    if (
        !schedule.value ||
        !editable ||
        saving.value ||
        (enabled.value && !valid.value)
    )
        return
    saving.value = true
    saveError.value = ''
    try {
        schedule.value = await saveSchedule(typeId, {
            version: schedule.value.version,
            release,
            intervalMinutes: enabled.value ? interval.value : 0,
        })
        show.value = false
    } catch (e) {
        saveError.value = failureMessage(e)
    } finally {
        saving.value = false
    }
}
onMounted(load)
onBeforeUnmount(() => controller.abort())
</script>
<style scoped>
.ont-schedule {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 12px;
    padding: 14px;
    background: var(--el-fill-color-light);
    border-radius: var(--el-border-radius-base);
}
span {
    color: var(--el-text-color-regular);
}
</style>
