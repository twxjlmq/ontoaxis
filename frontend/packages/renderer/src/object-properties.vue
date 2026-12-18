<template>
    <div class="ont-object-properties">
        <strong>
            <ont-icon name="lucide:box" />
            {{ row.title || row.businessKey }}
        </strong>
        <dl>
            <div
                v-for="property in fields.filter((p) => p.display !== 'HIDDEN')"
                :key="property.code">
                <dt>{{ property.name }}</dt>
                <dd>
                    <ont-object-value
                        :property="property"
                        :values="row.properties" />
                </dd>
            </div>
        </dl>
    </div>
</template>
<script lang="ts" setup>
import type { components } from '@ontoaxis/contract/management'
import { OntIcon } from '@ontoaxis/ui'
import OntObjectValue from './object-value.vue'
defineOptions({ name: 'OntObjectProperties' })
type Schema = components['schemas']
defineProps<{
    fields: Schema['ObjectPropertyVO'][]
    row: Schema['ObjectInstanceVO']
}>()
</script>
<style scoped>
.ont-object-properties {
    overflow-wrap: anywhere;
}
strong {
    display: flex;
    gap: 8px;
    align-items: center;
}
dl {
    display: grid;
    gap: 10px;
    grid-template-columns: repeat(auto-fit, minmax(min(180px, 100%), 1fr));
    margin: 14px 0 0;
}
dt {
    font-size: 12px;
    color: var(--el-text-color-secondary);
}
dd {
    margin: 4px 0;
}
</style>
