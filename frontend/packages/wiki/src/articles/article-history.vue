<template>
    <ont-management-dialog
        title="发布历史"
        width="min(92vw,800px)"
        @close="emit('close')">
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
        <template v-else-if="comparing">
            <el-button @click="comparing = 0">返回发布历史</el-button>
            <p v-if="comparingError">{{ comparingError }}</p>
            <article-comparison
                v-else-if="previous"
                :left="previous.definition"
                :right="current.definition"
                :left-label="'V' + comparing"
                :right-label="release ? 'V' + release : '当前工作版本'" />
            <p v-else>正在读取版本…</p>
        </template>
        <ont-data-table
            v-else
            row-key="release"
            :data="history?.items || []"
            :empty-text="loading ? '正在加载…' : '尚无发布版本'">
            <column
                label="发布版本"
                width="105">
                <template #default="{ row }">
                    <el-button
                        link
                        type="primary"
                        @click="emit('open', row.release)">
                        V{{ row.release }}
                    </el-button>
                </template>
            </column>
            <column
                label="标题"
                prop="title"
                min-width="142" />
            <column
                label="发布信息"
                min-width="175">
                <template #default="{ row }">
                    {{ recordCreator(row) }}
                    <br />
                    {{ formatRecordTime(row.audit?.createTime) }}
                </template>
            </column>
            <column
                label="审核意见"
                prop="comment"
                min-width="120" />
            <column
                label="版本差异"
                width="118">
                <template #default="{ row }">
                    <el-button
                        v-if="row.release !== release"
                        link
                        type="primary"
                        @click="comparing = row.release">
                        与当前对比
                    </el-button>
                    <span v-else>当前查看</span>
                </template>
            </column>
        </ont-data-table>
        <template #footer>
            <el-pagination
                v-if="!comparing && history && history.total > 20"
                v-model:current-page="page"
                layout="prev,pager,next"
                :page-size="20"
                :total="history.total" />
            <el-button @click="emit('close')">关闭</el-button>
        </template>
    </ont-management-dialog>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import { ElAlert, ElButton, ElTableColumn, ElPagination } from 'element-plus'
import {
    OntDataTable,
    OntManagementDialog,
    recordCreator,
    formatRecordTime,
} from '@ontoaxis/ui'
import { fetchHistory, fetchArticle, type Detail, type Summary } from './api'
import ArticleComparison from './article-comparison.vue'
import { useQuery } from './use-query'
const props = defineProps<{ id: string; current: Detail; release: number }>()
const comparing = ref(0)
const { data: previous, error: comparingError } = useQuery(
    () => comparing.value,
    async (signal) => {
        if (comparing.value)
            return fetchArticle(props.id, comparing.value, signal)
    }
)
const emit = defineEmits<{ close: []; open: [release: number] }>()
const Column = ElTableColumn<Summary>
const page = ref(1)
const {
    data: history,
    loading,
    error,
    load,
} = useQuery(
    () => page.value,
    (s) => fetchHistory(props.id, page.value, s)
)
</script>
