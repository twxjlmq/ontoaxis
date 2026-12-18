<template>
    <el-form-item
        :label="collection ? '评估频率' : '执行频率'"
        required>
        <el-radio-group v-model="t.frequency">
            <el-radio-button
                v-for="(label, key) in frequencies"
                :key="key"
                :value="key">
                {{ label }}
            </el-radio-button>
        </el-radio-group>
    </el-form-item>
    <el-form-item
        v-if="t.frequency === 'INTERVAL'"
        label="间隔（分钟）"
        required>
        <el-input-number
            aria-label="间隔分钟"
            controls-position="right"
            v-model="t.minutes"
            :precision="0"
            :min="1"
            :max="10080" />
        <span>从 UTC 1970-01-01 00:00 起按间隔对齐</span>
    </el-form-item>
    <div
        v-else
        class="ont-timing">
        <el-form-item
            label="星期"
            v-if="t.frequency === 'WEEKLY'"
            required>
            <el-select
                aria-label="星期"
                v-model="t.weekday">
                <el-option
                    v-for="n in 7"
                    :key="n"
                    :value="n"
                    :label="'星期' + '一二三四五六日'[n - 1]" />
            </el-select>
        </el-form-item>
        <el-form-item
            label="时间"
            required>
            <el-time-picker
                v-model="t.time"
                aria-label="执行时间"
                format="HH:mm"
                value-format="HH:mm"
                :clearable="false" />
        </el-form-item>
        <el-form-item
            label="时区"
            required>
            <el-select
                filterable
                v-model="t.zone"
                aria-label="时区">
                <el-option
                    v-for="zone in zones"
                    :key="zone"
                    :value="zone"
                    :label="zone" />
            </el-select>
        </el-form-item>
    </div>
    <el-form-item label="错过时间点时">
        <el-radio-group v-model="t.missed">
            <el-radio
                v-for="(label, key) in missedModes"
                :key="key"
                :value="key">
                {{ label }}
            </el-radio>
        </el-radio-group>
    </el-form-item>
</template>
<script lang="ts" setup>
import {
    ElFormItem,
    ElRadioGroup,
    ElRadioButton,
    ElRadio,
    ElSelect,
    ElOption,
    ElTimePicker,
    ElInputNumber,
} from 'element-plus'
import { frequencies, missedModes, type Schedule } from './api'
defineProps<{ collection: boolean }>()
const t = defineModel<Schedule>({ required: true })
const zones = [
    ...new Set([t.value.zone, 'UTC', ...Intl.supportedValuesOf('timeZone')]),
]
</script>
<style scoped>
.ont-timing {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(168px, 100%), 1fr));
    gap: 0 12px;
}
.ont-timing :deep(.el-date-editor.el-input) {
    width: 100%;
}
span {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    margin-left: 8px;
}
</style>
