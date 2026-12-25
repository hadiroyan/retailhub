<template>
    <CustomerLayout>
        <div class="mx-auto max-w-4xl px-4 py-8 sm:px-6">
            <h1 class="text-2xl font-bold">{{ t('order.mine') }}</h1>
            <p class="mt-0.5 mb-6 text-sm text-muted">{{ t('order.mineText') }}</p>

            <ListState :loading="loading" :error="error" :empty="!orders.length" icon="fa-bag-shopping"
                :title="t('order.empty')" :text="t('order.mineEmptyText')" @retry="changePage(currentPage)">
                <template #action>
                    <BaseButton @click="router.push({ name: ROUTE_NAMES.EXPLORE })">{{ t('order.shop') }}</BaseButton>
                </template>

                <ul class="space-y-4">
                    <li v-for="order in orders" :key="order.id" class="rounded-xl border border-line bg-card">
                        <div class="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 border-b border-line/60 px-4 py-3">
                            <div class="min-w-0">
                                <p class="font-semibold wrap-anywhere">{{ order.store?.name }}</p>
                                <p class="text-xs text-muted">{{ order.orderNumber }}, {{ formatDate(order.createdAt) }}</p>
                            </div>
                            <StatusLabel :status="order.status" />
                        </div>

                        <ul class="space-y-3 px-4 py-3 text-sm">
                            <li v-for="item in order.items" :key="item.id" class="flex gap-3">
                                <div
                                    class="flex size-10 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-ink/5">
                                    <img v-if="item.imageUrl" :src="getImageUrl(item.imageUrl)" :alt="item.name"
                                        class="size-full object-cover" />
                                    <i v-else class="fa-solid fa-box text-field" aria-hidden="true"></i>
                                </div>
                                <div class="min-w-0 flex-1">
                                    <p class="font-medium wrap-anywhere">{{ item.name }}</p>
                                    <p class="text-xs text-muted">{{ item.quantity }} x {{ formatCurrency(item.unitPrice) }}</p>
                                </div>
                                <p class="shrink-0">{{ formatCurrency(item.subtotal) }}</p>
                            </li>
                        </ul>

                        <div class="flex flex-wrap items-center justify-between gap-3 border-t border-line/60 px-4 py-3">
                            <div class="text-sm">
                                <p>{{ t('common.total') }}
                                    <span class="text-base font-semibold">{{ formatCurrency(order.totalAmount) }}</span>
                                </p>
                                <p v-if="order.trackingNumber" class="text-xs text-muted wrap-anywhere">
                                    {{ t('order.tracking') }}: {{ order.trackingNumber }}
                                </p>
                            </div>
                            <div class="flex gap-2">
                                <BaseButton v-if="order.status === 'PENDING' || order.status === 'PROCESSING'"
                                    variant="ghost" size="sm" class="text-danger!" @click="openCancelModal(order)">
                                    {{ t('order.cancel') }}
                                </BaseButton>
                                <BaseButton variant="outline" size="sm" @click="openDetail(order)">
                                    {{ t('order.showDetail') }}
                                </BaseButton>
                            </div>
                        </div>
                    </li>
                </ul>
                <PaginationBar :page="currentPage" :size="pageSize" :total="totalOrders" @change="changePage" />
            </ListState>
        </div>

        <OrderDetailModal v-model="showDetailModal" :order="selectedOrder" show-store />

        <DeleteConfirmModal v-model="showCancelModal"
            :title="t('order.cancelTitle', { number: selectedOrder?.orderNumber })"
            :description="t('order.cancelText')" :confirm-label="t('order.cancelConfirm')"
            :cancel-label="t('order.keep')" :loading="cancelLoading" :error="cancelError" @confirm="handleCancel" />
    </CustomerLayout>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import CustomerLayout from '../../layouts/CustomerLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import DeleteConfirmModal from '../../components/modals/DeleteConfirmModal.vue';
import ListState from '../../components/common/ListState.vue';
import OrderDetailModal from '../../components/modals/OrderDetailModal.vue';
import PaginationBar from '../../components/common/PaginationBar.vue';
import StatusLabel from '../../components/common/StatusLabel.vue';
import { useOrderStore } from '../../stores/orderStore';
import { ROUTE_NAMES } from '../../utils/constants';
import { formatCurrency, formatDate, getImageUrl } from '../../utils/helper';
import { t, tServer } from '../../i18n';

const router = useRouter();
const orderStore = useOrderStore();
const { orders, totalOrders, loading, error } = storeToRefs(orderStore);

const pageSize = ref(10);
const currentPage = ref(0);

const showDetailModal = ref(false);
const showCancelModal = ref(false);
const cancelLoading = ref(false);
const cancelError = ref(null);
const selectedOrder = ref(null);

const openDetail = (order) => {
    selectedOrder.value = order;
    showDetailModal.value = true;
};

const openCancelModal = (order) => {
    selectedOrder.value = order;
    cancelError.value = null;
    showCancelModal.value = true;
};

const handleCancel = async () => {
    cancelLoading.value = true;
    cancelError.value = null;
    try {
        await orderStore.cancelOrder(selectedOrder.value.id);
        showCancelModal.value = false;
    } catch (err) {
        cancelError.value = tServer(err.response?.data?.message) ?? t('order.cancelFailed');
    } finally {
        cancelLoading.value = false;
    }
};

const changePage = (page) => {
    currentPage.value = page;
    orderStore.fetchOrders(page, pageSize.value);
};

onMounted(() => {
    orderStore.fetchOrders(0, pageSize.value);
});
</script>
