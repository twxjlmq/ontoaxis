<template>
    <el-form-item
        required
        label="AIP 助手">
        <resource-picker
            catalog="AGENT"
            label="AIP 助手"
            :selected="s.refId"
            :name="agent?.name"
            @select="select" />
    </el-form-item>
    <template v-if="s.refId">
        <el-form-item
            label="发布版本"
            required>
            <el-select
                aria-label="助手版本"
                :model-value="s.version"
                @change="version">
                <el-option
                    v-if="
                        !versions?.items.some(
                            (item) => item.version === s.version
                        )
                    "
                    :value="s.version"
                    :label="'V' + s.version"
                    hidden />
                <el-option
                    v-for="item in versions?.items"
                    :key="item.version"
                    :value="item.version"
                    :disabled="!item.release"
                    :label="
                        'V' +
                        item.version +
                        (item.release ? '' : ' · 未发布') +
                        (item.note ? ' · ' + item.note : '')
                    " />
                <template #footer>
                    <el-pagination
                        v-if="versions && versions.total > 20"
                        v-model:current-page="page"
                        small
                        layout="prev,pager,next"
                        :page-size="20"
                        :total="versions.total" />
                    <el-button
                        v-if="error"
                        link
                        @click="refresh">
                        重新加载版本
                    </el-button>
                </template>
            </el-select>
        </el-form-item>
        <template v-if="agent">
            <el-alert
                v-if="!agent.enabled"
                title="请先在 Chatbot Studio 为该版本开启只读函数调用"
                type="warning"
                :closable="false" />
            <template v-else>
                <p>
                    {{ agent.model }} · {{ agent.references }} 篇知识 ·
                    {{
                        agent.tools.length
                            ? '工具 ' + agent.tools.join('、')
                            : '无工具'
                    }}
                </p>
                <binding-fields
                    v-model="s.bindings"
                    agent
                    :fields="agent.inputs"
                    :previous="previous"
                    :refs="refs"
                    :d="d" />
                <el-checkbox v-model="s.agentConfirmed">
                    允许无人值守调用此版本
                </el-checkbox>
                <p>
                    每次触发时向模型发送以上消息、变量和助手授权上下文，可能产生调用费用。每次独立会话。回复可供后续计算或条件通知使用，不能驱动动作或审批。预检不会调用模型。
                </p>
            </template>
        </template>
    </template>
</template>
<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
    ElFormItem,
    ElButton,
    ElCheckbox,
    ElAlert,
    ElOption,
    ElPagination,
    ElSelect,
} from 'element-plus'
import {
    fetchAgentVersions,
    type Step,
    type Option,
    type Definition,
} from './api'
import { useQuery } from './use-query'
import type { References, priorFunctions } from './rule-state'
import ResourcePicker from './resource-picker.vue'
import BindingFields from './binding-fields.vue'
const s = defineModel<Step>({ required: true })
const { refs } = defineProps<{
    refs: References
    d: Definition
    previous: ReturnType<typeof priorFunctions>
}>()
const agent = computed(() => refs.agent(s.value)?.data)
const page = ref(1)
const {
    data: versions,
    error,
    refresh,
} = useQuery((signal) =>
    s.value.refId
        ? fetchAgentVersions(s.value.refId, page.value, signal)
        : undefined
)
watch(
    () => s.value.refId,
    () => {
        page.value = 1
    }
)
function version(release: number) {
    s.value.version = release
    s.value.bindings = { question: '' }
    s.value.agentConfirmed = false
}
function select(item: Option) {
    if (item.id === s.value.refId) return
    s.value.refId = item.id
    version(item.version)
}
</script>
<style scoped>
p {
    margin: 0 0 12px;
    color: var(--el-text-color-secondary);
    font-size: 13px;
    line-height: 1.65;
}
</style>
