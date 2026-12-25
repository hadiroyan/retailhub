<template>
    <DashboardLayout>
        <div class="mx-auto max-w-2xl">
            <RouterLink :to="{ name: ROUTE_NAMES.OWNER_STORES }"
                class="mb-3 inline-flex items-center gap-2 text-sm text-muted hover:text-brand">
                <i class="fa-solid fa-arrow-left" aria-hidden="true"></i>{{ t('store.mine') }}
            </RouterLink>
            <h1 class="text-2xl font-bold">{{ t('storeForm.edit') }}</h1>
            <p class="mt-0.5 mb-6 text-sm text-muted">{{ t('storeForm.editText') }}</p>

            <ListState :loading="loadingStore" :error="loadError" :empty="!currentStore" icon="fa-store"
                :title="tServer('Store not found')" :text="t('dashboard.notFoundText')" @retry="load">
                <div class="rounded-xl border border-line bg-card p-4 sm:p-6">
                    <StoreForm :initial-data="currentStore" :loading="loading" :server-error="formError" is-edit
                        @submit="handleSubmit" @cancel="router.push({ name: ROUTE_NAMES.OWNER_STORES })" />
                </div>
            </ListState>
        </div>
    </DashboardLayout>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue';
import { useRouter, useRoute } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import ListState from '../../components/common/ListState.vue';
import StoreForm from '../../components/forms/StoreForm.vue';
import { useStoreStore } from '../../stores/storeStore';
import { ROUTE_NAMES } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const router = useRouter();
const route = useRoute();
const storeStore = useStoreStore();
const { stores, loading, error } = storeToRefs(storeStore);

const loadingStore = ref(true);
const loadError = ref(null);
const formError = ref(null);
const storeId = route.params.id;

// Find stores from the states that have been fetched in the OwnerDashboard
const currentStore = computed(() =>
    stores.value.find((s) => s.id === storeId) || null
);

const load = async () => {
    loadingStore.value = true;
    // The store is not in the list yet (accessed directly via URL): fetch all stores of the owner
    if (!currentStore.value) {
        await storeStore.fetchStores(0, 100);
        loadError.value = error.value;
    }
    loadingStore.value = false;
};

onMounted(load);

const handleSubmit = async (data) => {
    formError.value = null;
    try {
        await storeStore.updateStore(storeId, data);
        router.push({ name: ROUTE_NAMES.OWNER_STORES });
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('storeForm.saveFailed');
    }
};
</script>
