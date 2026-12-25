<template>
    <DashboardLayout>
        <div class="mb-6">
            <h1 class="text-2xl font-bold">{{ t('store.all') }}</h1>
            <p class="mt-0.5 text-sm text-muted">{{ t('store.allText') }}</p>
        </div>

        <ListState :loading="loading" :error="error" :empty="!stores.length" icon="fa-store" :title="t('store.empty')"
            :text="t('store.allEmptyText')" @retry="changePage(currentPage)">
            <div class="overflow-x-auto rounded-xl border border-line bg-card">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>{{ t('store.name') }}</th>
                            <th>{{ t('store.owner') }}</th>
                            <th>{{ t('store.contact') }}</th>
                            <th>{{ t('common.status') }}</th>
                            <th></th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="store in stores" :key="store.id">
                            <td>
                                <p class="font-medium wrap-anywhere">{{ store.name }}</p>
                                <p class="text-xs text-muted md:max-w-56 md:truncate">{{ store.address }}</p>
                            </td>
                            <td :data-label="t('store.owner')">{{ store.owner?.fullName || '-' }}</td>
                            <td :data-label="t('store.contact')">
                                <div>
                                    <p>{{ store.phone || '-' }}</p>
                                    <p class="text-xs text-muted">{{ store.email }}</p>
                                </div>
                            </td>
                            <td :data-label="t('common.status')"><StatusLabel :status="store.status" /></td>
                            <td>
                                <div class="flex gap-2 max-md:mt-1 md:justify-end">
                                    <BaseButton v-if="store.status === STORE_STATUS.SUSPEND" variant="outline" size="sm"
                                        @click="openStatusModal(store, STORE_STATUS.ACTIVE)">
                                        {{ t('store.unsuspend') }}
                                    </BaseButton>
                                    <BaseButton v-if="store.status === STORE_STATUS.ACTIVE" variant="outline" size="sm"
                                        @click="openStatusModal(store, STORE_STATUS.CLOSED)">
                                        {{ t('store.close') }}
                                    </BaseButton>
                                    <BaseButton v-if="store.status === STORE_STATUS.CLOSED" variant="outline" size="sm"
                                        @click="openStatusModal(store, STORE_STATUS.ACTIVE)">
                                        {{ t('store.reopen') }}
                                    </BaseButton>
                                    <BaseButton v-if="store.status !== STORE_STATUS.SUSPEND" variant="ghost" size="sm"
                                        class="text-danger!" @click="openStatusModal(store, STORE_STATUS.SUSPEND)">
                                        {{ t('store.suspend') }}
                                    </BaseButton>
                                </div>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalStores" @change="changePage" />
        </ListState>

        <StatusChangeModal v-model="showStatusModal" :target-status="targetStatus" :store-name="selectedStore?.name" :loading="statusLoading"
            :error="statusError" @confirm="handleStatusChange" />
    </DashboardLayout>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import ListState from '../../components/common/ListState.vue';
import PaginationBar from '../../components/common/PaginationBar.vue';
import StatusChangeModal from '../../components/modals/StatusChangeModal.vue';
import StatusLabel from '../../components/common/StatusLabel.vue';
import { useStoreStore } from '../../stores/storeStore';
import { STORE_STATUS } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const storeStore = useStoreStore();
const { stores, totalStores, currentPage, loading, error } = storeToRefs(storeStore);
const pageSize = ref(10);

const showStatusModal = ref(false);
const statusLoading = ref(false);
const statusError = ref(null);
const targetStatus = ref('');
const selectedStore = ref(null);

const openStatusModal = (store, status) => {
    selectedStore.value = store;
    targetStatus.value = status;
    statusError.value = null;
    showStatusModal.value = true;
};

const handleStatusChange = async (status) => {
    statusLoading.value = true;
    statusError.value = null;
    try {
        await storeStore.updateStoreStatus(selectedStore.value.id, status);
        showStatusModal.value = false;
    } catch (err) {
        statusError.value = tServer(err.response?.data?.message) ?? t('common.updateFailed');
    } finally {
        statusLoading.value = false;
    }
};

const changePage = (page) => {
    storeStore.fetchStores(page, pageSize.value);
};

onMounted(() => changePage(0));
</script>
