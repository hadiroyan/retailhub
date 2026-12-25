<template>
    <article class="flex flex-col rounded-xl border border-line bg-card p-4">
        <div class="flex items-start justify-between gap-3">
            <div class="min-w-0">
                <h2 class="font-semibold wrap-anywhere">{{ store.name }}</h2>
                <p class="truncate text-xs text-muted">{{ store.slug }}</p>
            </div>
            <StatusLabel :status="store.status" class="shrink-0" />
        </div>
        <p v-if="store.description" class="mt-3 line-clamp-2 text-sm text-muted">{{ store.description }}</p>
        <p class="mt-3 mb-4 line-clamp-2 text-sm wrap-anywhere" :class="store.address ? '' : 'text-muted'">
            {{ store.address || t('store.noAddress') }}
        </p>
        <div class="mt-auto flex items-center gap-1 border-t border-line/60 pt-3">
            <slot name="actions"></slot>
        </div>
    </article>
</template>

<script setup>
import { t } from '../../i18n';
import StatusLabel from './StatusLabel.vue';

defineProps({
    store: {
        type: Object,
        required: true,
    },
});
</script>
