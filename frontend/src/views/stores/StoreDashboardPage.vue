<template>
    <DashboardLayout>
        <ListState :loading="loading" :error="error" :empty="notFound" icon="fa-store-slash" :title="t('shop.storeNotFound')"
            :text="t('dashboard.notFoundText')" @retry="load">
            <template #action>
                <BaseButton @click="router.push({ name: ROUTE_NAMES.DASHBOARD })">{{ t('error.toDashboard') }}</BaseButton>
            </template>

            <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
                <div>
                    <h1 class="text-2xl font-bold">{{ t('nav.dashboard') }}</h1>
                    <p class="mt-0.5 text-sm text-muted">{{ t('dashboard.text') }}</p>
                </div>
                <RouterLink v-if="store?.status === STORE_STATUS.ACTIVE"
                    :to="{ name: ROUTE_NAMES.STORE_DETAIL, params: { slug: store.slug } }"
                    class="text-sm font-semibold text-brand hover:underline">
                    {{ t('dashboard.openShop') }}
                </RouterLink>
                <div v-else-if="store" class="flex flex-wrap items-center gap-x-3 text-sm">
                    <StatusLabel :status="store.status" />
                    <span class="text-muted">{{ t('dashboard.hidden') }}</span>
                </div>
            </div>

            <!-- What needs work now -->
            <ul class="grid grid-cols-2 gap-px overflow-hidden rounded-xl border border-line bg-line lg:grid-cols-4">
                <li v-for="task in tasks" :key="task.label" class="bg-card">
                    <RouterLink :to="task.to" class="flex h-full flex-col p-4 hover:bg-brand-soft sm:p-5">
                        <span class="text-3xl font-bold" :class="task.count ? task.color : 'text-muted'">{{ task.count ?? '-' }}</span>
                        <span class="mt-1 text-sm font-semibold">{{ t(task.label) }}</span>
                        <span class="text-xs text-muted">{{ t(task.text) }}</span>
                    </RouterLink>
                </li>
            </ul>

            <div class="mt-6 grid grid-cols-1 items-start gap-6 lg:grid-cols-3">
                <section class="min-w-0 rounded-xl border border-line bg-card lg:col-span-2">
                    <div class="flex flex-wrap items-center justify-between gap-x-4 border-b border-line/60 px-4 py-3">
                        <h2 class="font-semibold">{{ t('dashboard.newOrders') }}</h2>
                        <RouterLink v-if="pending.length" :to="page('ORDERS', { status: 'PENDING' })"
                            class="text-sm font-semibold text-brand hover:underline">{{ t('dashboard.allPending') }}</RouterLink>
                    </div>
                    <ul v-if="pending.length" class="divide-y divide-line/60 text-sm">
                        <li v-for="order in pending" :key="order.id" class="flex items-center justify-between gap-4 px-4 py-3">
                            <div class="min-w-0">
                                <p class="font-medium wrap-anywhere">{{ order.recipientName }}</p>
                                <p class="text-xs text-muted wrap-anywhere">{{ order.orderNumber }}, {{ formatDate(order.createdAt) }}</p>
                            </div>
                            <div class="shrink-0 text-right">
                                <p class="font-semibold">{{ formatCurrency(order.totalAmount) }}</p>
                                <p class="text-xs text-muted">{{ t('common.itemCount', { count: order.items?.length ?? 0 }) }}</p>
                            </div>
                        </li>
                    </ul>
                    <p v-else class="px-4 py-10 text-center text-sm text-muted">{{ t('dashboard.noPending') }}</p>
                </section>

                <section class="rounded-xl border border-line bg-card">
                    <h2 class="border-b border-line/60 px-4 py-3 font-semibold">{{ t('dashboard.contents') }}</h2>
                    <ul class="divide-y divide-line/60 text-sm">
                        <li v-for="item in contents" :key="item.label">
                            <RouterLink :to="item.to" class="flex justify-between gap-4 px-4 py-3 last:rounded-b-xl hover:bg-brand-soft">
                                {{ t(item.label) }}<span class="font-semibold">{{ item.count ?? '-' }}</span>
                            </RouterLink>
                        </li>
                    </ul>
                </section>
            </div>
        </ListState>
    </DashboardLayout>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import ListState from '../../components/common/ListState.vue';
import StatusLabel from '../../components/common/StatusLabel.vue';
import { orderService } from '../../services/orderService';
import { storeService } from '../../services/storeService';
import { useAuthStore } from '../../stores/auth';
import { useStoreStore } from '../../stores/storeStore';
import { ROLES, ROUTE_NAMES, STORE_STATUS } from '../../utils/constants';
import { formatCurrency, formatDate } from '../../utils/helper';
import { t } from '../../i18n';

const route = useRoute();
const router = useRouter();
const { activeStore } = storeToRefs(useStoreStore());
const { userRole } = storeToRefs(useAuthStore());

const storeId = route.params.storeId;
const loading = ref(true);
const error = ref(null);
const notFound = ref(false);
const store = ref(null);
const pending = ref([]);
// A number that could not be loaded stays undefined and shows as "-", not as 0
const counts = ref({});

// STAFF has no category and employee page
const isStaff = computed(() => userRole.value === ROLES.STAFF);
const page = (key, query) => ({
    name: ROUTE_NAMES[`${userRole.value === ROLES.OWNER ? '' : 'EMPLOYEE_'}STORE_${key}`],
    params: { storeId },
    query,
});

const tasks = computed(() => [
    { label: 'status.PENDING', text: 'dashboard.pendingText', count: counts.value.pending, color: 'text-[#a65f00]', to: page('ORDERS', { status: 'PENDING' }) },
    { label: 'status.PROCESSING', text: 'dashboard.processingText', count: counts.value.processing, color: 'text-brand', to: page('ORDERS', { status: 'PROCESSING' }) },
    { label: 'status.SHIPPED', text: 'dashboard.shippedText', count: counts.value.shipped, color: 'text-brand', to: page('ORDERS', { status: 'SHIPPED' }) },
    { label: 'product.lowStock', text: 'dashboard.lowStockText', count: counts.value.lowStock, color: 'text-danger', to: page('PRODUCTS') },
]);
const contents = computed(() => [
    { label: 'nav.products', count: counts.value.products, to: page('PRODUCTS') },
    ...(isStaff.value ? [] : [
        { label: 'nav.categories', count: counts.value.categories, to: page('CATEGORIES') },
        { label: 'nav.employees', count: counts.value.employees, to: page('EMPLOYEES') },
    ]),
]);

const total = (response) => response?.data.totalElements;

const load = async () => {
    loading.value = true;
    error.value = null;
    const one = { page: 0, size: 1 };
    // The layout has set the active store, except when the address has a store that is not theirs
    const slug = activeStore.value?.id === storeId && activeStore.value.slug;
    const [orders, ...others] = await Promise.allSettled([
        orderService.listStoreOrders(storeId, { status: 'PENDING', page: 0, size: 5 }),
        orderService.listStoreOrders(storeId, { ...one, status: 'PROCESSING' }),
        orderService.listStoreOrders(storeId, { ...one, status: 'SHIPPED' }),
        storeService.getLowStockCount(storeId),
        storeService.getInternalProducts(storeId, one),
        slug ? storeService.getStoreBySlug(slug) : null,
        ...(isStaff.value ? [] : [storeService.listCategories(storeId, one), storeService.listEmployees(storeId, one)]),
    ]);
    loading.value = false;

    if (orders.status === 'rejected') {
        const response = orders.reason.response;
        notFound.value = [403, 404].includes(response?.status);
        if (!notFound.value) error.value = response?.data?.message || 'Failed to load orders';
        return;
    }
    const [processing, shipped, lowStock, products, details, categories, employees] = others.map((result) => result.value);
    pending.value = orders.value.data.content;
    store.value = details?.data;
    counts.value = {
        pending: total(orders.value),
        processing: total(processing),
        shipped: total(shipped),
        lowStock: lowStock?.data,
        products: total(products),
        categories: total(categories),
        employees: total(employees),
    };
};

onMounted(load);
</script>
