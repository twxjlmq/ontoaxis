<template>
    <dl class="ont-record-details">
        <dt>创建人</dt>
        <dd>{{ recordCreator(record) }}</dd>
        <dt>创建时间</dt>
        <dd>
            {{ formatRecordTime(record.audit?.createTime) }}
        </dd>
        <dt>更新人</dt>
        <dd>
            {{ recordUpdater(record) || '—' }}
        </dd>
        <dt>更新时间</dt>
        <dd>
            {{ formatRecordTime(record.audit?.updateTime) }}
        </dd>
    </dl>
</template>
<script lang="ts" setup>
import {
    recordCreator,
    recordUpdater,
    formatRecordTime,
    type RecordDisplay,
} from './record-display'
defineOptions({ name: 'OntRecordDetails' })
defineProps<{ record: RecordDisplay }>()
</script>
<style scoped>
.ont-record-details {
    display: grid;
    grid-template-columns: max-content minmax(0, 1fr);
    align-items: baseline;
    gap: 6px 14px;
    padding-top: 12px;
    margin: 12px 0;
    border-top: 1px solid var(--el-border-color-lighter);
    font-size: var(--el-font-size-small);
    line-height: 1.5;
    color: var(--el-text-color-regular);
}
dt {
    color: var(--el-text-color-secondary);
}
dd {
    margin: 0;
    overflow-wrap: anywhere;
}
</style>
