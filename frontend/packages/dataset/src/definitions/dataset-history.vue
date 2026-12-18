<template>
    <section class="ont-history">
        <aside>
            <header>
                <b>历史记录</b>
                <el-select
                    v-model="filter"
                    aria-label="按状态筛选"
                    clearable
                    placeholder="全部状态"
                    style="width: 128px">
                    <el-option
                        v-for="(status, key) in statuses"
                        :key="key"
                        :label="status.label"
                        :value="key" />
                </el-select>
                <el-button
                    circle
                    text
                    aria-label="刷新记录"
                    :disabled="loading"
                    @click="load">
                    <ont-icon name="lucide:refresh-cw" />
                </el-button>
            </header>
            <el-alert
                v-if="error"
                type="error"
                :title="error"
                :closable="false">
                <el-button
                    link
                    @click="load">
                    重试
                </el-button>
            </el-alert>
            <p
                v-else-if="loading"
                role="status">
                正在加载记录…
            </p>
            <p v-else-if="!filtered.length">暂无运行记录</p>
            <button
                v-for="row in filtered"
                :key="row.id"
                type="button"
                class="ont-job"
                :class="{ selected: row.id === selected?.id }"
                @click="selected = row">
                <ont-icon
                    :name="statuses[row.status]?.icon || 'lucide:circle'"
                    :style="{ color: statuses[row.status]?.color }" />
                <span>
                    {{ date.format(new Date(row.startedAt)) }}
                    <small>
                        {{ purposes[row.purpose] || row.purpose }} ·
                        {{ statuses[row.status]?.label || row.status }} · V{{
                            row.revision
                        }}
                    </small>
                </span>
            </button>
        </aside>
        <section class="ont-history-detail">
            <template v-if="selected">
                <header>
                    <b>运行详情</b>
                    <el-button @click="selected = undefined">
                        返回汇总
                    </el-button>
                </header>
                <dl>
                    <dt>执行人</dt>
                    <dd>{{ recordCreator(selected) }}</dd>
                    <dt>开始时间</dt>
                    <dd>{{ date.format(new Date(selected.startedAt)) }}</dd>
                    <dt>状态</dt>
                    <dd>
                        {{
                            statuses[selected.status]?.label || selected.status
                        }}
                    </dd>
                    <dt>范围</dt>
                    <dd>{{ selected.scope }}</dd>
                    <dt>行数</dt>
                    <dd>
                        {{ selected.rowCount
                        }}{{ selected.truncated ? ' · 已截断' : '' }}
                    </dd>
                    <dt>结果</dt>
                    <dd>{{ selected.report || '—' }}</dd>
                    <dt>运行 ID</dt>
                    <dd>{{ selected.id }}</dd>
                    <template v-if="selected.retryOf">
                        <dt>重试来源</dt>
                        <dd>{{ selected.retryOf }}</dd>
                    </template>
                </dl>
            </template>
            <template v-else>
                <header>
                    <b>汇总</b>
                    <small>最近 50 次运行</small>
                </header>
                <div
                    v-if="!error && !loading"
                    class="ont-counts">
                    <el-card
                        v-for="stat in counts"
                        :key="stat.label"
                        shadow="never"
                        :style="{
                            borderBottomColor: stat.color,
                            borderBottomWidth: '3px',
                        }">
                        <b>{{ stat.total }}</b>
                        {{ stat.label }}
                    </el-card>
                </div>
            </template>
            <div class="ont-versions">
                <h3>版本历史</h3>
                <ont-data-table
                    row-key="revision"
                    :data="detail.versions">
                    <column
                        label="版本"
                        width="110">
                        <template #default="{ row }">
                            V{{ row.revision
                            }}{{
                                row.revision === detail.summary.currentVersion
                                    ? ' · 当前'
                                    : ''
                            }}
                        </template>
                    </column>
                    <column
                        label="发布人"
                        min-width="112"
                        show-overflow-tooltip>
                        <template #default="{ row }">
                            {{ recordCreator(row) }}
                        </template>
                    </column>
                    <column
                        label="发布时间"
                        min-width="176">
                        <template #default="{ row }">
                            {{ date.format(new Date(row.publishedAt)) }}
                        </template>
                    </column>
                    <column
                        v-if="detail.plan.flowId"
                        label="更新来源"
                        min-width="125">
                        <template #default="{ row }">
                            {{ row.flowName }} · V{{ row.release }}
                        </template>
                    </column>
                    <column width="86">
                        <template #default="{ row }">
                            <el-button
                                link
                                type="primary"
                                :disabled="row.revision === detail.revision"
                                @click="emit('open', row.revision)">
                                查看
                            </el-button>
                        </template>
                    </column>
                </ont-data-table>
            </div>
        </section>
    </section>
</template>
<script setup lang="ts">
import { computed, ref, onMounted, onBeforeUnmount, watch } from 'vue'
import {
    ElButton,
    ElSelect,
    ElOption,
    ElCard,
    ElAlert,
    ElTableColumn,
} from 'element-plus'
import { recordCreator, OntDataTable, OntIcon } from '@ontoaxis/ui'
import { date, errorMessage, loadRuns, type Run, type Detail } from './api'
const { detail } = defineProps<{ detail: Detail }>()
const emit = defineEmits<{ open: [revision: number] }>()
const statuses: Record<string, { label: string; color: string; icon: string }> =
    {
        RUNNING: {
            label: '运行中',
            color: 'var(--el-color-primary)',
            icon: 'lucide:refresh-cw',
        },
        SUCCEEDED: {
            label: '成功',
            color: 'var(--el-color-success)',
            icon: 'lucide:circle-check',
        },
        FAILED: {
            label: '失败',
            color: 'var(--el-color-danger)',
            icon: 'lucide:circle-x',
        },
        CANCELLED: {
            label: '已取消',
            color: 'var(--el-color-info)',
            icon: 'lucide:circle-slash',
        },
    }
const purposes: Record<string, string> = {
    EXPORT: '导出',
    PREVIEW: '预览',
    BATCH: '分批读取',
}
const Column = ElTableColumn<Detail['versions'][number]>
const rows = ref<Run[]>([]),
    filter = ref(''),
    selected = ref<Run>(),
    loading = ref(false),
    error = ref('')
const filtered = computed(() =>
    rows.value.filter((row) => !filter.value || row.status === filter.value)
)
const counts = computed(() => [
    {
        label: '运行总数',
        total: filtered.value.length,
        color: 'var(--el-text-color-primary)',
    },
    ...Object.entries(statuses).map(([code, meta]) => ({
        ...meta,
        total: filtered.value.filter((row) => row.status === code).length,
    })),
])
const abort = new AbortController()
async function load() {
    if (loading.value) return
    loading.value = true
    error.value = ''
    rows.value = []
    selected.value = undefined
    try {
        const history = await loadRuns(detail.summary.id, abort.signal)
        if (!abort.signal.aborted) rows.value = history
    } catch (e) {
        if (!abort.signal.aborted) error.value = errorMessage(e)
    } finally {
        loading.value = false
    }
}
watch(filter, () => {
    selected.value = undefined
})
onMounted(load)
onBeforeUnmount(() => abort.abort())
</script>
<style scoped>
.ont-history {
    display: grid;
    grid-template-columns: var(--ont-aside) minmax(0, 1fr);
    min-height: 0;
    flex: 1;
}
aside {
    overflow: auto;
    border-right: 1px solid var(--el-border-color);
}
header {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 6px 10px;
    border-bottom: 1px solid var(--el-border-color);
    min-height: 38px;
    background: var(--el-bg-color);
}
header b {
    margin-right: auto;
}
.ont-job {
    border: 0;
    border-bottom: 1px solid var(--el-border-color-light);
    padding: 12px;
    width: 100%;
    display: flex;
    align-items: center;
    gap: 10px;
    background: var(--el-bg-color);
    text-align: left;
    color: inherit;
    cursor: pointer;
    font: inherit;
}
.ont-job.selected,
.ont-job:hover {
    background: var(--el-color-primary-light-9);
}
small {
    display: block;
    margin-top: 4px;
    color: var(--el-text-color-secondary);
    font-size: 12px;
}
.ont-history-detail {
    background: var(--el-fill-color-light);
    overflow: auto;
}
.ont-counts {
    display: grid;
    grid-template-columns: repeat(auto-fit, minmax(86px, 1fr));
    gap: 10px;
    margin: 12px;
    text-align: center;
}
.ont-counts b {
    display: block;
    font-size: 20px;
    margin-bottom: 8px;
}
.ont-versions,
p {
    padding: 12px;
}
dl {
    display: grid;
    grid-template-columns: 92px minmax(0, 1fr);
    gap: 12px;
    padding: 14px;
    margin: 12px;
    background: var(--el-bg-color);
}
dd {
    margin: 0;
    overflow-wrap: anywhere;
}
@media (max-width: 1000px) {
    .ont-history {
        grid-template-columns: minmax(0, 1fr);
        grid-template-rows: minmax(130px, 32%) minmax(0, 1fr);
    }
}
</style>
