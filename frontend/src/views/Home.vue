<template>
    <CustomerLayout>
        <div class="mx-auto max-w-7xl px-4 pt-10 pb-14 sm:px-6 sm:pt-14 lg:px-8">
            <h1 class="max-w-4xl text-4xl leading-tight font-extrabold tracking-tight sm:text-5xl">{{ t('home.title') }}</h1>
            <p class="mt-3 max-w-xl text-muted sm:text-lg">{{ t('home.text') }}</p>
            <form role="search" class="mt-6 flex max-w-xl gap-2" @submit.prevent="searchProducts">
                <input v-model="search" type="search" class="form-field min-w-0 flex-1" :placeholder="t('shop.search')"
                    :aria-label="t('shop.search')" />
                <BaseButton type="submit">{{ t('home.search') }}</BaseButton>
            </form>

            <section class="mt-12">
                <div class="mb-4 flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
                    <h2 class="text-xl font-bold">{{ t('home.newest') }}</h2>
                    <RouterLink :to="{ name: ROUTE_NAMES.EXPLORE }" class="text-sm font-semibold text-brand hover:underline">
                        {{ t('home.all') }}
                    </RouterLink>
                </div>
                <ListState :loading="loading" :error="error" :empty="!products.length" icon="fa-box"
                    :title="t('product.empty')" :text="t('product.exploreEmptyText')" @retry="load">
                    <div class="grid grid-cols-2 gap-3 sm:gap-4 md:grid-cols-3 lg:grid-cols-4">
                        <ProductCard v-for="product in products" :key="product.id" :product="product"
                            :store="product.store" show-store />
                    </div>
                </ListState>
            </section>
        </div>

        <section v-if="!isAuthenticated" class="on-dark relative isolate overflow-hidden">
            <StreetScene />
            <div class="mx-auto max-w-7xl px-4 pt-12 pb-[38vw] sm:px-6 md:pt-16 md:pb-[22vw] lg:px-8">
                <h2 class="text-3xl font-extrabold tracking-tight">{{ t('home.owner') }}</h2>
                <p class="mt-2 max-w-xl text-muted">{{ t('home.ownerText') }}</p>
                <dl class="my-8 grid grid-cols-1 gap-6 md:grid-cols-3 md:gap-8">
                    <div v-for="item in ['stock', 'orders', 'team']" :key="item">
                        <dt class="font-semibold">{{ t(`home.${item}`) }}</dt>
                        <dd class="mt-1 text-sm text-muted">{{ t(`home.${item}Text`) }}</dd>
                    </div>
                </dl>
                <BaseButton size="lg" @click="router.push({ name: ROUTE_NAMES.REGISTER, query: { as: 'owner' } })">
                    {{ t('auth.registerOwner') }}
                </BaseButton>
            </div>
        </section>
    </CustomerLayout>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { useRouter } from 'vue-router';
import CustomerLayout from '../layouts/CustomerLayout.vue';
import BaseButton from '../components/common/BaseButton.vue';
import ListState from '../components/common/ListState.vue';
import StreetScene from '../components/layout/StreetScene.vue';
import ProductCard from '../components/shop/ProductCard.vue';
import api from '../services/api';
import { useAuthStore } from '../stores/auth';
import { API_ENDPOINTS, ROUTE_NAMES } from '../utils/constants';
import { t } from '../i18n';

const router = useRouter();
const { isAuthenticated } = storeToRefs(useAuthStore());

const search = ref('');
const searchProducts = () => {
    const q = search.value.trim();
    router.push({ name: ROUTE_NAMES.EXPLORE, query: q ? { q } : {} });
};

const products = ref([]);
const loading = ref(true);
const error = ref(null);

const load = async () => {
    loading.value = true;
    error.value = null;
    try {
        // Without an order the server answers with the newest products first
        const response = await api.get(API_ENDPOINTS.EXPLORE.PRODUCTS, { params: { page: 0, size: 8 } });
        products.value = response.data.data.content;
    } catch (err) {
        error.value = err.response?.data?.message || 'Failed to load products';
    } finally {
        loading.value = false;
    }
};

onMounted(load);
</script>
