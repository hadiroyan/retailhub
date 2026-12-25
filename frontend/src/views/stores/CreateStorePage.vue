<template>
    <DashboardLayout>
        <div class="mx-auto max-w-2xl">
            <RouterLink :to="{ name: ROUTE_NAMES.OWNER_STORES }"
                class="mb-3 inline-flex items-center gap-2 text-sm text-muted hover:text-brand">
                <i class="fa-solid fa-arrow-left" aria-hidden="true"></i>{{ t('store.mine') }}
            </RouterLink>
            <h1 class="text-2xl font-bold">{{ t('store.create') }}</h1>
            <p class="mt-0.5 mb-6 text-sm text-muted">{{ t('storeForm.createText') }}</p>

            <div class="rounded-xl border border-line bg-card p-4 sm:p-6">
                <StoreForm :loading="loading" :server-error="formError" @submit="handleSubmit"
                    @cancel="router.push({ name: ROUTE_NAMES.OWNER_STORES })" />
            </div>
        </div>
    </DashboardLayout>
</template>

<script setup>
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import StoreForm from '../../components/forms/StoreForm.vue';
import { useStoreStore } from '../../stores/storeStore';
import { ROUTE_NAMES } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const router = useRouter();
const storeStore = useStoreStore();
const { loading } = storeToRefs(storeStore);
const formError = ref(null);

const handleSubmit = async (data) => {
    formError.value = null;
    try {
        await storeStore.createStore(data);
        router.push({ name: ROUTE_NAMES.OWNER_STORES });
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('storeForm.createFailed');
    }
};
</script>
