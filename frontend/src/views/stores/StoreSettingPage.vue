<template>
    <DashboardLayout>
        <div class="mx-auto max-w-2xl">
            <h1 class="text-2xl font-bold">{{ t('nav.settings') }}</h1>
            <p class="mt-0.5 mb-6 text-sm text-muted">{{ t('storeForm.editText') }}</p>

            <ListState :loading="loadingStore" :error="loadError" :empty="!store" icon="fa-store"
                :title="tServer('Store not found')" :text="t('dashboard.notFoundText')" @retry="load">
                <section class="rounded-xl border border-line bg-card p-4 sm:p-6">
                    <h2 class="mb-4 font-semibold">{{ t('storeForm.info') }}</h2>
                    <StoreForm :initial-data="store" :loading="saving" :server-error="formError" is-edit
                        @input="saved = false" @submit="handleUpdate"
                        @cancel="router.push({ name: ROUTE_NAMES.STORE_DASHBOARD, params: { storeId: store.id } })" />
                    <p v-if="saved" role="status" class="mt-3 text-right text-sm text-success">
                        <i class="fa-solid fa-circle-check mr-1" aria-hidden="true"></i>{{ t('storeForm.saved') }}
                    </p>
                </section>

                <section class="mt-6 divide-y divide-line/60 rounded-xl border border-line bg-card px-4 sm:px-6">
                    <div class="flex flex-wrap items-center justify-between gap-3 py-4">
                        <div class="min-w-0 flex-1 basis-60">
                            <h2 class="flex flex-wrap items-center gap-x-3 font-semibold">
                                {{ t('storeForm.status') }}<StatusLabel :status="store.status" class="text-sm" />
                            </h2>
                            <p class="mt-1 text-sm text-muted">{{ t(`storeForm.status.${store.status}`) }}</p>
                        </div>
                        <BaseButton v-if="store.status === STORE_STATUS.CLOSED" variant="outline"
                            @click="openStatusModal(STORE_STATUS.ACTIVE)">
                            {{ t('storeForm.reopen') }}
                        </BaseButton>
                        <BaseButton v-if="store.status === STORE_STATUS.ACTIVE" variant="outline"
                            @click="openStatusModal(STORE_STATUS.CLOSED)">
                            {{ t('storeStatus.CLOSED.confirm') }}
                        </BaseButton>
                    </div>
                    <!-- Only SUPER_ADMIN can delete a suspended store -->
                    <div v-if="store.status !== STORE_STATUS.SUSPEND"
                        class="flex flex-wrap items-center justify-between gap-3 py-4">
                        <div class="min-w-0 flex-1 basis-60">
                            <h2 class="font-semibold">{{ t('storeForm.deleteTitle') }}</h2>
                            <p class="mt-1 text-sm text-muted">{{ t('storeForm.deleteText') }}</p>
                        </div>
                        <BaseButton variant="outline" class="text-danger!" @click="openDeleteModal">
                            {{ t('storeForm.delete') }}
                        </BaseButton>
                    </div>
                </section>
            </ListState>
        </div>

        <StatusChangeModal v-model="showStatusModal" :target-status="targetStatus" :store-name="store?.name"
            :loading="statusLoading" :error="statusError" @confirm="handleStatusChange" />
        <DeleteConfirmModal v-model="showDeleteModal" :title="t('common.deleteTitle', { name: store?.name })"
            :description="t('store.deleteText')" :loading="deleteLoading" :error="deleteError"
            @confirm="handleDelete" />
    </DashboardLayout>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import ListState from '../../components/common/ListState.vue';
import StoreForm from '../../components/forms/StoreForm.vue';
import StatusChangeModal from '../../components/modals/StatusChangeModal.vue';
import DeleteConfirmModal from '../../components/modals/DeleteConfirmModal.vue';
import StatusLabel from '../../components/common/StatusLabel.vue';
import { useStoreStore } from '../../stores/storeStore';
import { ROUTE_NAMES, STORE_STATUS } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const route = useRoute();
const router = useRouter();
const storeStore = useStoreStore();
const { activeStore, error } = storeToRefs(storeStore);
// The store in the address, never another one that was open before
const store = computed(() => (activeStore.value?.id === route.params.storeId ? activeStore.value : null));

const showStatusModal = ref(false);
const showDeleteModal = ref(false);
const targetStatus = ref('');
const statusLoading = ref(false);
const statusError = ref(null);
const deleteLoading = ref(false);
const deleteError = ref(null);
const loadingStore = ref(true);
const loadError = ref(null);
const formError = ref(null);
const saving = ref(false);
const saved = ref(false);

const load = async () => {
    loadingStore.value = true;
    // After a refresh activeStore only has the name: load all fields, or saving would clear the others
    if (store.value) {
        await storeStore.fetchStoreBySlug(store.value.slug);
        loadError.value = error.value;
    }
    loadingStore.value = false;
};

onMounted(load);

const handleUpdate = async (data) => {
    formError.value = null;
    saved.value = false;
    saving.value = true;
    try {
        await storeStore.updateStore(store.value.id, data);
        saved.value = true;
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('storeForm.saveFailed');
    } finally {
        saving.value = false;
    }
};

const openStatusModal = (status) => {
    targetStatus.value = status;
    statusError.value = null;
    showStatusModal.value = true;
};

const handleStatusChange = async (status) => {
    statusLoading.value = true;
    statusError.value = null;
    try {
        await storeStore.updateStoreStatus(store.value.id, status);
        showStatusModal.value = false;
    } catch (err) {
        statusError.value = tServer(err.response?.data?.message) ?? t('common.updateFailed');
    } finally {
        statusLoading.value = false;
    }
};

const openDeleteModal = () => {
    deleteError.value = null;
    showDeleteModal.value = true;
};

const handleDelete = async () => {
    deleteLoading.value = true;
    deleteError.value = null;
    try {
        await storeStore.deleteStore(store.value.id);
        storeStore.setActiveStore(null);
        showDeleteModal.value = false;
        router.push({ name: ROUTE_NAMES.OWNER_STORES });
    } catch (err) {
        deleteError.value = tServer(err.response?.data?.message) ?? t('store.deleteFailed');
    } finally {
        deleteLoading.value = false;
    }
};
</script>
