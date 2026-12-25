<template>
    <CustomerLayout>
        <div class="mx-auto max-w-6xl px-4 py-6 sm:px-6 sm:py-8">
            <button type="button" class="mb-4 flex h-10 items-center gap-2 rounded-lg text-sm text-muted hover:text-ink"
                @click="goBack">
                <i class="fa-solid fa-arrow-left" aria-hidden="true"></i>{{ t('error.back') }}
            </button>

            <ListState :loading="loading" :error="error" :empty="!product" icon="fa-box-open"
                :title="t('shop.productNotFound')" :text="t('shop.productNotFoundText')" @retry="fetchProduct">
                <template #action>
                    <BaseButton @click="router.push({ name: ROUTE_NAMES.EXPLORE })">{{ t('shop.toExplore') }}</BaseButton>
                </template>

                <div class="grid gap-6 md:grid-cols-2 md:gap-10">
                    <!-- On a wide screen the photo is as high as the window allows, so every photo can be chosen without scrolling -->
                    <div class="flex flex-col gap-3 md:flex-row-reverse md:items-start md:justify-end">
                        <ProductPhoto :src="selectedImage ?? product.imageUrls?.[0]" :alt="product.name"
                            class="rounded-xl border border-line md:max-w-[max(18rem,calc(100dvh-11rem))] md:flex-1" />
                        <div v-if="product.imageUrls?.length > 1"
                            class="grid shrink-0 grid-cols-5 gap-2 md:w-14 md:grid-cols-1 lg:w-16">
                            <button v-for="(url, index) in product.imageUrls" :key="url" type="button"
                                class="overflow-hidden rounded-lg border-2"
                                :class="(selectedImage ?? product.imageUrls[0]) === url ? 'border-brand' : 'border-line'"
                                :aria-label="t('product.image', { number: index + 1 })"
                                :aria-pressed="(selectedImage ?? product.imageUrls[0]) === url" @click="selectedImage = url">
                                <ProductPhoto :src="url" />
                            </button>
                        </div>
                    </div>

                    <div>
                        <h1 class="text-2xl font-bold wrap-anywhere">{{ product.name }}</h1>
                        <p class="mt-3 inline-block rounded-md bg-tag px-3 py-1 text-3xl font-bold wrap-anywhere">
                            {{ formatCurrency(product.price) }}
                        </p>
                        <p class="mt-3 mb-4 text-sm font-medium"
                            :class="product.stockQuantity > 5 ? 'text-success' : 'text-danger'">
                            {{ product.stockQuantity > 0
                                ? t('stock.available', { count: product.stockQuantity }) : t('stock.outText') }}
                        </p>

                        <CartControl :product="product" :store="product.store" large />
                        <BaseButton v-if="cartStore.isInCart(product.id, product.store.id)" class="mt-3" size="lg" full-width
                            @click="router.push({ name: ROUTE_NAMES.CART })">
                            {{ t('cart.view') }}
                        </BaseButton>

                        <dl class="mt-6 space-y-2 text-sm">
                            <div v-if="product.category" class="flex gap-4">
                                <dt class="w-20 shrink-0 text-muted">{{ t('product.category') }}</dt>
                                <dd class="wrap-anywhere">{{ product.category.name }}</dd>
                            </div>
                            <div class="flex gap-4">
                                <dt class="w-20 shrink-0 text-muted">SKU</dt>
                                <dd class="wrap-anywhere">{{ product.sku }}</dd>
                            </div>
                        </dl>
                        <p v-if="product.description" class="mt-4 text-sm leading-relaxed whitespace-pre-line wrap-anywhere">
                            {{ product.description }}
                        </p>

                        <div class="mt-6 flex items-center justify-between gap-4 rounded-xl border border-line bg-card p-4 text-sm">
                            <div class="min-w-0">
                                <p class="text-xs text-muted">{{ t('shop.soldBy') }}</p>
                                <p class="font-semibold wrap-anywhere">{{ product.store.name }}</p>
                                <p v-if="product.store.address" class="mt-0.5 line-clamp-2 text-muted wrap-anywhere">
                                    {{ product.store.address }}
                                </p>
                            </div>
                            <RouterLink :to="{ name: ROUTE_NAMES.STORE_DETAIL, params: { slug: product.store.slug } }"
                                class="shrink-0 rounded-md font-semibold text-brand hover:underline">
                                {{ t('shop.viewStore') }}
                            </RouterLink>
                        </div>
                    </div>
                </div>

                <section v-if="others.length" class="mt-12">
                    <h2 class="mb-4 text-lg font-semibold">{{ t('shop.others') }}</h2>
                    <div class="grid grid-cols-2 gap-3 sm:gap-4 md:grid-cols-4">
                        <ProductCard v-for="other in others" :key="other.id" :product="other" :store="product.store" />
                    </div>
                </section>
            </ListState>
        </div>
    </CustomerLayout>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import CustomerLayout from '../../layouts/CustomerLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import ListState from '../../components/common/ListState.vue';
import CartControl from '../../components/shop/CartControl.vue';
import ProductCard from '../../components/shop/ProductCard.vue';
import ProductPhoto from '../../components/shop/ProductPhoto.vue';
import api from '../../services/api';
import { t } from '../../i18n';
import { useCartStore } from '../../stores/cartStore';
import { API_ENDPOINTS, ROUTE_NAMES } from '../../utils/constants';
import { formatCurrency } from '../../utils/helper';

const route = useRoute();
const router = useRouter();
const cartStore = useCartStore();

const product = ref(null);
const loading = ref(true);
const error = ref(null);
const selectedImage = ref(null);

const others = ref([]);
const OTHERS = 4;

const isShown = (sku) => product.value?.sku === sku && route.params.sku === sku;

const fetchProduct = async () => {
    const { storeSlug, sku } = route.params;
    const isOld = () => route.params.sku !== sku || route.params.storeSlug !== storeSlug;
    loading.value = true;
    error.value = null;
    product.value = null;
    selectedImage.value = null;
    others.value = [];
    try {
        // The product address needs the store id, and its answer has no store
        const store = (await api.get(API_ENDPOINTS.STORES.BY_SLUG(storeSlug))).data.data;
        const response = await api.get(API_ENDPOINTS.PRODUCTS.BY_SKU(store.id, sku));
        if (isOld()) return;
        product.value = { ...response.data.data, store };
        fetchOthers(store.id, sku);
    } catch (err) {
        if (isOld()) return;
        if (err.response?.status !== 404) error.value = err.response?.data?.message || 'Failed to load product';
    }
    loading.value = false;
};

const fetchOthers = async (storeId, sku) => {
    try {
        // One more than is shown, because this product can be among them
        const response = await api.get(API_ENDPOINTS.PRODUCTS.BASE(storeId), { params: { page: 0, size: OTHERS + 1 } });
        if (!isShown(sku)) return;
        others.value = response.data.data.content.filter((other) => other.sku !== sku).slice(0, OTHERS);
    } catch {
        // Only an extra: the product itself is on the page
    }
};

// Opened from a shared link there is no page of this app to go back to
const goBack = () => {
    if (window.history.state?.back) router.back();
    else router.push({ name: ROUTE_NAMES.EXPLORE });
};

onMounted(fetchProduct);
// A card of another product opens this same page
watch(() => [route.params.storeSlug, route.params.sku], ([, sku]) => {
    if (sku) fetchProduct();
});
</script>
