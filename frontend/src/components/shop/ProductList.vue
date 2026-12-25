<template>
    <div>
        <div class="mb-6 flex flex-col gap-3 sm:flex-row">
            <input v-model="search" type="search" class="form-field sm:flex-1" :placeholder="t('shop.search')"
                :aria-label="t('shop.search')" @input="onSearchInput" />
            <select v-model="sort" class="form-field sm:w-52" :aria-label="t('product.sortDefault')" @change="showFirstPage">
                <option value="">{{ t('product.sortDefault') }}</option>
                <option value="asc">{{ t('product.sortAsc') }}</option>
                <option value="desc">{{ t('product.sortDesc') }}</option>
            </select>
        </div>

        <ListState :loading="loading" :error="error" :empty="!products.length" :filtered="!!search.trim()" icon="fa-box"
            :title="t('product.empty')" :text="emptyText" @retry="load" @reset="resetSearch">
            <div class="grid grid-cols-2 gap-3 sm:gap-4 md:grid-cols-3 lg:grid-cols-4">
                <ProductCard v-for="product in products" :key="product.id" :product="product"
                    :store="store ?? product.store" :show-store="!store" />
            </div>
            <PaginationBar :page="page" :size="PAGE_SIZE" :total="total" @change="changePage" />
        </ListState>
    </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref, watch } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import ListState from '../common/ListState.vue';
import PaginationBar from '../common/PaginationBar.vue';
import ProductCard from './ProductCard.vue';
import api from '../../services/api';
import { t } from '../../i18n';

const PAGE_SIZE = 20;

const props = defineProps({
    url: { type: String, required: true },
    emptyText: { type: String, required: true },
    // Without a store the products bring their own store
    store: { type: Object, default: null },
});

const route = useRoute();
const router = useRouter();
const routeName = route.name;

const products = ref([]);
const total = ref(0);
const loading = ref(true);
const error = ref(null);
const search = ref('');
const sort = ref('');
const page = ref(0);

// The search, order and page are kept in the address, so Back, a refresh and a shared link show the same list
const readAddress = () => {
    const { q, sort: order, page: number } = route.query;
    search.value = typeof q === 'string' ? q : '';
    sort.value = ['asc', 'desc'].includes(order) ? order : '';
    page.value = Math.max(Number.parseInt(number) || 1, 1) - 1;
};
const address = () => ({
    ...(search.value.trim() && { q: search.value.trim() }),
    ...(sort.value && { sort: sort.value }),
    ...(page.value && { page: String(page.value + 1) }),
});

let lastRequest = 0;
const load = async () => {
    const request = ++lastRequest;
    loading.value = true;
    error.value = null;
    try {
        const response = await api.get(props.url, {
            params: {
                page: page.value,
                size: PAGE_SIZE,
                name: search.value.trim() || undefined,
                sortByPrice: sort.value || undefined,
            },
        });
        // A slow answer to an older search must not replace the newer one
        if (request !== lastRequest) return;
        const { content, totalElements } = response.data.data;
        // An old link to a page that no longer exists
        if (!content.length && page.value > 0) return showFirstPage();
        products.value = content;
        total.value = totalElements;
    } catch (err) {
        if (request !== lastRequest) return;
        error.value = err.response?.data?.message || 'Failed to load products';
    }
    loading.value = false;
};

let timer;
const showFirstPage = () => {
    clearTimeout(timer);
    page.value = 0;
    router.replace({ query: address() });
    return load();
};
const onSearchInput = () => {
    clearTimeout(timer);
    timer = setTimeout(showFirstPage, 400);
};
const resetSearch = () => {
    search.value = '';
    showFirstPage();
};
const changePage = (number) => {
    clearTimeout(timer);
    page.value = number;
    router.push({ query: address() });
    load();
};

// Back, Forward, or the menu link to this same page
watch(() => route.query, (query) => {
    if (route.name !== routeName || new URLSearchParams(query).toString() === new URLSearchParams(address()).toString()) return;
    clearTimeout(timer);
    readAddress();
    load();
});

onMounted(() => {
    readAddress();
    load();
});
onUnmounted(() => {
    clearTimeout(timer);
    lastRequest++;
});
</script>
