<template>
    <CustomerLayout>
        <div class="mx-auto max-w-7xl px-4 py-8 sm:px-6 lg:px-8">
            <ListState :loading="loading" :error="error" :empty="!store" icon="fa-store-slash"
                :title="t('shop.storeNotFound')" :text="t('shop.storeNotFoundText')" @retry="fetchStore">
                <template #action>
                    <BaseButton @click="router.push({ name: ROUTE_NAMES.EXPLORE })">{{ t('shop.toExplore') }}</BaseButton>
                </template>

                <header class="mb-8">
                    <div class="flex flex-wrap items-center gap-x-4 gap-y-1">
                        <h1 class="text-2xl font-bold wrap-anywhere">{{ store.name }}</h1>
                        <!-- Buyers only see active stores, the owner also sees a closed one -->
                        <StatusLabel v-if="store.status !== STORE_STATUS.ACTIVE" :status="store.status" />
                    </div>
                    <p v-if="store.description" class="mt-1 max-w-2xl text-sm whitespace-pre-line text-muted wrap-anywhere">
                        {{ store.description }}
                    </p>
                    <ul class="mt-3 flex flex-wrap gap-x-6 gap-y-2 text-sm text-muted">
                        <li v-if="store.address" class="wrap-anywhere">
                            <i class="fa-solid fa-location-dot mr-2" aria-hidden="true"></i>{{ store.address }}
                        </li>
                        <li v-if="store.phone">
                            <a :href="`tel:${store.phone}`" class="hover:text-brand hover:underline">
                                <i class="fa-solid fa-phone mr-2" aria-hidden="true"></i>{{ store.phone }}
                            </a>
                        </li>
                        <li v-if="store.email" class="wrap-anywhere">
                            <a :href="`mailto:${store.email}`" class="hover:text-brand hover:underline">
                                <i class="fa-solid fa-envelope mr-2" aria-hidden="true"></i>{{ store.email }}
                            </a>
                        </li>
                    </ul>
                </header>

                <ProductList :url="API_ENDPOINTS.PRODUCTS.BASE(store.id)" :store="store"
                    :empty-text="t('product.storeEmptyText')" />
            </ListState>
        </div>
    </CustomerLayout>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import CustomerLayout from '../../layouts/CustomerLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import ListState from '../../components/common/ListState.vue';
import StatusLabel from '../../components/common/StatusLabel.vue';
import ProductList from '../../components/shop/ProductList.vue';
import api from '../../services/api';
import { t } from '../../i18n';
import { API_ENDPOINTS, ROUTE_NAMES, STORE_STATUS } from '../../utils/constants';

const route = useRoute();
const router = useRouter();

const store = ref(null);
const loading = ref(true);
const error = ref(null);

const fetchStore = async () => {
    loading.value = true;
    error.value = null;
    try {
        store.value = (await api.get(API_ENDPOINTS.STORES.BY_SLUG(route.params.slug))).data.data;
    } catch (err) {
        if (err.response?.status !== 404) error.value = err.response?.data?.message || 'Failed to load store';
    } finally {
        loading.value = false;
    }
};

onMounted(fetchStore);
</script>
