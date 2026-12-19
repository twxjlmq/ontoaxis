<template>
    <ont-management-dialog
        :title="initial ? '编辑安全规则' : '添加安全规则'"
        width="min(960px,96vw)"
        save-text="应用更改"
        @close="emit('close')"
        @save="apply">
        <el-form
            label-position="top"
            @submit.prevent>
            <div class="ont-fields">
                <el-form-item
                    label="规则名称"
                    required>
                    <el-input
                        v-model="rule.name"
                        maxlength="50"
                        placeholder="例如，本部门客户"
                        aria-label="规则名称" />
                </el-form-item>
                <el-form-item
                    label="授权对象"
                    required>
                    <el-select
                        aria-label="授权对象"
                        :model-value="rule.subjectKind"
                        @change="switchKind">
                        <el-option
                            v-for="(name, key) in subjects"
                            :label="name"
                            :key="key"
                            :value="key" />
                    </el-select>
                </el-form-item>
                <el-form-item
                    :label="subjects[rule.subjectKind]"
                    required>
                    <subject-picker
                        :key="rule.subjectKind"
                        :kind="rule.subjectKind"
                        :selection="
                            rule.subject
                                ? { id: rule.subject, name: rule.subjectName }
                                : undefined
                        "
                        @change="choose" />
                </el-form-item>
            </div>
            <header>
                <strong>对象数据权限</strong>
                <el-radio-group
                    v-model="all"
                    aria-label="对象范围">
                    <el-radio :value="false">满足条件的对象</el-radio>
                    <el-radio :value="true">全部对象</el-radio>
                </el-radio-group>
            </header>
            <template v-if="!all">
                <div class="ont-groups">
                    <header v-if="rule.groups.length > 1">
                        条件组之间
                        <el-segmented
                            v-model="rule.match"
                            :options="modes"
                            aria-label="组间条件" />
                    </header>
                    <el-card
                        v-for="(g, i) in rule.groups"
                        :key="keyFor(g)"
                        shadow="never">
                        <header>
                            <strong>条件组 {{ i + 1 }}</strong>
                            <el-segmented
                                v-model="g.match"
                                aria-label="组内条件"
                                :options="modes" />
                            <el-button
                                v-if="rule.groups.length > 1"
                                text
                                @click="rule.groups.splice(i, 1)">
                                删除组
                            </el-button>
                        </header>
                        <div class="ont-groups">
                            <condition-row
                                v-for="(c, j) in g.conditions"
                                :key="keyFor(c)"
                                :model-value="c"
                                :removable="g.conditions.length > 1"
                                :properties="properties"
                                @update:model-value="Object.assign(c, $event)"
                                @remove="g.conditions.splice(j, 1)" />
                        </div>
                        <el-button
                            :disabled="g.conditions.length >= 8"
                            link
                            type="primary"
                            @click="g.conditions.push(condition())">
                            + 添加条件
                        </el-button>
                    </el-card>
                </div>
                <el-button
                    text
                    type="primary"
                    :disabled="rule.groups.length >= 8"
                    @click="rule.groups.push(group())">
                    + 添加条件组
                </el-button>
            </template>
            <header>
                <strong>属性权限</strong>
                <small>
                    未选择的属性默认隐藏。每个属性的脱敏方式在所有规则间共用。
                </small>
            </header>
            <el-form-item label="明文">
                <el-select
                    multiple
                    filterable
                    clearable
                    v-model="rule.plain"
                    aria-label="明文属性"
                    placeholder="可按原值读取">
                    <el-option
                        v-for="p in properties"
                        :key="p.code"
                        :disabled="rule.masked.includes(p.code)"
                        :value="p.code"
                        :label="p.name + ' · ' + p.code" />
                </el-select>
            </el-form-item>
            <el-form-item label="脱敏">
                <el-select
                    multiple
                    filterable
                    clearable
                    v-model="rule.masked"
                    placeholder="新选属性默认完全遮盖，应用后可在属性表中调整"
                    aria-label="脱敏属性">
                    <el-option
                        v-for="p in properties"
                        :key="p.code"
                        :disabled="rule.plain.includes(p.code)"
                        :value="p.code"
                        :label="p.name + ' · ' + p.code" />
                </el-select>
            </el-form-item>
            <header>
                <strong>操作权限</strong>
                <small v-if="rule.subjectKind === 'APPLICATION'">
                    机器应用仅支持读取，不允许通过动作写入。
                </small>
                <small v-else>
                    默认只读。勾选后仍需通过已发布动作的提交条件和权限预检。
                </small>
            </header>
            <el-checkbox-group
                v-model="rule.operations"
                :disabled="rule.subjectKind === 'APPLICATION'"
                aria-label="允许的操作">
                <el-checkbox
                    v-for="(label, key) in effects"
                    :key="key"
                    :value="key">
                    {{ label }}
                </el-checkbox>
            </el-checkbox-group>
            <el-form-item
                v-if="canWrite"
                label="可写属性">
                <el-select
                    v-model="rule.editable"
                    aria-label="可写属性"
                    multiple
                    clearable
                    filterable
                    placeholder="仅限动作维护的明文属性，留空不允许写入属性">
                    <el-option
                        v-for="p in writable"
                        :key="p.code"
                        :value="p.code"
                        :label="p.name + ' · ' + p.code" />
                </el-select>
                <small>
                    主键仅可在创建时填写。修改前后必须命中同一条规则。建立或解除关联时，两端均需相应操作权限，涉及外键变更时还需可写该属性。
                </small>
            </el-form-item>
        </el-form>
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false" />
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { ref, computed, watch } from 'vue'
import { effects } from '../actions/api'
import {
    ElForm,
    ElCheckboxGroup,
    ElCheckbox,
    ElFormItem,
    ElSelect,
    ElOption,
    ElRadioGroup,
    ElRadio,
    ElInput,
    ElButton,
    ElCard,
    ElAlert,
    ElSegmented,
} from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import type { Property } from '../types/api'
import type { Rule, Choice } from './api'
import { blankRule, group, condition, modes, subjects } from './rules'
import SubjectPicker from './subject-picker.vue'
import ConditionRow from './condition-row.vue'

const { initial, properties, identity, others } = defineProps<{
    initial?: Rule
    properties: Property[]
    identity: string[]
    others: Rule[]
}>()
const emit = defineEmits<{ close: []; apply: [item: Rule] }>()
const rule = ref<Rule>(
    initial ? JSON.parse(JSON.stringify(initial)) : blankRule()
)
const canWrite = computed(
    () =>
        rule.value.operations?.some((op) =>
            ['CREATE', 'EDIT', 'LINK', 'UNLINK'].includes(op)
        ) ?? false
)
const writable = computed(() =>
    canWrite.value
        ? properties.filter(
              (p) =>
                  p.source === 'ACTION' &&
                  rule.value.plain.includes(p.code) &&
                  (!identity.includes(p.code) ||
                      rule.value.operations?.includes('CREATE'))
          )
        : []
)
watch(
    writable,
    (fields) => {
        rule.value.editable =
            rule.value.editable?.filter((code) =>
                fields.some((p) => p.code === code)
            ) ?? []
    },
    { immediate: true }
)
const all = ref(!rule.value.groups.length)
if (all.value) rule.value.groups.push(group())
const error = ref('')
const keys = new WeakMap<object, number>()
let next = 0
function keyFor(value: object) {
    const key = keys.get(value) ?? ++next
    keys.set(value, key)
    return key
}
function choose(item?: Choice) {
    rule.value.subject = item?.id ?? ''
    rule.value.subjectName = item?.name.slice(0, 128) ?? ''
}
function switchKind(value: string) {
    rule.value.subjectKind = value
    if (value === 'APPLICATION') {
        rule.value.operations = []
        rule.value.editable = []
    }
    choose()
}
function problem() {
    const r = rule.value
    if (!r.name.trim() || !r.subject) return '请填写规则名称并选择授权对象。'
    if (others.some((other) => other.name === r.name.trim()))
        return '规则名称已存在，请换一个名称。'
    if (
        [...r.plain, ...r.masked].some(
            (code) => !properties.some((p) => p.code === code)
        )
    )
        return '请移除已失效的属性后重新选择。'
    if (!r.plain.length && !r.masked.length)
        return '请选择至少一项明文或脱敏属性。'
    if (all.value) return ''
    const count = [...others, r]
        .flatMap((item) => item.groups)
        .reduce((n, g) => n + g.conditions.length, 0)
    if (count > 256) return '所有规则合计最多 256 个条件。'
    for (const g of r.groups)
        for (const c of g.conditions) {
            if (!properties.some((p) => p.code === c.property))
                return '请为每个条件选择有效的属性。'
            if (
                c.source === 'CONSTANT' &&
                (!c.values.length ||
                    c.values.some((v) => !v.trim() || v.length > 256) ||
                    c.values.length > 32)
            )
                return '请填写比较值，每项最多 256 个字符，最多 32 项。'
        }
    return ''
}
function apply() {
    error.value = problem()
    if (!error.value)
        emit('apply', {
            ...rule.value,
            name: rule.value.name.trim(),
            groups: all.value ? [] : rule.value.groups,
        })
}
</script>
<style scoped>
.ont-fields {
    display: grid;
    grid-template-columns: 1fr 0.7fr 1fr;
    gap: 12px;
}
header {
    display: flex;
    align-items: center;
    gap: 16px;
    flex-wrap: wrap;
    margin-block: 10px;
}
.ont-groups {
    display: grid;
    gap: 12px;
    margin-bottom: 12px;
    grid-template-columns: minmax(0, 1fr);
}
small {
    color: var(--el-text-color-regular);
}
@media (max-width: 720px) {
    .ont-fields {
        grid-template-columns: minmax(0, 1fr);
        gap: 0;
    }
}
</style>
