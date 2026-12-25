<template>
    <div class="rounded-xl border border-line bg-card p-5 lg:sticky lg:top-24">
        <h2 class="font-semibold">{{ t('cart.summary') }}</h2>
        <ul v-if="cartStores.length > 1" class="mt-4 space-y-2 text-sm">
            <li v-for="group in cartStores" :key="group.storeId" class="flex justify-between gap-4">
                <span class="min-w-0 text-muted wrap-anywhere">{{ group.storeName }}</span>
                <span class="shrink-0">{{ formatCurrency(group.subtotal) }}</span>
            </li>
        </ul>
        <div class="my-4 border-t border-line pt-4">
            <p class="flex flex-wrap items-center justify-between gap-2 font-semibold">
                {{ t('common.total') }}
                <span class="rounded-md bg-tag px-2 py-0.5 text-xl font-bold wrap-anywhere">{{ formatCurrency(totalPrice) }}</span>
            </p>
            <p v-if="cartStores.length > 1" class="mt-2 text-xs text-muted">
                {{ t('cart.perStore', { count: cartStores.length }) }}
            </p>
        </div>
        <slot></slot>
    </div>
</template>

<script setup>
import { storeToRefs } from 'pinia';
import { t } from '../../i18n';
import { useCartStore } from '../../stores/cartStore';
import { formatCurrency } from '../../utils/helper';

const { cartStores, totalPrice } = storeToRefs(useCartStore());
</script>
