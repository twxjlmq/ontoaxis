<template>
    <div
        v-if="colorByEvals"
        class="ont-legend"
        aria-label="评估通过率图例">
        <span
            v-for="entry in legend"
            :key="entry.label">
            <i
                :style="{
                    backgroundColor: 'var(--el-color-' + entry.color + ')',
                }" />
            {{ entry.label }}
        </span>
    </div>
    <section
        v-if="applicable"
        aria-label="关联评估集">
        <el-button
            text
            size="small"
            :aria-expanded="open"
            @click="open = !open">
            <ont-icon name="lucide:flask-conical" />
            评估集 · {{ vertex.suite ? 1 : 0 }}
            <ont-icon
                :name="open ? 'lucide:chevron-down' : 'lucide:chevron-up'" />
        </el-button>
        <div v-if="open">
            <template v-if="vertex.suite && summary">
                <div class="ont-row">
                    <el-button
                        link
                        type="primary"
                        @click="emit('focus', keyOf(vertex.suite))">
                        {{ vertex.suite.name }} · V{{ vertex.suite.version }}
                    </el-button>
                    <span v-if="vertex.suite.kind === 'EVAL_SUITE'">
                        按目标与用例统计
                    </span>
                    <span v-else>目标 V{{ summary.release }}</span>
                    <strong v-if="summary.runId">
                        {{ summary.passed }} / {{ summary.total }} 通过 ·
                        {{ evaluationLabel(vertex) }}
                    </strong>
                    <span v-else>
                        尚无完整运行 · {{ summary.total }} 条用例
                    </span>
                    <router-link
                        v-if="results"
                        :to="results"
                        target="_blank"
                        rel="noopener"
                        @click.prevent="openResults">
                        查看结果
                        <ont-icon name="lucide:arrow-up-right" />
                    </router-link>
                </div>
                <p v-if="mismatch">评估目标与当前展示的发布版本不同。</p>
                <p v-else-if="summary.runId">
                    当前评估集修订的最近一次完整运行。每条用例需全部迭代通过。
                </p>
            </template>
            <p v-else>未找到可见的关联评估集。</p>
        </div>
    </section>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import { ElButton } from 'element-plus'
import { OntIcon } from '@ontoaxis/ui'
import { openInternalRouteInNewTab } from '@ontoaxis/web'
import { keyOf, evaluationLabel, type Vertex } from './graph'
const props = defineProps<{ vertex: Vertex; colorByEvals: boolean }>()
const emit = defineEmits<{ focus: [key: string] }>()
const router = useRouter()
const open = ref(true)
const applicable = computed(
    () =>
        props.vertex.suite ||
        ['AI_LOGIC', 'AGENT'].includes(props.vertex.resource.kind)
)
const summary = computed(() => props.vertex.suite?.evaluation)
const mismatch = computed(() => {
    const v = props.vertex
    if (v.suite?.kind === 'EVAL_SUITE') return v.up.some((e) => e.mismatch)
    return v.suite === v.resource
        ? v.up.some(
              (e) => e.mismatch && e.input.kind + '_EVAL' === v.resource.kind
          )
        : v.resource.version !== summary.value?.release
})
const results = computed(() => {
    const suite = props.vertex.suite
    if (!suite || !summary.value?.runId) return
    if (suite.kind === 'EVAL_SUITE')
        return {
            path: '/aip/evals',
            query: {
                kind: 'EVAL_SUITE',
                id: suite.id,
                run: summary.value.runId,
            },
        }
    const logic = suite.kind === 'AI_LOGIC_EVAL'
    return {
        path: logic ? '/aip/logic' : '/aip/evals',
        query: {
            kind: logic ? 'AI_LOGIC' : 'AGENT',
            id: suite.id,
            release: summary.value.release,
            run: summary.value.runId,
        },
    }
})
function openResults() {
    if (results.value)
        openInternalRouteInNewTab(router.resolve(results.value).href)
}
const legend = [
    { color: 'success', label: '全部通过' },
    { color: 'warning', label: '部分通过' },
    { color: 'danger', label: '均未通过' },
    { color: 'primary', label: '待运行' },
    { color: 'info', label: '无可见评估' },
]
</script>
<style scoped>
.ont-legend,
.ont-row,
.ont-legend span,
a {
    display: flex;
    align-items: center;
    gap: 6px;
}
.ont-legend,
.ont-row {
    flex-wrap: wrap;
    gap: 6px 14px;
    padding: 5px 0;
}
.ont-legend i {
    width: 8px;
    height: 8px;
    border-radius: 50%;
}
.ont-row {
    color: var(--el-text-color-regular);
}
.ont-row .el-button {
    white-space: normal;
    overflow-wrap: anywhere;
    max-width: 100%;
    height: auto;
}
p {
    margin: 4px 0 8px;
}
a {
    color: var(--el-color-primary);
    text-decoration: none;
}
a:hover {
    text-decoration: underline;
}
</style>
