<template>
    <nav v-if="total > size" class="mt-4 flex items-center justify-between gap-3" :aria-label="t('page.label')">
        <p class="text-sm text-muted">
            {{ t('page.range', { from: page * size + 1, to: Math.min((page + 1) * size, total), total }) }}
        </p>
        <div class="flex gap-2">
            <BaseButton variant="outline" :title="t('page.previous')" :aria-label="t('page.previous')"
                :disabled="page === 0" @click="$emit('change', page - 1)">
                <i class="fa-solid fa-chevron-left" aria-hidden="true"></i>
            </BaseButton>
            <BaseButton variant="outline" :title="t('page.next')" :aria-label="t('page.next')"
                :disabled="(page + 1) * size >= total" @click="$emit('change', page + 1)">
                <i class="fa-solid fa-chevron-right" aria-hidden="true"></i>
            </BaseButton>
        </div>
    </nav>
</template>

<script setup>
import { t } from '../../i18n';
import BaseButton from './BaseButton.vue';

defineProps({
    page: { type: Number, required: true }, // The first page is 0
    size: { type: Number, required: true },
    total: { type: Number, required: true },
});
defineEmits(['change']);
</script>
