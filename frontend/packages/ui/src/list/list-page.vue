<template>
    <section class="ont-list-page">
        <header class="ont-list-heading">
            <h2>{{ title }}</h2>
            <p v-if="description">{{ description }}</p>
        </header>
        <el-card
            class="ont-list-card"
            body-class="ont-card-table">
            <template
                v-if="searchLabel || $slots.filters || $slots.actions"
                #header>
                <form
                    class="ont-list-toolbar"
                    @submit.prevent="emit('search')">
                    <div
                        v-if="searchLabel || $slots.filters"
                        class="ont-list-filters">
                        <slot name="filters">
                            <label
                                class="ont-list-search-field"
                                :for="searchInputId">
                                <span>{{ searchLabel }}</span>
                                <el-input
                                    :id="searchInputId"
                                    v-model="query"
                                    class="ont-list-search-input"
                                    :placeholder="searchPlaceholder"
                                    clearable />
                            </label>
                            <el-button
                                native-type="submit"
                                :loading="loading">
                                <template #icon>
                                    <ont-icon name="lucide:search" />
                                </template>
                                搜索
                            </el-button>
                        </slot>
                    </div>
                    <div
                        v-if="$slots.actions"
                        class="ont-list-toolbar-actions">
                        <slot name="actions" />
                    </div>
                </form>
            </template>
            <div
                v-if="error"
                class="ont-list-error">
                <el-alert
                    :title="error"
                    type="error"
                    :closable="false" />
                <el-button @click="emit('retry')">
                    <template #icon>
                        <ont-icon name="lucide:rotate-cw" />
                    </template>
                    重试
                </el-button>
            </div>
            <p
                v-if="loading"
                class="ont-list-loading"
                role="status">
                {{ loadingText }}
            </p>
            <slot v-else />
            <template
                v-if="total !== undefined || $slots.footer"
                #footer>
                <footer class="ont-list-footer">
                    <slot name="footer">
                        <el-pagination
                            :current-page="page"
                            :page-size="pageSize"
                            :total="total"
                            layout="total, prev, pager, next"
                            @current-change="emit('page-change', $event)" />
                    </slot>
                </footer>
            </template>
        </el-card>
        <slot name="overlays" />
    </section>
</template>
<script lang="ts" setup>
import { useId } from 'vue'
import { ElAlert, ElButton, ElCard, ElInput, ElPagination } from 'element-plus'
import OntIcon from '../icon.vue'

defineOptions({ name: 'OntListPage' })
withDefaults(
    defineProps<{
        title: string
        description?: string
        searchLabel?: string
        searchPlaceholder?: string
        loading?: boolean
        loadingText?: string
        error?: string
        page?: number
        pageSize?: number
        total?: number
    }>(),
    { loading: false, loadingText: '正在加载…', page: 1, pageSize: 20 }
)
const query = defineModel<string>({ default: '' })
const emit = defineEmits<{
    search: []
    retry: []
    'page-change': [page: number]
}>()
const searchInputId = `ont-list-search-${useId()}`
</script>
<style scoped src="./list-page.css"></style>
