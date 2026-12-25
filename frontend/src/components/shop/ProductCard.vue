<template>
    <article class="relative flex flex-col overflow-hidden rounded-xl border border-line bg-card transition-colors hover:border-brand">
        <ProductPhoto :src="product.imageUrls?.[0]" class="border-b border-line/60" :class="{ 'opacity-50': product.stockQuantity <= 0 }" />

        <div class="flex flex-1 flex-col p-3 sm:p-4">
            <h2 class="line-clamp-2 text-sm font-medium wrap-anywhere">
                <!-- The link covers the whole card, the store link and the cart buttons lie above it -->
                <RouterLink class="after:absolute after:inset-0"
                    :to="{ name: ROUTE_NAMES.PRODUCT_DETAIL, params: { storeSlug: store.slug, sku: product.sku } }">
                    {{ product.name }}
                </RouterLink>
            </h2>
            <RouterLink v-if="showStore" :to="{ name: ROUTE_NAMES.STORE_DETAIL, params: { slug: store.slug } }"
                class="relative z-10 mt-1 max-w-full truncate self-start text-xs text-muted hover:text-brand hover:underline">
                {{ store.name }}
            </RouterLink>

            <div class="mt-auto mb-3 flex flex-wrap items-center gap-x-3 gap-y-1 pt-3">
                <p class="rounded bg-tag px-2 py-0.5 font-bold wrap-anywhere max-[22rem]:px-1.5 max-[22rem]:text-[0.8rem] sm:text-lg">{{ formatCurrency(product.price) }}</p>
                <p v-if="product.stockQuantity > 0 && product.stockQuantity <= 5" class="text-xs font-medium text-danger">
                    {{ t('stock.left', { count: product.stockQuantity }) }}
                </p>
            </div>
            <CartControl :product="product" :store="store" class="relative z-10" />
        </div>
    </article>
</template>

<script setup>
import { t } from '../../i18n';
import { ROUTE_NAMES } from '../../utils/constants';
import { formatCurrency } from '../../utils/helper';
import CartControl from './CartControl.vue';
import ProductPhoto from './ProductPhoto.vue';

defineProps({
    product: { type: Object, required: true },
    store: { type: Object, required: true },
    showStore: { type: Boolean, default: false },
});
</script>
