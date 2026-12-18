<template>
    <el-table
        :data="data"
        :size="size"
        :row-key="rowKey"
        :default-expand-all="defaultExpandAll"
        :empty-text="emptyText"
        class="ont-data-table"
        :cell-style="size === 'small' ? undefined : { padding: '14px 0' }"
        :header-cell-style="
            size === 'small'
                ? undefined
                : { fontWeight: 600, padding: '11px 0' }
        ">
        <slot />
    </el-table>
</template>
<script lang="ts" setup generic="Row extends object">
import { ElTable } from 'element-plus'

defineOptions({ name: 'OntDataTable' })
withDefaults(
    defineProps<{
        data: Row[]
        size?: 'large' | 'default' | 'small'
        rowKey?: string
        defaultExpandAll?: boolean
        emptyText?: string
    }>(),
    { defaultExpandAll: false, emptyText: '暂无数据' }
)
</script>
