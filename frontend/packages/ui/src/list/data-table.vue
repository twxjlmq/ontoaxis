<template>
    <el-table
        :data="data"
        :row-key="rowKey"
        :default-expand-all="defaultExpandAll"
        :empty-text="emptyText"
        class="ont-data-table"
        :cell-style="{ padding: '12px 0' }"
        :header-cell-style="{ fontWeight: 500 }">
        <slot />
    </el-table>
</template>
<script lang="ts" setup generic="Row extends object">
import { ElTable } from 'element-plus'

defineOptions({ name: 'OntDataTable' })
withDefaults(
    defineProps<{
        data: Row[]
        rowKey?: string
        defaultExpandAll?: boolean
        emptyText?: string
    }>(),
    { defaultExpandAll: false, emptyText: '暂无数据' }
)
</script>
<style scoped>
.ont-data-table {
    --el-table-header-bg-color: var(--el-fill-color-light);
    --el-table-header-text-color: var(--el-text-color-secondary);
    --el-table-border-color: var(--el-border-color-lighter);
}
</style>
