<template>
    <BaseModal v-model="open" :title="t('demo.title')" :subtitle="t('demo.text')" :cancel-label="t('demo.ownAccount')">
        <ul class="space-y-3">
            <li v-for="account in DEMO_ACCOUNTS" :key="account.email" class="rounded-lg border border-line p-3 sm:p-4">
                <p class="font-semibold">{{ t(`role.${account.role}`) }}</p>
                <dl class="mt-2 mb-3 space-y-1 [&>div]:flex [&>div]:gap-2 [&_dd]:font-medium [&_dd]:wrap-anywhere [&_dt]:w-18 [&_dt]:shrink-0 [&_dt]:text-muted">
                    <div>
                        <dt>{{ t('common.email') }}</dt>
                        <dd>{{ account.email }}</dd>
                    </div>
                    <div>
                        <dt>{{ t('auth.password') }}</dt>
                        <dd>{{ account.password }}</dd>
                    </div>
                </dl>
                <BaseButton variant="outline" size="sm" :aria-label="`${t('demo.use')}: ${t(`role.${account.role}`)}`"
                    @click="$emit('choose', account)">{{ t('demo.use') }}</BaseButton>
            </li>
        </ul>
    </BaseModal>
</template>

<script setup>
import { t } from '../../i18n';
import { DEMO_ACCOUNTS } from '../../utils/constants';
import BaseButton from '../common/BaseButton.vue';
import BaseModal from '../common/BaseModal.vue';

const open = defineModel({ type: Boolean, required: true });
defineEmits(['choose']);
</script>
