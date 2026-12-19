<template>
    <div class="ont-summary">
        <div class="ont-item">
            <ont-icon :name="d.schedule ? 'lucide:clock' : 'lucide:workflow'" />
            <div>
                <small>条件 · {{ sources[d.triggerType] }}</small>
                <h4 v-if="d.sourceId">
                    {{ refs.source.data?.name || '等待加载' }} ·
                    {{ events[d.eventKind] }}
                </h4>
                <p v-if="d.operator !== 'ALWAYS'">
                    {{ fieldName(d.field) }} {{ operators[d.operator] }}
                    {{ d.expected }}
                </p>
                <p v-if="d.schedule?.setId">
                    {{
                        savedSet?.summary.name ||
                        (loading ? '正在读取集合' : '集合不可用')
                    }}
                    · V{{ d.schedule.setVersion }}
                    <el-button
                        v-if="error"
                        link
                        type="primary"
                        @click="refresh">
                        重新读取
                    </el-button>
                </p>
                <p v-if="perObject(d) && d.schedule?.memberMode">
                    {{ memberModes[d.schedule.memberMode] }} · 逐对象执行
                </p>
                <p v-else-if="d.triggerType === 'OBJECT_SET' && d.schedule">
                    满足条件的对象数量
                    {{ comparisons[d.schedule.thresholdOperator] }}
                    {{ d.schedule.threshold }}
                </p>
                <p
                    v-if="
                        !perObject(d) &&
                        (d.triggerType === 'OBJECT_SET' ||
                            d.operator !== 'ALWAYS')
                    ">
                    {{ modes[d.matchMode] }}
                </p>
                <p v-if="d.schedule">
                    <template v-if="d.schedule.frequency === 'INTERVAL'">
                        每 {{ d.schedule.minutes }} 分钟
                    </template>
                    <template v-else>
                        {{
                            d.schedule.frequency === 'DAILY'
                                ? '每天'
                                : '每周' +
                                  '一二三四五六日'[d.schedule.weekday - 1]
                        }}
                        {{ d.schedule.time }} · {{ d.schedule.zone }}
                    </template>
                    · {{ missedModes[d.schedule.missed] }}
                </p>
                <p v-if="d.cooldownSeconds">
                    {{ perObject(d) ? '每个对象的冷却窗口' : '冷却窗口' }} ·
                    {{ d.cooldownSeconds }} 秒
                </p>
            </div>
        </div>
        <div
            class="ont-item"
            v-for="(s, i) in d.steps"
            :key="s.key">
            <ont-icon :name="effectIcons[s.kind]" />
            <div>
                <small>
                    步骤 {{ i + 1 }} · {{ effectNames[s.kind]
                    }}{{
                        s.kind === 'ACTION' && refs.action(s)?.data?.review
                            ? ' · 需审批'
                            : ''
                    }}
                </small>
                <h4 v-if="s.name !== effectNames[s.kind]">{{ s.name }}</h4>
                <p v-if="s.condition">
                    仅当 {{ result(s.condition) }} 等于
                    {{ JSON.stringify(s.expected) }} 时执行
                </p>
                <h4 v-if="s.refId">
                    {{
                        (s.kind === 'FUNCTION'
                            ? refs.logic(s)?.data?.name
                            : s.kind === 'AGENT'
                              ? refs.agent(s)?.data?.name
                              : refs.action(s)?.data?.name) || '等待加载'
                    }}
                    · V{{ s.version }}
                </h4>
                <p
                    v-for="(value, key) in s.bindings"
                    :key="key">
                    {{
                        (s.kind === 'ACTION'
                            ? refs
                                  .action(s)
                                  ?.data?.parameters.find((p) => p.code === key)
                                  ?.name
                            : s.kind === 'AGENT'
                              ? refs
                                    .agent(s)
                                    ?.data?.inputs.find(
                                        (item) => item.code === key
                                    )?.name
                              : undefined) ?? key
                    }}
                    ← {{ display(value, s, key) }}
                </p>
                <p v-if="s.kind === 'AGENT'">
                    {{ refs.agent(s)?.data?.model }} ·
                    {{
                        s.agentConfirmed
                            ? '已允许按以上绑定自动外发'
                            : '未确认外发'
                    }}
                    · 每次独立会话
                </p>
                <p v-if="s.requireTrue">仅当函数返回真时继续</p>
                <p v-if="s.text">{{ s.text }}</p>
                <p
                    v-for="(reviewer, n) in s.reviewers"
                    :key="reviewer">
                    第 {{ n + 1 }} 级 · {{ reviewer }}
                </p>
            </div>
        </div>
    </div>
</template>
<script lang="ts" setup>
import { OntIcon } from '@ontoaxis/ui'
import { ElButton } from 'element-plus'
import {
    sources,
    events,
    operators,
    modes,
    comparisons,
    missedModes,
    memberModes,
    effectNames,
    effectIcons,
    type Definition,
    type Step,
} from './api'
import { useSavedSets } from './tools'
import { useQuery } from './use-query'
import {
    eventIdLabel,
    versionLabel,
    perObject,
    isSetBinding,
    setSources,
    type References,
} from './rule-state'
const { refs, d } = defineProps<{ d: Definition; refs: References }>()
const { tools, canRead } = useSavedSets()
const {
    data: savedSet,
    loading,
    error,
    refresh,
} = useQuery((signal) => {
    const schedule = d.schedule
    if (canRead.value && schedule?.setId && schedule.setVersion) {
        return tools?.readSet(schedule.setId, schedule.setVersion, signal)
    }
})
function result(key: string) {
    const i = d.steps.findIndex((s) => s.key === key)
    return i < 0
        ? '未知步骤'
        : '步骤 ' + (i + 1) + '「' + d.steps[i].name + '」的返回值'
}
function fieldName(code: string) {
    return refs.source.data?.fields.find((f) => f.code === code)?.name ?? code
}
function display(value: string, step: Step, code: string) {
    if (isSetBinding(value)) {
        const input = refs
            .logic(step)
            ?.data?.inputs.find((p) => p.code === code)
        if (!input?.typeId || !refs.typeName(input.typeId))
            return '等待加载对象集合'
        const source = setSources(d, refs, input.typeId).find(
            (o) => o.value === value
        )
        return source ? source.label + ' · ' + source.detail : '集合来源已失效'
    }
    if (value.startsWith('$field.')) return fieldName(value.slice(7))
    if (value === '$id') return eventIdLabel(d.eventKind, perObject(d))
    if (value === '$version') return versionLabel(d)
    if (value === '$time') return '计划时间（UTC）'
    if (value === '$count') return '满足条件的对象数量 · 首次取样'
    if (value.startsWith('$step.')) return result(value.slice(6))
    return JSON.stringify(value.startsWith('$$') ? value.slice(1) : value)
}
</script>
<style scoped>
.ont-summary {
    display: grid;
    gap: 18px;
}
.ont-item {
    position: relative;
    border: 1px solid var(--el-border-color);
    border-radius: var(--el-border-radius-base);
    background: var(--el-bg-color);
    padding: 16px;
    display: flex;
    gap: 12px;
    overflow-wrap: anywhere;
}
.ont-item + .ont-item::before {
    content: '';
    position: absolute;
    top: -19px;
    left: 32px;
    height: 18px;
    border-left: 2px solid var(--el-border-color);
}
.ont-item > i {
    background: var(--el-color-primary-light-9);
    color: var(--el-color-primary);
    padding: 8px;
    border-radius: 5px;
    flex-shrink: 0;
    box-sizing: content-box;
    font-size: 17px;
}
h4,
p {
    margin: 5px 0 0;
}
p,
small {
    color: var(--el-text-color-regular);
    font-size: 13px;
}
</style>
