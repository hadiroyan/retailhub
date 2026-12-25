<template>
    <BaseModal v-model="open" :title="t('order.detail')" :subtitle="order?.orderNumber">
        <dl class="space-y-3 [&>div]:flex [&>div]:justify-between [&>div]:gap-4 [&_dd]:text-right [&_dd]:font-medium [&_dd]:wrap-anywhere [&_dt]:shrink-0 [&_dt]:text-muted">
            <div>
                <dt>{{ t('common.status') }}</dt>
                <dd><StatusLabel :status="order?.status" /></dd>
            </div>
            <div v-if="showStore">
                <dt>{{ t('order.store') }}</dt>
                <dd>{{ order?.store?.name }}</dd>
            </div>
            <div>
                <dt>{{ t('order.recipient') }}</dt>
                <dd>{{ order?.recipientName }}</dd>
            </div>
            <div>
                <dt>{{ t('common.phone') }}</dt>
                <dd>{{ order?.phone }}</dd>
            </div>
            <div>
                <dt>{{ t('order.address') }}</dt>
                <dd>{{ order?.shippingAddress }}</dd>
            </div>
            <div v-if="order?.trackingNumber">
                <dt>{{ t('order.tracking') }}</dt>
                <dd>{{ order.trackingNumber }}</dd>
            </div>
            <div v-if="order?.notes">
                <dt>{{ t('common.notes') }}</dt>
                <dd>{{ order.notes }}</dd>
            </div>
        </dl>

        <ul class="mt-5 space-y-3 border-t border-line/60 pt-4" :aria-label="t('common.items')">
            <li v-for="item in order?.items" :key="item.id" class="flex gap-3">
                <div class="flex size-10 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-ink/5">
                    <img v-if="item.imageUrl" :src="getImageUrl(item.imageUrl)" :alt="item.name"
                        class="size-full object-cover" />
                    <i v-else class="fa-solid fa-box text-field" aria-hidden="true"></i>
                </div>
                <div class="min-w-0 flex-1">
                    <p class="font-medium wrap-anywhere">{{ item.name }}</p>
                    <p class="text-xs text-muted">{{ item.quantity }} x {{ formatCurrency(item.unitPrice) }}</p>
                </div>
                <p class="shrink-0 font-medium">{{ formatCurrency(item.subtotal) }}</p>
            </li>
        </ul>

        <p class="mt-4 flex justify-between border-t border-line/60 pt-3 text-base font-semibold">
            <span>{{ t('common.total') }}</span>
            <span>{{ formatCurrency(order?.totalAmount) }}</span>
        </p>
    </BaseModal>
</template>

<script setup>
import { t } from '../../i18n';
import { formatCurrency, getImageUrl } from '../../utils/helper';
import BaseModal from '../common/BaseModal.vue';
import StatusLabel from '../common/StatusLabel.vue';

const open = defineModel({ type: Boolean, required: true });
defineProps({
    order: { type: Object, default: null },
    showStore: { type: Boolean, default: false },
});
</script>
