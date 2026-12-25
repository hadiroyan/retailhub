<template>
    <BaseModal v-model="open" size="sm" :title="t(`storeStatus.${targetStatus}.title`)" :subtitle="storeName"
        :submit-variant="targetStatus === STORE_STATUS.SUSPEND ? 'danger' : 'primary'"
        :submit-label="t(`storeStatus.${targetStatus}.confirm`)" :loading="loading" :error="error"
        @submit="$emit('confirm', targetStatus)">
        <p class="text-muted">{{ t(`storeStatus.${targetStatus}.text`) }}</p>
    </BaseModal>
</template>

<script setup>
import { t } from '../../i18n';
import { STORE_STATUS } from '../../utils/constants';
import BaseModal from '../common/BaseModal.vue';

const open = defineModel({ type: Boolean, required: true });
defineProps({
    targetStatus: { type: String, required: true }, // ACTIVE, CLOSED, SUSPEND
    storeName: { type: String, default: null },
    loading: { type: Boolean, default: false },
    error: { type: String, default: null },
});
defineEmits(['confirm']);
</script>
