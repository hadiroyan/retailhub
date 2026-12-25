<template>
    <BaseModal v-model="open" size="sm" :title="title" submit-variant="danger"
        :submit-label="confirmLabel || t('common.delete')" :cancel-label="cancelLabel" :loading="loading" :error="error"
        @submit="$emit('confirm')">
        <p class="text-muted">{{ description }}</p>
    </BaseModal>
</template>

<script setup>
import { t } from '../../i18n';
import BaseModal from '../common/BaseModal.vue';

const open = defineModel({ type: Boolean, required: true });
defineProps({
    title: { type: String, required: true },
    description: { type: String, required: true },
    confirmLabel: { type: String, default: null },
    cancelLabel: { type: String, default: null },
    loading: { type: Boolean, default: false },
    error: { type: String, default: null },
});
defineEmits(['confirm']);
</script>
