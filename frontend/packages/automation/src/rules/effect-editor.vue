<template>
    <div class="ont-options">
        <el-form-item
            label="步骤名称"
            required>
            <el-input
                v-model="s.name"
                maxlength="100" />
        </el-form-item>
        <div
            v-if="previous.length || s.condition"
            class="ont-test">
            <el-form-item label="执行条件">
                <el-select
                    aria-label="执行条件"
                    :empty-values="[null, undefined]"
                    :model-value="s.condition"
                    @change="setCondition">
                    <el-option
                        label="始终执行"
                        value="" />
                    <el-option
                        v-for="f in previous"
                        :key="f.key"
                        :label="f.label + ' 返回值等于'"
                        :value="f.key" />
                    <el-option
                        v-if="
                            s.condition &&
                            !previous.some((f) => f.key === s.condition)
                        "
                        :value="s.condition"
                        label="前序步骤已失效，请重新选择"
                        disabled />
                </el-select>
            </el-form-item>
            <el-form-item
                label="预期返回值"
                v-if="s.condition">
                <el-input
                    v-model="s.expected"
                    placeholder="不相等则跳过此步骤"
                    maxlength="8192" />
            </el-form-item>
        </div>
        <template v-if="s.kind === 'FUNCTION'">
            <el-form-item
                required
                label="Logic 函数">
                <resource-picker
                    catalog="FUNCTION"
                    label="Logic 函数"
                    :selected="s.refId"
                    :name="logic?.name"
                    @select="select" />
            </el-form-item>
            <el-form-item
                v-if="s.refId"
                label="发布版本">
                <el-select
                    :model-value="s.version"
                    aria-label="函数版本"
                    @change="version">
                    <el-option
                        v-for="n in latest"
                        :key="n"
                        :value="latest - n + 1"
                        :label="'V' + (latest - n + 1)" />
                </el-select>
            </el-form-item>
            <template v-if="logic">
                <binding-fields
                    :fields="logic.inputs"
                    v-model="s.bindings"
                    :refs="refs"
                    :d="d"
                    :previous="previous" />
                <el-checkbox
                    v-if="logic.output === 'BOOLEAN'"
                    v-model="s.requireTrue">
                    仅当函数返回真时继续
                </el-checkbox>
            </template>
        </template>
        <agent-effect
            v-else-if="s.kind === 'AGENT'"
            v-model="s"
            :refs="refs"
            :d="d"
            :previous="previous" />
        <template v-else-if="s.kind === 'ACTION'">
            <el-form-item
                required
                label="动作类型">
                <resource-picker
                    catalog="ACTION"
                    label="动作类型"
                    :selected="s.refId"
                    :name="action?.name"
                    @select="select" />
            </el-form-item>
            <template v-if="action">
                <el-form-item label="动作版本">
                    <el-select
                        v-model="s.version"
                        aria-label="动作版本">
                        <el-option
                            v-if="action.latest !== s.version"
                            disabled
                            :value="s.version"
                            :label="'V' + s.version + ' · 已过期'" />
                        <el-option
                            :value="action.latest"
                            :label="'V' + action.latest + ' · 当前版本'" />
                    </el-select>
                </el-form-item>
                <p>
                    {{ actions[action.effect] }} · {{ action.typeName }} · V{{
                        s.version
                    }}{{ action.review ? ' · 需审批' : '' }}
                </p>
                <p v-if="action.relation">
                    {{
                        action.forwardName ? action.forwardName + ' · ' : ''
                    }}来源对象和版本取自触发事件，目标对象{{
                        action.effect === 'UNLINK' ? '和关联实例' : ''
                    }}需绑定标识与当前版本。
                </p>
                <binding-fields
                    :relation="action.relation"
                    :fields="action.parameters"
                    v-model="s.bindings"
                    action
                    :refs="refs"
                    :d="d"
                    :previous="previous" />
            </template>
        </template>
        <approval-levels
            v-else-if="s.kind === 'APPROVAL'"
            v-model="s.reviewers" />
        <template v-else>
            <el-form-item
                required
                label="通知内容">
                <el-input
                    type="textarea"
                    :rows="3"
                    placeholder="输入发送给执行人的站内通知"
                    maxlength="300"
                    show-word-limit
                    v-model="s.text" />
            </el-form-item>
        </template>
    </div>
</template>
<script lang="ts" setup>
import { computed, watch } from 'vue'
import {
    ElFormItem,
    ElSelect,
    ElOption,
    ElInput,
    ElCheckbox,
} from 'element-plus'
import { actions, type Option, type Step, type Definition } from './api'
import { isSetBinding, priorFunctions, type References } from './rule-state'
import AgentEffect from './agent-effect.vue'
import ApprovalLevels from './approval-levels.vue'
import ResourcePicker from './resource-picker.vue'
import BindingFields from './binding-fields.vue'
const { d, index, refs } = defineProps<{
    d: Definition
    index: number
    refs: References
}>()
const s = defineModel<Step>({ required: true })
const previous = computed(() => priorFunctions(d, index))
const logic = computed(() =>
    s.value.kind === 'FUNCTION' ? refs.logic(s.value)?.data : undefined
)
const action = computed(() =>
    s.value.kind === 'ACTION' ? refs.action(s.value)?.data : undefined
)
const latest = computed(() => logic.value?.latest ?? s.value.version)
function setCondition(value: string) {
    s.value.condition = value
    s.value.expected = ''
}
function version(n: number) {
    s.value.version = n
    s.value.requireTrue = false
}
function select(item: Option) {
    if (item.id === s.value.refId) return
    s.value.refId = item.id
    s.value.bindings = {}
    version(item.version)
}
watch(
    () => logic.value?.inputs ?? action.value?.parameters,
    (fields) => {
        if (!fields) return
        const bindings = s.value.bindings
        s.value.bindings = Object.fromEntries(
            fields
                .filter((p) => p.required || Object.hasOwn(bindings, p.code))
                .map((p) => {
                    const value = Object.hasOwn(bindings, p.code)
                        ? bindings[p.code]
                        : ''
                    const keep =
                        (p.type === 'OBJECT_SET') === isSetBinding(value)
                    return [p.code, keep ? value : '']
                })
        )
    },
    { immediate: true }
)
</script>
<style scoped>
.ont-options {
    padding: 16px 18px 0;
    border-top: 1px solid var(--el-border-color-lighter);
}
.ont-options > p {
    margin: 0 0 12px;
    color: var(--el-text-color-secondary);
    font-size: 13px;
}
.ont-test {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(min(212px, 100%), 1fr));
    gap: 0 12px;
}
</style>
