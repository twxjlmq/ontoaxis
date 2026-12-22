<template>
    <article-workspace
        v-if="id || creating"
        :key="route.fullPath"
        :id="id"
        :release="release"
        :topics="topics || []"
        :topic="topic"
        :related="related"
        :fetch-models="fetchModels"
        @changed="refresh"
        @back="back" />
    <ont-list-page
        v-else
        v-model="keyword"
        title="知识库"
        search-label="搜索知识"
        search-placeholder="标题、别名或正文"
        :page="page"
        :total="result?.total"
        :loading="loading"
        :error="error"
        @search="search"
        @page-change="page = $event"
        @retry="load">
        <template #sidebar>
            <el-card class="ont-topics">
                <template #header>主题目录</template>
                <el-alert
                    v-if="issue"
                    :title="issue"
                    type="error"
                    :closable="false">
                    <el-button
                        link
                        @click="reload">
                        重试
                    </el-button>
                </el-alert>
                <nav aria-label="主题目录">
                    <el-button
                        v-for="label in ['', ...(topics || [])]"
                        :key="label"
                        text
                        :aria-pressed="topic === label"
                        :bg="topic === label"
                        :type="topic === label ? 'primary' : 'default'"
                        @click="filterTopic(label)">
                        <template #icon>
                            <ont-icon
                                :name="
                                    label ? 'lucide:folder' : 'lucide:library'
                                " />
                        </template>
                        {{ label || '全部主题' }}
                    </el-button>
                </nav>
            </el-card>
        </template>
        <template #actions>
            <el-button
                v-if="canOperate(path, 'create')"
                type="primary"
                @click="navigate({ new: '1' })">
                <template #icon><ont-icon name="lucide:plus" /></template>
                新建词条
            </el-button>
            <el-button
                v-if="canOperate(path, 'create')"
                @click="extracting = true">
                提炼知识
            </el-button>
        </template>
        <div class="wiki-filter-bar">
            <div class="wiki-filters">
                <el-select
                    v-model="category"
                    clearable
                    aria-label="知识类别"
                    placeholder="全部类别"
                    value-on-clear=""
                    @change="page = 1">
                    <el-option
                        v-for="(label, key) in categories"
                        :key="key"
                        :value="key"
                        :label="label" />
                </el-select>
                <el-select
                    v-model="status"
                    clearable
                    aria-label="知识状态"
                    placeholder="全部状态"
                    value-on-clear=""
                    @change="page = 1">
                    <el-option
                        v-for="(label, key) in statuses"
                        :key="key"
                        :value="key"
                        :label="label" />
                    <el-option
                        label="当前生效"
                        value="LIVE" />
                </el-select>
                <el-button @click="retrieving = true">检索生效知识</el-button>
            </div>
            <div
                v-if="related"
                class="ont-related">
                <span class="ont-related-label">相关知识</span>
                <reference-link :value="related" />
                <el-button
                    link
                    @click="router.push(path)">
                    清除关联筛选
                </el-button>
            </div>
        </div>
        <ont-data-table
            :data="result?.items || []"
            row-key="id"
            empty-text="暂无匹配的词条">
            <column
                label="词条"
                min-width="230"
                show-overflow-tooltip>
                <template #default="{ row }">
                    <el-button
                        type="primary"
                        link
                        @click="open(row)">
                        {{ row.title }}
                    </el-button>
                    <div class="ont-description">
                        {{ row.topic }} · {{ categories[row.category] }}
                    </div>
                </template>
            </column>
            <column
                label="状态"
                width="108">
                <template #default="{ row }">
                    <el-tag
                        :type="
                            row.status === 'PUBLISHED'
                                ? 'success'
                                : row.status === 'PENDING'
                                  ? 'warning'
                                  : 'info'
                        ">
                        {{ statuses[row.status] }}
                    </el-tag>
                </template>
            </column>
            <column
                label="发布版本"
                width="100">
                <template #default="{ row }">
                    {{ row.release ? 'V' + row.release : '—' }}
                </template>
            </column>
            <ont-record-columns />
            <column
                label="操作"
                fixed="right"
                width="96">
                <template #default="{ row }">
                    <ont-row-actions>
                        <el-button
                            link
                            type="primary"
                            @click="open(row)">
                            打开
                        </el-button>
                    </ont-row-actions>
                </template>
            </column>
        </ont-data-table>
    </ont-list-page>
    <knowledge-retrieval
        v-if="retrieving"
        mode="search"
        :initial-query="keyword"
        :fetch-models="fetchModels"
        @close="retrieving = false" />
    <wiki-candidate
        v-if="extracting && canOperate(path, 'create')"
        kind="TEXT"
        source-id=""
        :fetch-models="fetchModels"
        @close="extracting = false"
        @created="refresh" />
</template>
<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
    ElAlert,
    ElButton,
    ElCard,
    ElOption,
    ElSelect,
    ElTableColumn,
    ElTag,
} from 'element-plus'
import {
    OntIcon,
    OntListPage,
    OntDataTable,
    OntRowActions,
    OntRecordColumns,
    useListRefresh,
    usePermissions,
} from '@ontoaxis/ui'
import {
    fetchTopics,
    fetchArticles,
    categories,
    statuses,
    resources,
    path,
    type Summary,
    type Reference,
    type ModelReader,
} from './api'
import { useQuery } from './use-query'
import ArticleWorkspace from './article-workspace.vue'
import KnowledgeRetrieval from './knowledge-retrieval.vue'
import WikiCandidate from './wiki-candidate.vue'
import ReferenceLink from './reference-link.vue'

defineOptions({ name: 'WikiArticles', inheritAttrs: false })
defineProps<{ fetchModels: ModelReader }>()
const extracting = ref(false),
    retrieving = ref(false)
const Column = ElTableColumn<Summary>
const route = useRoute(),
    router = useRouter()
const { canOperate } = usePermissions()
const keyword = ref(''),
    q = ref(''),
    topic = ref(''),
    category = ref(''),
    status = ref(''),
    page = ref(1)
function parameter(key: string) {
    const value = route.query[key]
    return typeof value === 'string' ? value : ''
}
const id = computed(() => parameter('id'))
const release = computed(() => Number(parameter('release') || 0))
const creating = computed(
    () => parameter('new') === '1' && canOperate(path, 'create')
)
const related = computed<Reference | undefined>(() => {
    const kind = parameter('kind'),
        refId = parameter('refId')
    if (!Object.hasOwn(resources, kind) || !refId) return
    return {
        kind: kind as Reference['kind'],
        refId,
        property: parameter('property'),
    }
})
const {
    data: topics,
    error: issue,
    load: reload,
} = useQuery(() => path, fetchTopics)
const filters = computed(() => ({
    ...(q.value ? { q: q.value } : {}),
    ...(topic.value ? { topic: topic.value } : {}),
    ...(category.value ? { category: category.value } : {}),
    ...(status.value === 'LIVE'
        ? { published: 'true' }
        : status.value
          ? { status: status.value }
          : {}),
    ...related.value,
}))
const {
    data: result,
    error,
    loading,
    load,
} = useQuery(
    () => [filters.value, page.value, id.value, creating.value],
    async (s) => {
        if (!id.value && !creating.value)
            return fetchArticles(filters.value, page.value, s)
    }
)
watch(
    () => JSON.stringify(related.value),
    () => (page.value = 1)
)
function refresh() {
    void reload()
    void load()
}
useListRefresh(path, refresh)
function search() {
    page.value = 1
    q.value = keyword.value.trim()
}
function filterTopic(label: string) {
    topic.value = label
    page.value = 1
}
function navigate(query: Record<string, string>) {
    void router.push({ path, query: { ...related.value, ...query } })
}
function open(row: Summary) {
    navigate(
        status.value === 'LIVE'
            ? { id: row.id, release: String(row.release) }
            : { id: row.id }
    )
}
function back() {
    navigate({})
}
</script>
<style scoped>
.ont-topics {
    min-width: 0;
    align-self: start;
}
nav {
    display: grid;
    gap: 4px;
    max-height: 60vh;
    overflow: auto;
}
nav .el-button {
    justify-content: flex-start;
    margin: 0;
    white-space: normal;
    overflow-wrap: anywhere;
    height: auto;
    min-height: 36px;
    text-align: left;
}
.wiki-filter-bar {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 12px;
    padding: 12px 20px;
    border-bottom: 1px solid var(--el-border-color-lighter);
}
.wiki-filters {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 10px;
}
.el-select {
    width: 128px;
}
.ont-related {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;
    margin-left: auto;
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
.ont-related-label {
    font-weight: 500;
}
.ont-description {
    color: var(--el-text-color-secondary);
    font-size: var(--el-font-size-small);
}
@media (max-width: 960px) {
    nav {
        display: flex;
        max-height: 120px;
        flex-wrap: wrap;
    }
    .ont-related {
        margin-left: 0;
    }
}
</style>
