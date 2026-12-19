<template>
    <ont-data-table
        :data="rows"
        row-key="code"
        size="small"
        empty-text="没有属性差异">
        <column
            label="属性"
            prop="name"
            min-width="94" />
        <column
            label="原值"
            prop="before"
            min-width="120" />
        <column
            label="新值"
            prop="after"
            min-width="120" />
    </ont-data-table>
</template>
<script lang="ts" setup>
import { computed } from 'vue'
import { ElTableColumn } from 'element-plus'
import { OntDataTable } from '@ontoaxis/ui'
import type { Result } from './api'
import type { Property } from '../types/api'
const { result, properties } = defineProps<{
    result: Result
    properties?: Property[]
}>()
const rows = computed(() =>
    [...new Set([...Object.keys(result.before), ...Object.keys(result.after)])]
        .filter(
            (code) =>
                !properties ||
                properties.some(
                    (p) => p.code === code && p.display !== 'HIDDEN'
                )
        )
        .filter((code) => result.before[code] !== result.after[code])
        .map((code) => ({
            code,
            name: properties?.find((p) => p.code === code)?.name ?? code,
            before: result.before[code] || '—',
            after: result.after[code] || '—',
        }))
)
const Column = ElTableColumn<(typeof rows.value)[number]>
</script>
