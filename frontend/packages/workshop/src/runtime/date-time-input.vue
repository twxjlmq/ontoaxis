<template>
    <div class="ont-time-control">
        <div class="ont-time-tools">
            <el-select-v2
                v-if="config.editable"
                :aria-label="widget.name + '时区'"
                :model-value="zone || 'local'"
                :disabled="disabled || dirty"
                filterable
                :options="zoneOptions"
                @change="zone = $event === 'local' ? '' : $event" />
            <small v-else>{{ zone || localZone }}</small>
            <el-button
                link
                type="primary"
                :disabled="disabled"
                @click="clear">
                清空
            </el-button>
        </div>
        <div
            v-for="(row, i) in inputs"
            :key="i"
            class="ont-time-line"
            role="group"
            :aria-label="row.label">
            <span v-if="range">{{ row.label }}</span>
            <el-date-picker
                v-model="row.day"
                :aria-label="row.label + '日期'"
                style="width: 100%; min-width: 0"
                :placeholder="
                    i
                        ? '结束日期'
                        : widget.control?.placeholder || row.label + '日期'
                "
                value-format="YYYY-MM-DD"
                :clearable="false"
                :disabled="disabled || !clock"
                @change="dirty = true" />
            <el-time-picker
                v-model="row.time"
                :aria-label="row.label + '时间'"
                style="width: 100%; min-width: 0"
                :clearable="false"
                :format="format"
                value-format="HH:mm:ss"
                :disabled="disabled || !clock"
                @change="dirty = true" />
            <el-input
                v-if="config.precision === 'MILLISECOND'"
                class="ont-millis"
                v-model="row.ms"
                inputmode="numeric"
                maxlength="3"
                :aria-label="row.label + '毫秒'"
                :disabled="disabled || !clock"
                @input="dirty = true">
                <template #suffix>ms</template>
            </el-input>
        </div>
        <small
            v-if="error"
            class="ont-error"
            role="alert">
            {{ error }}
        </small>
        <div
            v-if="dirty"
            class="ont-time-actions">
            <el-button
                size="small"
                @click="restore">
                取消
            </el-button>
            <el-button
                size="small"
                type="primary"
                @click="apply">
                应用
            </el-button>
        </div>
    </div>
</template>
<script lang="ts" setup>
import { computed, ref, watch } from 'vue'
import {
    ElButton,
    ElDatePicker,
    ElInput,
    ElSelectV2,
    ElTimePicker,
} from 'element-plus'
import type { Control, Widget } from '../applications/api'
import {
    validInstant,
    clockIn,
    localZone,
    zoneOptions,
} from '../applications/date-value'

const { widget, config, start, end, disabled } = defineProps<{
    widget: Widget
    config: NonNullable<Control['dateTime']>
    start: string
    end: string
    disabled: boolean
}>()
const emit = defineEmits<{ commit: [value: string | string[]] }>()
const range = computed(() => !!widget.control?.range)
const zone = ref(config.zone)
watch(
    () => config.zone,
    (value) => (zone.value = value)
)
const clock = computed(() => clockIn(zone.value))
const format = computed(
    () =>
        (config.hour12 ? 'hh:mm' : 'HH:mm') +
        (config.precision === 'MINUTE' ? '' : ':ss') +
        (config.hour12 ? ' A' : '')
)
const dirty = ref(false)
const error = ref('')
const inputs = ref<ReturnType<typeof endpoint>[]>([])
function endpoint(label: string, raw: string) {
    const wall =
        raw && validInstant(raw) ? clock.value?.display(Date.parse(raw)) : ''
    return {
        label,
        day: wall?.slice(0, 10) || '',
        time: wall?.slice(11, 19) || '00:00:00',
        ms: wall?.slice(20) || '000',
    }
}
function restore() {
    dirty.value = false
    inputs.value = [endpoint(range.value ? '开始' : '选择', start)]
    if (range.value) inputs.value.push(endpoint('结束', end))
    if (!clock.value) error.value = '浏览器不支持该时区，请切换时区'
    else if (!validInstant(start) || (range.value && !validInstant(end)))
        error.value = '请使用带时区的有效日期时间'
    else if (range.value && !!start !== !!end)
        error.value = '请同时设置开始和结束日期时间'
    else if (range.value && Date.parse(start) > Date.parse(end))
        error.value = '结束时间不能早于开始时间'
    else error.value = ''
}
watch(
    [
        () => start,
        () => end,
        range,
        clock,
        () => config.precision,
        () => config.hour12,
    ],
    restore,
    { immediate: true }
)
function clear() {
    emit('commit', range.value ? ['', ''] : '')
    restore()
}
function apply() {
    const formatter = clock.value
    if (!formatter || disabled) return
    const result: string[] = []
    for (const [index, row] of inputs.value.entries()) {
        if (!row.day || !row.time) {
            error.value = '请填写' + row.label + '日期和时间'
            return
        }
        // 修改另一端时，保留该端原始时刻，包括未显示的精度和回拨期间的偏移。
        const initial = index === 0 ? start : end
        if (
            initial &&
            validInstant(initial) &&
            formatter.display(Date.parse(initial)) ===
                row.day + 'T' + row.time + '.' + row.ms
        ) {
            result.push(new Date(initial).toISOString())
            continue
        }
        const time =
            config.precision === 'MINUTE'
                ? row.time.slice(0, 5) + ':00'
                : row.time
        const millis = config.precision === 'MILLISECOND' ? row.ms : '000'
        if (!/^\d{1,3}$/.test(millis)) {
            error.value = '毫秒请输入 0 至 999 的整数'
            return
        }
        const matches = formatter.resolve(
            row.day + 'T' + time + '.' + millis.padStart(3, '0')
        )
        if (matches.length !== 1) {
            error.value =
                row.label +
                '时间在此时区' +
                (matches.length ? '对应两个时刻' : '不存在') +
                '，请重新选择'
            return
        }
        result.push(new Date(matches[0]).toISOString())
    }
    if (range.value && result[0] > result[1]) {
        error.value = '结束时间不能早于开始时间'
        return
    }
    emit('commit', range.value ? result : result[0])
    restore()
}
</script>
<style scoped>
.ont-time-control {
    display: grid;
    gap: 10px;
    grid-template-columns: minmax(0, 1fr);
    container-type: inline-size;
}
.ont-time-tools,
.ont-time-actions,
.ont-time-line {
    display: flex;
    align-items: center;
    gap: 8px;
}
.ont-time-tools {
    justify-content: space-between;
    color: var(--el-text-color-secondary);
}
.ont-time-actions {
    justify-content: flex-end;
}
.ont-time-line > span {
    white-space: nowrap;
    color: var(--el-text-color-regular);
}
.ont-millis {
    flex: 0 1 152px;
    min-width: 84px;
}
@container (width < 460px) {
    .ont-time-line {
        flex-wrap: wrap;
    }
    .ont-time-line > span {
        width: 100%;
    }
}
.ont-error {
    color: var(--el-color-danger);
}
</style>
