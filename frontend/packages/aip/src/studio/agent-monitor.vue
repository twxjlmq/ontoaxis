<template>
    <section>
        <header>
            <strong>正式会话</strong>
            <el-button
                link
                type="primary"
                :loading="loading"
                @click="load()">
                刷新
            </el-button>
        </header>
        <el-alert
            v-if="error"
            :title="error"
            type="error"
            :closable="false" />
        <template v-if="data">
            <template v-if="usage">
                <p
                    v-for="u in data.usage"
                    :key="u.release">
                    发布版 V{{ u.release }} · {{ u.runs }} 次
                </p>
                <p v-if="!data.usage.length">暂无调用记录</p>
            </template>
            <template v-else>
                <dl>
                    <dt>会话数</dt>
                    <dd>{{ data.sessions }}</dd>
                    <dt>用户数</dt>
                    <dd>{{ data.users }}</dd>
                    <dt>有用 / 无用</dt>
                    <dd>{{ data.positive }} / {{ data.negative }}</dd>
                    <dt>调用 / 失败</dt>
                    <dd>{{ data.runs }} / {{ data.failed }}</dd>
                    <dt>平均耗时</dt>
                    <dd>{{ data.elapsedMs }} ms</dd>
                </dl>
                <h4>运行记录 · 含试聊</h4>
                <details
                    v-for="r in rows"
                    :key="r.requestId">
                    <summary>
                        {{ r.release ? 'V' + r.release : '试聊' }} ·
                        {{
                            r.status === 'SUCCEEDED'
                                ? '已完成'
                                : r.status === 'FAILED'
                                  ? '失败'
                                  : '运行中'
                        }}
                        · {{ r.elapsedMs }} ms
                        <small>
                            {{ r.audit.creator }}
                            {{ formatRecordTime(r.audit.createTime) }}
                        </small>
                    </summary>
                    <small>请求 {{ r.requestId }}</small>
                    <el-button
                        link
                        type="primary"
                        @click="traceId = r.requestId">
                        查看执行链路
                    </el-button>
                    <p v-if="r.helpful != null">
                        反馈 · {{ r.helpful ? '有用' : '无用' }}
                    </p>
                    <p
                        v-for="(s, i) in r.steps"
                        :key="r.requestId + '-' + i">
                        {{ s.name }} · {{ s.elapsedMs }} ms
                    </p>
                </details>
                <p v-if="!rows.length">暂无运行记录</p>
                <el-pagination
                    v-if="total > 20"
                    :total="total"
                    :current-page="page"
                    :page-size="20"
                    size="small"
                    layout="prev,pager,next"
                    @current-change="load" />
            </template>
        </template>
        <trace-dialog
            v-if="traceId"
            :agent-id="id"
            :request-id="traceId"
            @close="traceId = ''" />
    </section>
</template>
<script lang="ts" setup>
import { ref, shallowRef, onScopeDispose } from 'vue'
import { ElAlert, ElButton, ElPagination } from 'element-plus'
import { formatRecordTime } from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import TraceDialog from './trace-dialog.vue'
const traceId = ref('')
import { metrics, listRuns, type Run } from './run-api'
const { id, usage } = defineProps<{ id: string; usage: boolean }>()
const data = shallowRef<Awaited<ReturnType<typeof metrics>>>(),
    rows = shallowRef<Run[]>([])
const total = ref(0),
    page = ref(1),
    error = ref(''),
    loading = ref(false)
let active: AbortController | undefined
async function load(next = 1) {
    active?.abort()
    const controller = (active = new AbortController())
    loading.value = true
    error.value = ''
    data.value = undefined
    try {
        const [stats, runs] = await Promise.all([
            metrics(id, controller.signal),
            usage ? undefined : listRuns(id, next, controller.signal),
        ])
        if (controller.signal.aborted) return
        data.value = stats
        if (runs) {
            rows.value = runs.items
            total.value = runs.total
            page.value = next
        }
    } catch (e) {
        if (!controller.signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!controller.signal.aborted) loading.value = false
    }
}
onScopeDispose(() => active?.abort())
void load()
</script>
<style scoped>
header {
    display: flex;
    justify-content: space-between;
}
dl {
    display: grid;
    grid-template-columns: 1fr auto;
    gap: 12px;
}
details {
    padding: 12px 0;
    border-top: 1px solid var(--el-border-color-lighter);
    overflow-wrap: anywhere;
}
summary {
    cursor: pointer;
}
small {
    display: block;
    color: var(--el-text-color-secondary);
}
</style>
