<template>
    <BaseModal v-model="open" size="sm" :title="t('demo.welcome')" :subtitle="t(`role.${userRole}`)"
        :cancel-label="t('demo.start')">
        <p class="font-medium">{{ t('demo.canTry') }}</p>
        <ul class="mt-2 list-disc space-y-1 pl-5">
            <li v-for="n in 3" :key="n">{{ t(`demo.${userRole}.${n}`) }}</li>
        </ul>
        <p class="mt-4 text-muted">{{ t('demo.shared') }}</p>
    </BaseModal>
</template>

<script setup>
import { storeToRefs } from 'pinia';
import { t } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import BaseModal from '../common/BaseModal.vue';

const open = defineModel({ type: Boolean, required: true });
const { userRole } = storeToRefs(useAuthStore());
</script>
