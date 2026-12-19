<template>
    <section>
        <strong>{{ plan.name }} · {{ totalRuns(plan) }} 组组合</strong>
        <article
            v-for="(group, index) in combinations"
            :key="index">
            <strong>组合 {{ index + 1 }}</strong>
            <p
                v-for="step in group"
                :key="step.block">
                <b>
                    {{ step.block }} · {{ step.model.model }} · V{{
                        step.model.providerVersion
                    }}
                    · 提示词 {{ step.number }}
                </b>
                <br />
                {{ step.prompt }}
            </p>
        </article>
    </section>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { type Plan, totalRuns } from './eval-api'
const { plan } = defineProps<{ plan: Plan }>()
const combinations = computed(() => {
    if (totalRuns(plan) > 6) return []
    const dimensions = [plan, ...(plan.layers ?? [])].map((layer) =>
        layer.models.flatMap((model) =>
            layer.prompts.map((prompt, i) => ({
                block: layer.block,
                model,
                prompt,
                number: i + 1,
            }))
        )
    )
    return dimensions.reduce<typeof dimensions>(
        (groups, choices) =>
            groups.flatMap((group) =>
                choices.map((choice) => [...group, choice])
            ),
        [[]]
    )
})
</script>
<style scoped>
section {
    line-height: 1.6;
    overflow-wrap: anywhere;
    margin: 12px 0;
}
article {
    margin-top: 10px;
    padding: 12px;
    background: var(--el-fill-color-light);
}
p {
    white-space: pre-wrap;
    margin: 6px 0;
}
</style>
