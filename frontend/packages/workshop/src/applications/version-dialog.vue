<template>
    <ont-management-dialog
        title="版本"
        width="min(94vw, 520px)"
        @close="emit('close')">
        <el-form label-position="top">
            <el-form-item label="选择版本">
                <el-select v-model="version">
                    <el-option
                        label="当前草稿"
                        :value="0" />
                    <el-option
                        v-for="n in versions"
                        :key="n"
                        :value="n"
                        :label="
                            'V' +
                            n +
                            (n === current.release ? ' · 当前发布' : '')
                        " />
                </el-select>
            </el-form-item>
        </el-form>
        <el-pagination
            v-if="current.release > 20"
            :current-page="page"
            @current-change="selectPage"
            :total="current.release"
            :page-size="20"
            layout="prev,pager,next" />
        <el-alert
            v-if="error"
            type="error"
            :title="error"
            :closable="false">
            <el-button @click="refresh">重试</el-button>
        </el-alert>
        <el-skeleton
            v-else-if="loading"
            animated />
        <template v-else-if="data">
            <b>{{ data.summary.name }}</b>
            <p>
                {{ data.definition.pages.length }} 个页面 ·
                {{ data.definition.variables.length }} 个变量
            </p>
            <p v-if="version">
                发布人 · {{ recordCreator(data.summary) }} ·
                {{ formatRecordTime(data.summary.audit.createTime) }}
            </p>
            <ont-record-details
                v-else
                :record="data.summary" />
        </template>
        <template #footer>
            <el-button @click="emit('close')">取消</el-button>
            <el-button
                :disabled="!data"
                type="primary"
                @click="emit('open', version)">
                打开版本
            </el-button>
        </template>
    </ont-management-dialog>
</template>
<script lang="ts" setup>
import { computed, ref } from 'vue'
import {
    ElAlert,
    ElButton,
    ElForm,
    ElFormItem,
    ElOption,
    ElPagination,
    ElSelect,
    ElSkeleton,
} from 'element-plus'
import {
    OntManagementDialog,
    OntRecordDetails,
    recordCreator,
    formatRecordTime,
} from '@ontoaxis/ui'
import { fetchApp, type Summary } from './api'
import { useLoad } from './use-load'
const { current, release } = defineProps<{
    current: Summary
    release: number
}>()
const emit = defineEmits<{ close: []; open: [release: number] }>()
const version = ref(release || current.release),
    page = ref(1)
function selectPage(next: number) {
    page.value = next
    version.value = current.release - 20 * (next - 1)
}
const versions = computed(() => {
    const latest = current.release - (page.value - 1) * 20
    return Array.from({ length: Math.min(20, latest) }, (_, i) => latest - i)
})
const { data, error, loading, refresh } = useLoad((signal) =>
    fetchApp(current.id, version.value, signal)
)
</script>
