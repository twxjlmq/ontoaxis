<template>
    <suite-editor
        v-if="selected"
        :suite="selected"
        :initial-run="initial?.id === selected.id ? initial.run : undefined"
        :register-leave-guard="registerLeaveGuard"
        @close="close" />
    <ont-list-page
        v-else
        v-model="keyword"
        title="AIP Evals"
        description="在同一组测试用例上对比多个目标，检查每项指标和隔离场景中的对象变更。"
        search-label="搜索评估集"
        search-placeholder="输入评估集名称"
        :loading="loading"
        :error="error"
        :page="page"
        :total="total"
        @search="search"
        @page-change="load"
        @retry="load(page)">
        <template #actions>
            <slot />
            <el-button
                v-if="canCreate"
                type="primary"
                @click="start">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建评估集
            </el-button>
        </template>
        <ont-data-table
            :data="rows"
            row-key="id"
            empty-text="暂无评估集">
            <column
                label="评估集"
                min-width="210"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="open(row.id)">
                        {{ row.name }}
                    </el-button>
                </template>
            </column>
            <column
                label="版本"
                width="78">
                <template #default="{ row }">V{{ row.version }}</template>
            </column>
            <column
                label="目标函数"
                prop="targetCount"
                width="96" />
            <column
                label="测试用例"
                prop="caseCount"
                width="96" />
            <column
                label="指标"
                prop="metricCount"
                width="78" />
            <ont-record-columns />
            <column
                label="操作"
                width="86"
                fixed="right">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            type="primary"
                            link
                            @click="open(row.id)">
                            打开
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
    </ont-list-page>
</template>
<script setup lang="ts">
import { computed, onScopeDispose, ref, shallowRef } from 'vue'
import { ElButton, ElTableColumn } from 'element-plus'
import {
    OntListPage,
    OntDataTable,
    OntIcon,
    OntRecordColumns,
    OntRowActions,
    usePermissions,
} from '@ontoaxis/ui'
import { failureMessage } from '@ontoaxis/web'
import { listSuites, loadSuite, type Draft, type Summary } from './api'
import SuiteEditor from './suite-editor.vue'
defineOptions({ inheritAttrs: false })
const { initial } = defineProps<{
    initial?: { id: string; run: string }
    registerLeaveGuard: (guard: () => Promise<boolean>) => void
}>()
const Column = ElTableColumn<Summary>
const { canOperate } = usePermissions()
const canCreate = computed(
    () =>
        canOperate('/aip/evals', 'update') || canOperate('/aip/logic', 'update')
)
const rows = shallowRef<Summary[]>([]),
    selected = shallowRef<Draft>()
const page = ref(1),
    total = ref(0),
    keyword = ref(''),
    loading = ref(false),
    error = ref('')
let controller: AbortController | undefined,
    query = ''
function start() {
    controller?.abort()
    selected.value = {
        id: '',
        version: 0,
        definition: {
            name: '',
            targets: [],
            metrics: [],
            cases: [{ name: '用例 1', values: { input: '', expected: '' } }],
        },
    }
}
function close() {
    selected.value = undefined
    void load(page.value)
}
function search() {
    query = keyword.value.trim()
    void load(1)
}
function open(id: string) {
    void load(page.value, id)
}
async function load(next: number, id = '') {
    controller?.abort()
    const { signal } = (controller = new AbortController())
    loading.value = true
    error.value = ''
    try {
        if (id) {
            const data = await loadSuite(id, signal)
            if (!signal.aborted) selected.value = data
            return
        }
        const data = await listSuites(query, next, signal)
        if (signal.aborted) return
        if (next > 1 && !data.items.length) return void load(next - 1)
        rows.value = data.items
        total.value = data.total
        page.value = next
    } catch (e) {
        if (!signal.aborted) error.value = failureMessage(e)
    } finally {
        if (!signal.aborted) loading.value = false
    }
}
onScopeDispose(() => controller?.abort())
void load(1, initial?.id)
</script>
