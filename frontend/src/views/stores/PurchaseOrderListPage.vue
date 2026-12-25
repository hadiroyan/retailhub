<template>
    <DashboardLayout>
        <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
            <div>
                <h1 class="text-2xl font-bold">{{ t('purchase.title') }}</h1>
                <p class="mt-0.5 text-sm text-muted">{{ t('purchase.text') }}</p>
            </div>
            <div class="flex flex-wrap items-center gap-3 max-sm:w-full">
                <select v-model="filterStatus" class="form-field w-auto flex-1 sm:w-48" :aria-label="t('common.status')"
                    @change="fetchWithFilters">
                    <option value="">{{ t('status.all') }}</option>
                    <option v-for="status in STATUSES" :key="status" :value="status">{{ t(`status.${status}`) }}</option>
                </select>
                <BaseButton v-if="canWrite" @click="openCreate">
                    <i class="fa-solid fa-plus" aria-hidden="true"></i>{{ t('purchase.create') }}
                </BaseButton>
            </div>
        </div>

        <ListState :loading="loading" :error="error" :empty="!purchaseOrders.length" :filtered="!!filterStatus"
            icon="fa-file-invoice" :title="t('purchase.empty')" :text="t('purchase.emptyText')"
            @retry="changePage(currentPage)" @reset="resetFilters">
            <template #action>
                <BaseButton v-if="canWrite" @click="openCreate">{{ t('purchase.create') }}</BaseButton>
            </template>

            <div class="overflow-x-auto rounded-xl border border-line bg-card">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>{{ t('purchase.number') }}</th>
                            <th>{{ t('purchase.supplier') }}</th>
                            <th>{{ t('common.items') }}</th>
                            <th>{{ t('common.total') }}</th>
                            <th>{{ t('purchase.expected') }}</th>
                            <th>{{ t('common.status') }}</th>
                            <th></th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="order in purchaseOrders" :key="order.id">
                            <td>
                                <p class="font-medium md:whitespace-nowrap">{{ order.orderNumber }}</p>
                                <p class="text-xs text-muted">{{ formatDate(order.createdAt) }}</p>
                            </td>
                            <td :data-label="t('purchase.supplier')">
                                <div>
                                    <p>{{ order.supplier?.name }}</p>
                                    <p v-if="order.supplier?.contactPerson" class="text-xs text-muted">
                                        {{ order.supplier.contactPerson }}
                                    </p>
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
                            <td :data-label="t('purchase.expected')">
                                {{ order.expectedDeliveryDate ? formatDate(order.expectedDeliveryDate) : '-' }}
                            </td>
                            <td :data-label="t('common.status')"><StatusLabel :status="order.status" /></td>
                            <td class="whitespace-nowrap md:text-right">
                                <button type="button" class="icon-button" :title="t('common.viewDetail')"
                                    @click="openDetail(order)">
                                    <i class="fa-solid fa-eye" aria-hidden="true"></i>
                                </button>
                                <button v-if="canWrite && order.status !== 'RECEIVED' && order.status !== 'CANCELLED'"
                                    type="button" class="icon-button" :title="t('common.updateStatus')"
                                    @click="openStatusModal(order)">
                                    <i class="fa-solid fa-pen" aria-hidden="true"></i>
                                </button>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalPurchaseOrders" @change="changePage" />
        </ListState>

        <BaseModal v-model="showFormModal" size="lg" :title="t('purchase.createTitle')"
            :submit-label="missing.length ? null : t('purchase.createConfirm')" :loading="formLoading" :error="formError"
            @submit="handleSubmit">
            <div v-if="missing.length" class="space-y-5">
                <div v-for="item in missing" :key="item.text">
                    <p class="font-medium">{{ t(item.text) }}</p>
                    <p v-if="!item.canAdd" class="mt-1 text-muted">{{ t('purchase.askAdmin') }}</p>
                    <RouterLink v-else :to="item.to" class="mt-1 inline-block font-semibold text-brand hover:underline">
                        {{ t(item.link) }}
                    </RouterLink>
                </div>
            </div>
            <div v-else class="space-y-4">
                <div class="grid gap-4 sm:grid-cols-2">
                    <label class="block">
                        <span class="form-label">{{ t('purchase.supplier') }} <span class="text-danger">*</span></span>
                        <select v-model="form.supplierId" class="form-field">
                            <option value="">{{ t(optionsLoaded ? 'purchase.chooseSupplier' : 'common.loading') }}</option>
                            <option v-for="supplier in suppliers" :key="supplier.id" :value="supplier.id">
                                {{ supplier.name }}
                            </option>
                        </select>
                    </label>
                    <label class="block">
                        <span class="form-label">{{ t('purchase.expected') }}</span>
                        <input v-model="form.expectedDeliveryDate" type="date" class="form-field" />
                    </label>
                </div>
                <label class="block">
                    <span class="form-label">{{ t('common.notes') }}</span>
                    <textarea v-model="form.notes" rows="2" class="form-field"
                        :placeholder="t('common.notesHint')"></textarea>
                </label>

                <fieldset>
                    <legend class="form-label">{{ t('common.items') }} <span class="text-danger">*</span></legend>
                    <div v-for="(item, index) in form.items" :key="index"
                        class="mb-3 grid grid-cols-[4.5rem_1fr_auto] gap-2 max-sm:border-b max-sm:border-line/60 max-sm:pb-3 sm:grid-cols-[1fr_5.5rem_9rem_auto]">
                        <select v-model="item.productId" class="form-field max-sm:col-span-3"
                            :aria-label="t('purchase.product')">
                            <option value="">{{ t(optionsLoaded ? 'purchase.chooseProduct' : 'common.loading') }}</option>
                            <option v-for="product in products" :key="product.id" :value="product.id">
                                {{ product.name }}
                            </option>
                        </select>
                        <input v-model.number="item.quantity" type="number" min="1" class="form-field"
                            :placeholder="t('purchase.quantity')" :aria-label="t('purchase.quantity')" />
                        <input v-model.number="item.unitPrice" type="number" min="0" class="form-field"
                            :placeholder="t('purchase.unitPrice')" :aria-label="t('purchase.unitPrice')" />
                        <button type="button" class="icon-button self-center hover:text-danger"
                            :title="t('purchase.removeItem', { number: index + 1 })" :disabled="form.items.length === 1"
                            @click="removeItem(index)">
                            <i class="fa-solid fa-xmark" aria-hidden="true"></i>
                        </button>
                    </div>
                    <BaseButton variant="outline" size="sm" @click="addItem">
                        <i class="fa-solid fa-plus" aria-hidden="true"></i>{{ t('purchase.addItem') }}
                    </BaseButton>
                </fieldset>

                <p v-if="estimatedTotal > 0" class="flex justify-between border-t border-line/60 pt-3 font-semibold">
                    <span>{{ t('purchase.estimate') }}</span>
                    <span>{{ formatCurrency(estimatedTotal) }}</span>
                </p>
            </div>
        </BaseModal>

        <BaseModal v-model="showDetailModal" :title="t('purchase.detail')" :subtitle="selectedOrder?.orderNumber">
            <dl class="space-y-3 [&>div]:flex [&>div]:justify-between [&>div]:gap-4 [&_dd]:text-right [&_dd]:font-medium [&_dd]:wrap-anywhere [&_dt]:shrink-0 [&_dt]:text-muted">
                <div>
                    <dt>{{ t('common.status') }}</dt>
                    <dd><StatusLabel :status="selectedOrder?.status" /></dd>
                </div>
                <div>
                    <dt>{{ t('purchase.supplier') }}</dt>
                    <dd>{{ selectedOrder?.supplier?.name }}</dd>
                </div>
                <div v-if="selectedOrder?.supplier?.contactPerson">
                    <dt>{{ t('purchase.contact') }}</dt>
                    <dd>{{ selectedOrder.supplier.contactPerson }}</dd>
                </div>
                <div v-if="selectedOrder?.expectedDeliveryDate">
                    <dt>{{ t('purchase.expected') }}</dt>
                    <dd>{{ formatDate(selectedOrder.expectedDeliveryDate) }}</dd>
                </div>
                <div v-if="selectedOrder?.notes">
                    <dt>{{ t('common.notes') }}</dt>
                    <dd>{{ selectedOrder.notes }}</dd>
                </div>
            </dl>
            <ul class="mt-5 space-y-3 border-t border-line/60 pt-4" :aria-label="t('common.items')">
                <li v-for="item in selectedOrder?.items" :key="item.id" class="flex justify-between gap-3">
                    <div class="min-w-0">
                        <p class="font-medium wrap-anywhere">{{ item.name }}</p>
                        <p class="text-xs text-muted">
                            {{ item.sku }}, {{ item.quantity }} x {{ formatCurrency(item.unitPrice) }}
                        </p>
                    </div>
                    <p class="shrink-0 font-medium">{{ formatCurrency(item.subtotal) }}</p>
                </li>
            </ul>
            <p class="mt-4 flex justify-between border-t border-line/60 pt-3 text-base font-semibold">
                <span>{{ t('common.total') }}</span>
                <span>{{ formatCurrency(selectedOrder?.totalAmount) }}</span>
            </p>
        </BaseModal>

        <BaseModal v-model="showStatusModal" size="sm" :title="t('common.updateStatus')"
            :subtitle="selectedOrder?.orderNumber" :submit-label="t('common.update')"
            :submit-variant="newStatus === 'CANCELLED' ? 'danger' : 'primary'" :loading="statusLoading"
            :error="statusError" @submit="handleUpdateStatus">
            <label class="block">
                <span class="form-label">{{ t('common.newStatus') }}</span>
                <select v-model="newStatus" class="form-field">
                    <option v-for="status in availableStatuses" :key="status" :value="status">
                        {{ t(`status.${status}`) }}
                    </option>
                </select>
            </label>
            <p v-if="newStatus === 'RECEIVED'" class="mt-3 text-muted">{{ t('purchase.receivedNote') }}</p>
            <p v-if="newStatus === 'CANCELLED'" class="mt-3 text-muted">{{ t('purchase.cancelNote') }}</p>
        </BaseModal>
    </DashboardLayout>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import BaseModal from '../../components/common/BaseModal.vue';
import ListState from '../../components/common/ListState.vue';
import PaginationBar from '../../components/common/PaginationBar.vue';
import StatusLabel from '../../components/common/StatusLabel.vue';
import { storeService } from '../../services/storeService';
import { supplierService } from '../../services/supplierService';
import { useSupplierStore } from '../../stores/supplierStore';
import { useStoreStore } from '../../stores/storeStore';
import { useAuthStore } from '../../stores/auth';
import { ROLES, ROUTE_NAMES } from '../../utils/constants';
import { formatCurrency, formatDate } from '../../utils/helper';
import { t, tServer } from '../../i18n';

const STATUSES = ['PENDING', 'CONFIRMED', 'RECEIVED', 'CANCELLED'];

const route = useRoute();
const supplierStore = useSupplierStore();
const storeStore = useStoreStore();
const authStore = useAuthStore();

const { purchaseOrders, totalPurchaseOrders, loading, error } = storeToRefs(supplierStore);
const { userRole } = storeToRefs(authStore);

const storeId = computed(() => route.params.storeId || storeStore.activeStore?.id);
const pageSize = ref(10);
const currentPage = ref(0);
const filterStatus = ref('');

const canWrite = computed(() =>
    [ROLES.OWNER, ROLES.ADMIN, ROLES.MANAGER].includes(userRole.value)
);

const fetchWithFilters = () => {
    currentPage.value = 0;
    supplierStore.fetchPurchaseOrders(storeId.value, {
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
    supplierStore.fetchPurchaseOrders(storeId.value, {
        status: filterStatus.value || undefined,
        page,
        size: pageSize.value,
    });
};

// Form state
const showFormModal = ref(false);
const formLoading = ref(false);
const formError = ref(null);

const defaultForm = () => ({
    supplierId: '',
    expectedDeliveryDate: '',
    notes: '',
    items: [{ productId: '', quantity: 1, unitPrice: null }],
});

const form = ref(defaultForm());
const suppliers = ref([]);
const products = ref([]);
const optionsLoaded = ref(false);

// Without a supplier and a product there is nothing to choose in the form
const missing = computed(() => {
    if (!optionsLoaded.value) return [];
    const page = (key) => ({
        name: ROUTE_NAMES[`${userRole.value === ROLES.OWNER ? '' : 'EMPLOYEE_'}STORE_${key}`],
        params: { storeId: storeId.value },
    });
    return [
        !suppliers.value.length && {
            // A MANAGER can see the suppliers but not add one
            text: 'purchase.noSupplier', link: 'supplier.add', to: page('SUPPLIER'), canAdd: userRole.value !== ROLES.MANAGER,
        },
        !products.value.length && { text: 'purchase.noProduct', link: 'product.add', to: page('PRODUCTS'), canAdd: true },
    ].filter(Boolean);
});

// shortcut: loads every page, use a search field when stores have thousands of products
const loadAll = async (fetchPage) => {
    const items = [];
    for (let page = 0; ; page++) {
        const { content, totalElements } = (await fetchPage(storeId.value, { page, size: 100 })).data;
        items.push(...content);
        if (!content.length || items.length >= totalElements) return items;
    }
};

const estimatedTotal = computed(() => {
    return form.value.items.reduce((total, item) => {
        if (item.quantity && item.unitPrice) {
            return total + item.quantity * item.unitPrice;
        }
        return total;
    }, 0);
});

const addItem = () => {
    form.value.items.push({ productId: '', quantity: 1, unitPrice: null });
};

const removeItem = (index) => {
    if (form.value.items.length > 1) {
        form.value.items.splice(index, 1);
    }
};

const openCreate = async () => {
    form.value = defaultForm();
    formError.value = null;
    optionsLoaded.value = false;
    showFormModal.value = true;
    try {
        [suppliers.value, products.value] = await Promise.all([
            loadAll(supplierService.listSuppliers),
            loadAll(storeService.getInternalProducts),
        ]);
        optionsLoaded.value = true;
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('purchase.loadFailed');
    }
};

const closeFormModal = () => {
    showFormModal.value = false;
    formError.value = null;
};

const handleSubmit = async () => {
    formError.value = null;

    if (!form.value.supplierId) {
        formError.value = t('purchase.supplierRequired');
        return;
    }
    if (form.value.items.some(i => !i.productId || !Number.isInteger(i.quantity) || i.quantity < 1 || !(i.unitPrice > 0))) {
        formError.value = t('purchase.itemsRequired');
        return;
    }

    formLoading.value = true;
    try {
        const data = {
            supplierId: form.value.supplierId,
            expectedDeliveryDate: form.value.expectedDeliveryDate || undefined,
            notes: form.value.notes || undefined,
            items: form.value.items.map(i => ({
                productId: i.productId,
                quantity: i.quantity,
                unitPrice: i.unitPrice,
            })),
        };
        await supplierStore.createPurchaseOrder(storeId.value, data);
        closeFormModal();
        fetchWithFilters();
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('purchase.saveFailed');
    } finally {
        formLoading.value = false;
    }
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

const availableStatuses = computed(() => {
    if (!selectedOrder.value) return [];
    const transitions = {
        PENDING: ['CONFIRMED', 'CANCELLED'],
        CONFIRMED: ['RECEIVED', 'CANCELLED'],
    };
    return transitions[selectedOrder.value.status] || [];
});

const openStatusModal = (order) => {
    selectedOrder.value = order;
    newStatus.value = availableStatuses.value[0] || '';
    statusError.value = null;
    showStatusModal.value = true;
};

const handleUpdateStatus = async () => {
    statusLoading.value = true;
    statusError.value = null;
    try {
        await supplierStore.updatePurchaseOrderStatus(
            storeId.value,
            selectedOrder.value.id,
            { status: newStatus.value }
        );
        showStatusModal.value = false;
        // With a filter the purchase leaves this list. It was the last one of the page: show the page before it
        const pageIsEmpty = filterStatus.value && purchaseOrders.value.length === 1;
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
