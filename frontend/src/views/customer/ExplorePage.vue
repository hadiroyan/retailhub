<template>
    <CustomerLayout>
        <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
            <h1 class="text-2xl font-bold">{{ t('nav.explore') }}</h1>
            <p class="mt-0.5 mb-6 text-sm text-muted">{{ t('shop.text') }}</p>
            <ProductList :url="API_ENDPOINTS.EXPLORE.PRODUCTS" :empty-text="t('product.exploreEmptyText')" />
        </div>
    </CustomerLayout>
</template>

<script setup>
import CustomerLayout from '../../layouts/CustomerLayout.vue';
import ProductList from '../../components/shop/ProductList.vue';
import { t } from '../../i18n';
import { API_ENDPOINTS } from '../../utils/constants';
</script>
