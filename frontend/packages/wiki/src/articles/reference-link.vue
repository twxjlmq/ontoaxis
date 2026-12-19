<template>
    <span v-if="loading">读取{{ resources[kind] }}…</span>
    <el-button
        v-else-if="!entry"
        link
        type="warning"
        @click="load">
        {{ resources[kind] }}不可用，重试
    </el-button>
    <template v-else>
        <el-button
            class="ont-reference"
            link
            type="primary"
            @click="viewing = true">
            {{ resources[kind] }} · {{ entry.label }} {{ field }}
        </el-button>
        <ont-management-dialog
            v-if="viewing"
            :title="entry.label"
            :description="resources[kind]"
            @close="viewing = false">
            <p v-if="field">{{ field }}</p>
            <p>{{ entry.description || '未填写说明' }}</p>
            <template #footer>
                <el-button @click="viewing = false">关闭</el-button>
                <el-button
                    v-if="kind === 'FUNCTION'"
                    tag="a"
                    target="_blank"
                    rel="noopener noreferrer"
                    :href="
                        '/logic/functions/design/' +
                        encodeURIComponent(value.refId)
                    ">
                    查看函数
                </el-button>
                <el-button
                    v-if="related"
                    type="primary"
                    @click="relatedArticles">
                    相关知识
                </el-button>
            </template>
        </ont-management-dialog>
    </template>
</template>
<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElButton } from 'element-plus'
import { OntManagementDialog } from '@ontoaxis/ui'
import { fetchResource, resources, path, type Reference } from './api'
import { useQuery } from './use-query'
const props = defineProps<{ value: Reference; related?: boolean }>()
const kind = computed(() => props.value.kind as keyof typeof resources)
const router = useRouter()
const viewing = ref(false)
const {
    data: entry,
    loading,
    load,
} = useQuery(
    () => [kind.value, props.value.refId],
    (s) => fetchResource(kind.value, props.value.refId, s)
)
const field = computed(() =>
    kind.value === 'PROPERTY'
        ? entry.value?.fields.find((p) => p.code === props.value.property)
              ?.name || '属性不可用'
        : ''
)
function relatedArticles() {
    const { kind, refId, property } = props.value
    viewing.value = false
    void router.push({ path, query: { kind, refId, property } })
}
</script>
<style scoped>
.ont-reference {
    white-space: normal;
    height: auto;
    overflow-wrap: anywhere;
    text-align: left;
    line-height: 1.5;
}
</style>
