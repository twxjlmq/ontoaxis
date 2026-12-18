<template>
    <el-form
        label-position="top"
        @submit.prevent>
        <el-form-item
            label="触发来源"
            required>
            <el-radio-group
                :model-value="d.triggerType"
                @change="source">
                <el-radio-button value="OBJECT">对象变更</el-radio-button>
                <el-radio-button value="OBJECT_SET">对象集合</el-radio-button>
                <el-radio-button value="DATASET">数据集更新</el-radio-button>
                <el-radio-button value="TIME">定时触发</el-radio-button>
            </el-radio-group>
        </el-form-item>
        <el-form-item
            v-if="d.triggerType !== 'TIME'"
            :label="sources[catalog]"
            required>
            <resource-picker
                :key="d.triggerType"
                :catalog="catalog"
                :selected="d.sourceId"
                :name="refs.source.data?.name"
                :label="sources[catalog]"
                @select="select" />
        </el-form-item>
        <template
            v-if="d.triggerType === 'OBJECT' || d.triggerType === 'OBJECT_SET'">
            <el-form-item
                label="事件"
                v-if="d.triggerType === 'OBJECT'"
                required>
                <el-select
                    v-model="d.eventKind"
                    aria-label="事件">
                    <el-option
                        v-for="[code, label] in objectEvents"
                        :key="code"
                        :label="label"
                        :value="code" />
                </el-select>
            </el-form-item>
            <el-form-item label="属性条件">
                <el-select
                    v-model="d.operator"
                    aria-label="属性条件"
                    @change="resetCondition">
                    <el-option
                        v-for="(label, code) in operators"
                        :key="code"
                        :label="label"
                        :value="code" />
                </el-select>
            </el-form-item>
            <template v-if="d.operator !== 'ALWAYS'">
                <div class="ont-pair">
                    <el-form-item
                        required
                        label="对象属性">
                        <el-select
                            v-model="d.field"
                            aria-label="对象属性"
                            @change="d.expected = ''"
                            filterable
                            placeholder="选择属性">
                            <el-option
                                v-for="f in refs.source.data?.fields"
                                :key="f.code"
                                :value="f.code"
                                :disabled="
                                    d.triggerType === 'OBJECT_SET' &&
                                    !['EQ', 'NE'].includes(d.operator) &&
                                    ['ENUM', 'BOOLEAN', 'REFERENCE'].includes(
                                        f.type
                                    )
                                "
                                :label="f.name + ' · ' + f.code" />
                        </el-select>
                    </el-form-item>
                    <el-form-item label="比较值">
                        <el-select
                            v-if="choices"
                            aria-label="比较值"
                            v-model="d.expected"
                            filterable>
                            <el-option
                                v-for="item in choices"
                                :key="item"
                                :value="item"
                                :label="
                                    field?.type === 'BOOLEAN'
                                        ? item === 'true'
                                            ? '是'
                                            : '否'
                                        : item
                                " />
                        </el-select>
                        <el-input
                            v-else
                            v-model="d.expected"
                            :maxlength="
                                d.triggerType === 'OBJECT_SET' ? 256 : 8192
                            "
                            :type="field?.type === 'DATE' ? 'date' : 'text'"
                            :placeholder="hint" />
                    </el-form-item>
                </div>
            </template>
            <div
                v-if="d.triggerType === 'OBJECT_SET' && d.schedule"
                class="ont-pair">
                <el-form-item
                    label="满足条件的对象数量"
                    required>
                    <el-select
                        aria-label="计数条件"
                        v-model="d.schedule.thresholdOperator">
                        <el-option
                            v-for="(label, value) in comparisons"
                            :key="value"
                            :label="label"
                            :value="value" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    label="阈值"
                    required>
                    <el-input-number
                        v-model="d.schedule.threshold"
                        aria-label="阈值"
                        :min="0"
                        :max="Number.MAX_SAFE_INTEGER"
                        :precision="0"
                        controls-position="right" />
                </el-form-item>
            </div>
            <el-form-item
                v-if="d.triggerType === 'OBJECT_SET' || d.operator !== 'ALWAYS'"
                label="触发方式">
                <el-radio-group v-model="d.matchMode">
                    <el-radio
                        v-for="(label, key) in modes"
                        :key="key"
                        :value="key">
                        {{ label }}
                    </el-radio>
                </el-radio-group>
            </el-form-item>
        </template>
        <el-alert
            v-else-if="d.triggerType === 'DATASET'"
            title="仅在发布新版本时评估，数据预览和源表行变动不会触发。"
            :closable="false"
            type="info"
            show-icon />
        <schedule-fields
            v-if="d.schedule"
            v-model="d.schedule"
            :collection="d.triggerType === 'OBJECT_SET'" />
        <div class="ont-cooldown">
            <el-form-item label="冷却窗口">
                <el-switch
                    aria-label="启用冷却窗口"
                    :model-value="d.cooldownSeconds !== 0"
                    @change="d.cooldownSeconds = $event ? 3600 : 0" />
                <el-input-number
                    v-if="d.cooldownSeconds !== 0"
                    v-model="d.cooldownSeconds"
                    aria-label="冷却秒数"
                    :min="1"
                    :max="2592000"
                    :precision="0"
                    controls-position="right">
                    <template #suffix>秒</template>
                </el-input-number>
            </el-form-item>
            <p>从效果开始执行时计时，窗口内同一自动化的其他触发将跳过。</p>
        </div>
    </el-form>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import ScheduleFields from './schedule-fields.vue'
import {
    ElInputNumber,
    ElSwitch,
    ElForm,
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElRadioButton,
    ElRadioGroup,
    ElRadio,
    ElAlert,
} from 'element-plus'
import {
    sources,
    comparisons,
    events,
    operators,
    modes,
    type Definition,
    type Option,
} from './api'
import type { References } from './rule-state'
import ResourcePicker from './resource-picker.vue'
const { refs } = defineProps<{ refs: References }>()
const d = defineModel<Definition>({ required: true })
const field = computed(() =>
    d.value.triggerType === 'OBJECT_SET'
        ? refs.source.data?.fields.find((f) => f.code === d.value.field)
        : undefined
)
const choices = computed(() =>
    field.value?.type === 'BOOLEAN'
        ? ['true', 'false']
        : field.value?.type === 'ENUM'
          ? field.value.options
          : undefined
)
const hint = computed(() => {
    switch (field.value?.type) {
        case 'DATETIME':
            return '如 2026-01-01T12:00:00Z'
        case 'INTEGER':
            return '输入整数'
        case 'DECIMAL':
            return '输入十进制数'
    }
    return field.value || ['EQ', 'NE'].includes(d.value.operator)
        ? '输入比较文本'
        : '输入十进制数'
})
const catalog = computed(() =>
    d.value.triggerType === 'DATASET' ? 'DATASET' : 'OBJECT'
)
const objectEvents = Object.entries(events).filter(
    ([key]) => !['PUBLISH', 'TIME', 'OBJECT_SET'].includes(key)
)
function source(value: string | number | boolean | undefined) {
    if (
        value !== 'OBJECT' &&
        value !== 'DATASET' &&
        value !== 'TIME' &&
        value !== 'OBJECT_SET'
    )
        return
    d.value.triggerType = value
    d.value.eventKind =
        value === 'OBJECT' ? 'CREATE' : value === 'DATASET' ? 'PUBLISH' : value
    d.value.schedule =
        value === 'TIME' || value === 'OBJECT_SET'
            ? {
                  frequency: 'INTERVAL',
                  minutes: 60,
                  time: '09:00',
                  weekday: 1,
                  zone: 'Asia/Shanghai',
                  missed: 'LATEST',
                  thresholdOperator: 'GTE',
                  threshold: 1,
              }
            : undefined
    d.value.sourceId = ''
    clear()
}
function select(item: Option) {
    d.value.sourceId = item.id
    clear()
}
function clear() {
    d.value.operator = 'ALWAYS'
    resetCondition()
    for (const { bindings } of d.value.steps) {
        for (const [key, value] of Object.entries(bindings)) {
            if (
                value.startsWith('$field.') ||
                value === '$count' ||
                value === '$time'
            )
                delete bindings[key]
        }
    }
}
function resetCondition() {
    if (
        d.value.triggerType === 'OBJECT_SET' &&
        !['EQ', 'NE', 'ALWAYS'].includes(d.value.operator) &&
        ['ENUM', 'BOOLEAN', 'REFERENCE'].includes(field.value?.type ?? '')
    ) {
        d.value.field = ''
        d.value.expected = ''
    }
    if (d.value.operator !== 'ALWAYS') return
    Object.assign(d.value, { field: '', expected: '', matchMode: 'EVERY' })
}
</script>
<style scoped>
.ont-pair {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(210px, 100%), 1fr));
    gap: 0 12px;
}
.ont-cooldown {
    border-top: 1px solid var(--el-border-color-lighter);
    padding-top: 14px;
    margin-top: 14px;
}
.ont-cooldown :deep(.el-form-item__content) {
    gap: 12px;
}
.ont-cooldown .el-form-item {
    margin-bottom: 0;
}
p {
    font-size: 13px;
    color: var(--el-text-color-secondary);
    margin: 6px 0;
}
.ont-pair .el-input-number {
    width: 100%;
}
</style>
