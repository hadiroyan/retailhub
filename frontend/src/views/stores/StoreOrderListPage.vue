<template>
    <DashboardLayout>
        <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
            <div>
                <h1 class="text-2xl font-bold">{{ t('order.title') }}</h1>
                <p class="mt-0.5 text-sm text-muted">{{ t('order.text') }}</p>
            </div>
            <select v-model="filterStatus" class="form-field sm:w-48" :aria-label="t('common.status')"
                @change="fetchWithFilters">
                <option value="">{{ t('status.all') }}</option>
                <option v-for="status in STATUSES" :key="status" :value="status">{{ t(`status.${status}`) }}</option>
            </select>
        </div>

        <ListState :loading="loading" :error="error" :empty="!storeOrders.length" :filtered="!!filterStatus"
            icon="fa-bag-shopping" :title="t('order.empty')" :text="t('order.emptyText')"
            @retry="changePage(currentPage)" @reset="resetFilters">
            <div class="overflow-x-auto rounded-xl border border-line bg-card">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>{{ t('order.number') }}</th>
                            <th>{{ t('order.customer') }}</th>
                            <th>{{ t('common.items') }}</th>
                            <th>{{ t('common.total') }}</th>
                            <th>{{ t('common.status') }}</th>
                            <th></th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="order in storeOrders" :key="order.id">
                            <td>
                                <p class="font-medium md:whitespace-nowrap">{{ order.orderNumber }}</p>
                                <p class="text-xs text-muted">{{ formatDate(order.createdAt) }}</p>
                            </td>
                            <td :data-label="t('order.customer')">
                                <div>
                                    <p>{{ order.recipientName ?? t('order.dataRemoved') }}</p>
                                    <p class="text-xs text-muted">{{ order.phone }}</p>
                                </div>
                            </td>
                            <td :data-label="t('common.items')">
                                <div class="min-w-0">
                                    <p>{{ t('common.itemCount', { count: order.items?.length ?? 0 }) }}</p>
                                    <p class="truncate text-xs text-muted md:max-w-40">
                                        {{ order.items?.map(i => i.name).join(', ') }}
                                    </p>
                                </div>
                            </td>
                            <td :data-label="t('common.total')" class="font-medium md:whitespace-nowrap">
                                {{ formatCurrency(order.totalAmount) }}
                            </td>
                            <td :data-label="t('common.status')"><StatusLabel :status="order.status" /></td>
                            <td class="whitespace-nowrap md:text-right">
                                <button type="button" class="icon-button" :title="t('common.viewDetail')"
                                    @click="openDetail(order)">
                                    <i class="fa-solid fa-eye" aria-hidden="true"></i>
                                </button>
                                <button v-if="canUpdateStatus && order.status !== 'DELIVERED' && order.status !== 'CANCELLED'"
                                    type="button" class="icon-button" :title="t('common.updateStatus')"
                                    @click="openStatusModal(order)">
                                    <i class="fa-solid fa-pen" aria-hidden="true"></i>
                                </button>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalStoreOrders" @change="changePage" />
        </ListState>

        <OrderDetailModal v-model="showDetailModal" :order="selectedOrder" />

        <BaseModal v-model="showStatusModal" size="sm" :title="t('common.updateStatus')"
            :subtitle="selectedOrder?.orderNumber" :submit-label="t('common.update')"
            :submit-variant="newStatus === 'CANCELLED' ? 'danger' : 'primary'" :loading="statusLoading"
            :error="statusError" @submit="handleUpdateStatus">
            <div class="space-y-4">
                <label class="block">
                    <span class="form-label">{{ t('common.newStatus') }}</span>
                    <select v-model="newStatus" class="form-field">
                        <option v-for="status in availableStatuses" :key="status" :value="status">
                            {{ t(`status.${status}`) }}
                        </option>
                    </select>
                </label>
                <label v-if="newStatus === 'SHIPPED'" class="block">
                    <span class="form-label">{{ t('order.tracking') }}</span>
                    <input v-model.trim="trackingNumber" type="text" maxlength="100" class="form-field"
                        :placeholder="t('order.trackingExample')" />
                    <span class="mt-1 block text-muted">{{ t('order.trackingHint') }}</span>
                </label>
                <p v-if="newStatus === 'PROCESSING'" class="text-muted">{{ t('order.processingNote') }}</p>
                <p v-if="newStatus === 'DELIVERED'" class="text-muted">{{ t('order.deliveredNote') }}</p>
                <p v-if="newStatus === 'CANCELLED'" class="text-muted">
                    {{ t('order.cancelNote') }}
                    <template v-if="selectedOrder?.status === 'PROCESSING'">{{ t('order.restockNote') }}</template>
                </p>
            </div>
        </BaseModal>
    </DashboardLayout>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseModal from '../../components/common/BaseModal.vue';
import ListState from '../../components/common/ListState.vue';
import OrderDetailModal from '../../components/modals/OrderDetailModal.vue';
import PaginationBar from '../../components/common/PaginationBar.vue';
import StatusLabel from '../../components/common/StatusLabel.vue';
import { useOrderStore } from '../../stores/orderStore';
import { useAuthStore } from '../../stores/auth';
import { ROLES } from '../../utils/constants';
import { formatCurrency, formatDate } from '../../utils/helper';
import { t, tServer } from '../../i18n';

const STATUSES = ['PENDING', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED'];

const route = useRoute();
const router = useRouter();
const orderStore = useOrderStore();
const authStore = useAuthStore();

const { storeOrders, totalStoreOrders, loading, error } = storeToRefs(orderStore);
const { userRole } = storeToRefs(authStore);

const storeId = computed(() => route.params.storeId || orderStore.activeStore?.id);
const pageSize = ref(10);
const currentPage = ref(0);
// In the address, so the dashboard can link to one status and a refresh keeps it
const filterStatus = ref(STATUSES.includes(route.query.status) ? route.query.status : '');

const canUpdateStatus = computed(() =>
    [ROLES.OWNER, ROLES.ADMIN, ROLES.MANAGER].includes(userRole.value)
);

const fetchWithFilters = () => {
    currentPage.value = 0;
    router.replace({ query: filterStatus.value ? { status: filterStatus.value } : {} });
    orderStore.fetchStoreOrders(storeId.value, {
        status: filterStatus.value || undefined,
        page: 0,
        size: pageSize.value,
    });
};

const resetFilters = () => {
    filterStatus.value = '';
    fetchWithFilters();
};

const changePage = (page) => {
    currentPage.value = page;
    orderStore.fetchStoreOrders(storeId.value, {
        status: filterStatus.value || undefined,
        page,
        size: pageSize.value,
    });
};

// Detail modal
const showDetailModal = ref(false);
const selectedOrder = ref(null);

const openDetail = (order) => {
    selectedOrder.value = order;
    showDetailModal.value = true;
};

// Status modal
const showStatusModal = ref(false);
const statusLoading = ref(false);
const statusError = ref(null);
const newStatus = ref('');
const trackingNumber = ref('');

const availableStatuses = computed(() => {
    if (!selectedOrder.value) return [];
    const transitions = {
        PENDING: ['PROCESSING', 'CANCELLED'],
        PROCESSING: ['SHIPPED', 'CANCELLED'],
        SHIPPED: ['DELIVERED'],
    };
    return transitions[selectedOrder.value.status] || [];
});

const openStatusModal = (order) => {
    selectedOrder.value = order;
    newStatus.value = availableStatuses.value[0] || '';
    trackingNumber.value = '';
    statusError.value = null;
    showStatusModal.value = true;
};

const handleUpdateStatus = async () => {
    statusLoading.value = true;
    statusError.value = null;
    try {
        await orderStore.updateOrderStatus(storeId.value, selectedOrder.value.id, {
            status: newStatus.value,
            trackingNumber: (newStatus.value === 'SHIPPED' && trackingNumber.value) || undefined,
        });
        showStatusModal.value = false;
        // With a filter the order leaves this list. It was the last one of the page: show the page before it
        const pageIsEmpty = filterStatus.value && storeOrders.value.length === 1;
        changePage(pageIsEmpty ? Math.max(0, currentPage.value - 1) : currentPage.value);
    } catch (err) {
        statusError.value = tServer(err.response?.data?.message) ?? t('common.updateFailed');
    } finally {
        statusLoading.value = false;
    }
};

onMounted(() => {
    fetchWithFilters();
});
</script>
