<template>
    <div v-if="loading" role="status" class="flex justify-center py-20">
        <i class="fa-solid fa-spinner fa-spin text-2xl text-brand" aria-hidden="true"></i>
        <span class="sr-only">{{ t('common.loading') }}</span>
    </div>

    <div v-else-if="error" role="alert"
        class="flex flex-wrap items-center justify-between gap-3 rounded-lg border border-danger/30 bg-danger/5 p-4 text-sm text-danger">
        <p>{{ tServer(error) }}</p>
        <BaseButton variant="outline" size="sm" @click="$emit('retry')">{{ t('error.retry') }}</BaseButton>
    </div>

    <div v-else-if="empty" class="flex flex-col items-center px-4 py-16 text-center">
        <i class="fa-solid mb-4 text-3xl text-field" :class="filtered ? 'fa-magnifying-glass' : icon"
            aria-hidden="true"></i>
        <h2 class="font-semibold">{{ filtered ? t('common.noMatch') : title }}</h2>
        <p class="mt-1 mb-4 max-w-sm text-sm text-muted">{{ filtered ? t('common.noMatchText') : text }}</p>
        <BaseButton v-if="filtered" variant="outline" @click="$emit('reset')">{{ t('common.clearFilter') }}</BaseButton>
        <slot v-else name="action"></slot>
    </div>

    <slot v-else></slot>
</template>

<script setup>
import { t, tServer } from '../../i18n';
import BaseButton from './BaseButton.vue';

defineProps({
    loading: { type: Boolean, default: false },
    error: { type: String, default: null },
    empty: { type: Boolean, default: false },
    // A search or filter is active, so an empty list does not mean there is no data
    filtered: { type: Boolean, default: false },
    icon: { type: String, required: true },
    title: { type: String, required: true },
    text: { type: String, required: true },
});
defineEmits(['retry', 'reset']);
</script>
