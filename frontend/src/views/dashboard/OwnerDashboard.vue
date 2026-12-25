<template>
    <DashboardLayout>
        <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
            <div>
                <h1 class="text-2xl font-bold">{{ t('store.mine') }}</h1>
                <p class="mt-0.5 text-sm text-muted">{{ t('store.mineText') }}</p>
            </div>
            <BaseButton @click="router.push({ name: ROUTE_NAMES.OWNER_STORE_CREATE })">
                <i class="fa-solid fa-plus" aria-hidden="true"></i>{{ t('store.create') }}
            </BaseButton>
        </div>

        <ListState :loading="loading" :error="error" :empty="!stores.length" icon="fa-store" :title="t('store.empty')"
            :text="t('store.emptyText')" @retry="changePage(currentPage)">
            <template #action>
                <BaseButton @click="router.push({ name: ROUTE_NAMES.OWNER_STORE_CREATE })">
                    {{ t('store.create') }}
                </BaseButton>
            </template>

            <div class="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                <StoreCard v-for="store in stores" :key="store.id" :store="store">
                    <template #actions>
                        <BaseButton variant="outline" size="sm" class="mr-auto" @click="goToStore(store)">
                            {{ t('store.manage') }}
                        </BaseButton>
                        <button type="button" class="icon-button" :title="t('common.edit')" @click="openEdit(store)">
                            <i class="fa-solid fa-pen" aria-hidden="true"></i>
                        </button>
                        <button v-if="store.status !== STORE_STATUS.SUSPEND" type="button"
                            class="icon-button hover:text-danger" :title="t('common.delete')" @click="openDelete(store)">
                            <i class="fa-solid fa-trash" aria-hidden="true"></i>
                        </button>
                    </template>
                </StoreCard>
            </div>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalStores" @change="changePage" />
        </ListState>

        <DeleteConfirmModal v-model="showDeleteModal" :title="t('common.deleteTitle', { name: selectedStore?.name })"
            :description="t('store.deleteText')" :loading="deleteLoading" :error="deleteError"
            @confirm="handleDelete" />
    </DashboardLayout>
</template>

<script setup>
import { ref, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import DeleteConfirmModal from '../../components/modals/DeleteConfirmModal.vue';
import ListState from '../../components/common/ListState.vue';
import PaginationBar from '../../components/common/PaginationBar.vue';
import StoreCard from '../../components/common/StoreCard.vue';
import { useStoreStore } from '../../stores/storeStore';
import { ROUTE_NAMES, STORE_STATUS } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const router = useRouter();
const storeStore = useStoreStore();
const { stores, totalStores, currentPage, pageSize, loading, error } = storeToRefs(storeStore);

const showDeleteModal = ref(false);
const selectedStore = ref(null);
const deleteLoading = ref(false);
const deleteError = ref(null);

onMounted(() => {
    storeStore.fetchStores();
});

const goToStore = (store) => {
    storeStore.setActiveStore(store);
    router.push({ name: ROUTE_NAMES.STORE_DASHBOARD, params: { storeId: store.id } });
};

const openEdit = (store) => {
    router.push({ name: ROUTE_NAMES.OWNER_STORE_EDIT, params: { id: store.id } });
};

const openDelete = (store) => {
    selectedStore.value = store;
    deleteError.value = null;
    showDeleteModal.value = true;
};

const handleDelete = async () => {
    if (!selectedStore.value) return;
    deleteLoading.value = true;
    deleteError.value = null;
    try {
        await storeStore.deleteStore(selectedStore.value.id);
        showDeleteModal.value = false;
        selectedStore.value = null;
        // The last store of this page is gone: show the page before it
        if (!stores.value.length && currentPage.value > 0) changePage(currentPage.value - 1);
    } catch (err) {
        deleteError.value = tServer(err.response?.data?.message) ?? t('store.deleteFailed');
    } finally {
        deleteLoading.value = false;
    }
};

const changePage = (page) => {
    storeStore.fetchStores(page);
};
</script>
