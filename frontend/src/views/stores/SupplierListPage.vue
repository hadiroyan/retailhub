<template>
    <DashboardLayout>
        <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
            <div>
                <h1 class="text-2xl font-bold">{{ t('supplier.title') }}</h1>
                <p class="mt-0.5 text-sm text-muted">{{ t('supplier.text') }}</p>
            </div>
            <BaseButton v-if="canWrite" @click="openCreate">
                <i class="fa-solid fa-plus" aria-hidden="true"></i>{{ t('supplier.add') }}
            </BaseButton>
        </div>

        <ListState :loading="loading" :error="error" :empty="!suppliers.length" icon="fa-truck"
            :title="t('supplier.empty')" :text="t('supplier.emptyText')" @retry="fetchSuppliers">
            <template #action>
                <BaseButton v-if="canWrite" @click="openCreate">{{ t('supplier.add') }}</BaseButton>
            </template>

            <div class="overflow-x-auto rounded-xl border border-line bg-card">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>{{ t('common.name') }}</th>
                            <th>{{ t('supplier.contact') }}</th>
                            <th>{{ t('common.phone') }}</th>
                            <th>{{ t('common.email') }}</th>
                            <th v-if="canWrite"></th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="supplier in suppliers" :key="supplier.id">
                            <td>
                                <p class="font-medium wrap-anywhere">{{ supplier.name }}</p>
                                <p v-if="supplier.address" class="text-xs text-muted md:max-w-56 md:truncate">
                                    {{ supplier.address }}
                                </p>
                            </td>
                            <td :data-label="t('supplier.contact')">{{ supplier.contactPerson || '-' }}</td>
                            <td :data-label="t('common.phone')">{{ supplier.phone || '-' }}</td>
                            <td :data-label="t('common.email')">{{ supplier.email || '-' }}</td>
                            <td v-if="canWrite" class="whitespace-nowrap md:text-right">
                                <button type="button" class="icon-button" :title="t('common.edit')"
                                    @click="openEdit(supplier)">
                                    <i class="fa-solid fa-pen" aria-hidden="true"></i>
                                </button>
                                <button type="button" class="icon-button hover:text-danger"
                                    :title="t('common.delete')" @click="openDelete(supplier)">
                                    <i class="fa-solid fa-trash" aria-hidden="true"></i>
                                </button>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalSuppliers" @change="changePage" />
        </ListState>

        <BaseModal v-model="showFormModal" :title="t(isEdit ? 'supplier.edit' : 'supplier.add')"
            :submit-label="t(isEdit ? 'common.saveChanges' : 'supplier.add')" :loading="formLoading" :error="formError"
            @submit="handleSubmit">
            <div class="space-y-4">
                <label class="block">
                    <span class="form-label">{{ t('common.name') }} <span class="text-danger">*</span></span>
                    <input v-model="form.name" type="text" class="form-field" :placeholder="t('supplier.nameExample')" />
                </label>
                <label class="block">
                    <span class="form-label">{{ t('supplier.contact') }}</span>
                    <input v-model="form.contactPerson" type="text" class="form-field"
                        :placeholder="t('supplier.contactExample')" />
                </label>
                <div class="grid gap-4 sm:grid-cols-2">
                    <label class="block">
                        <span class="form-label">{{ t('common.phone') }}</span>
                        <input v-model="form.phone" type="tel" maxlength="20" class="form-field" placeholder="08123456789" />
                    </label>
                    <label class="block">
                        <span class="form-label">{{ t('common.email') }}</span>
                        <input v-model="form.email" type="email" class="form-field" placeholder="supplier@email.com" />
                    </label>
                </div>
                <label class="block">
                    <span class="form-label">{{ t('common.address') }}</span>
                    <textarea v-model="form.address" rows="2" class="form-field"></textarea>
                </label>
                <label class="block">
                    <span class="form-label">{{ t('common.notes') }}</span>
                    <textarea v-model="form.notes" rows="2" class="form-field"
                        :placeholder="t('common.notesHint')"></textarea>
                </label>
            </div>
        </BaseModal>

        <DeleteConfirmModal v-model="showDeleteModal" :title="t('common.deleteTitle', { name: selectedSupplier?.name })"
            :description="t('supplier.deleteText')" :loading="deleteLoading" :error="deleteError"
            @confirm="handleDelete" />
    </DashboardLayout>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import BaseModal from '../../components/common/BaseModal.vue';
import DeleteConfirmModal from '../../components/modals/DeleteConfirmModal.vue';
import ListState from '../../components/common/ListState.vue';
import PaginationBar from '../../components/common/PaginationBar.vue';
import { useSupplierStore } from '../../stores/supplierStore';
import { useAuthStore } from '../../stores/auth';
import { ROLES } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const route = useRoute();
const supplierStore = useSupplierStore();
const authStore = useAuthStore();

const { suppliers, totalSuppliers, loading, error } = storeToRefs(supplierStore);
const { userRole } = storeToRefs(authStore);

const storeId = computed(() => route.params.storeId || supplierStore.activeStore?.id);
const pageSize = ref(10);
const currentPage = ref(0);

const canWrite = computed(() =>
    [ROLES.OWNER, ROLES.ADMIN].includes(userRole.value)
);

const fetchSuppliers = () => {
    supplierStore.fetchSuppliers(storeId.value, {
        page: currentPage.value,
        size: pageSize.value,
    });
};

const changePage = (page) => {
    currentPage.value = page;
    fetchSuppliers();
};

// Form state
const showFormModal = ref(false);
const formLoading = ref(false);
const formError = ref(null);
const isEdit = ref(false);
const selectedSupplier = ref(null);

const defaultForm = () => ({
    name: '',
    contactPerson: '',
    phone: '',
    email: '',
    address: '',
    notes: '',
});

const form = ref(defaultForm());

const openCreate = () => {
    isEdit.value = false;
    selectedSupplier.value = null;
    form.value = defaultForm();
    formError.value = null;
    showFormModal.value = true;
};

const openEdit = (supplier) => {
    isEdit.value = true;
    selectedSupplier.value = supplier;
    form.value = {
        name: supplier.name,
        contactPerson: supplier.contactPerson || '',
        phone: supplier.phone || '',
        email: supplier.email || '',
        address: supplier.address || '',
        notes: supplier.notes || '',
    };
    formError.value = null;
    showFormModal.value = true;
};

const closeFormModal = () => {
    showFormModal.value = false;
    formError.value = null;
};

const handleSubmit = async () => {
    if (!form.value.name?.trim()) {
        formError.value = t('supplier.required');
        return;
    }
    formLoading.value = true;
    formError.value = null;
    try {
        const data = { ...form.value };
        if (!data.contactPerson) delete data.contactPerson;
        if (!data.phone) delete data.phone;
        if (!data.email) delete data.email;
        if (!data.address) delete data.address;
        if (!data.notes) delete data.notes;

        if (isEdit.value) {
            await supplierStore.updateSupplier(storeId.value, selectedSupplier.value.id, data);
        } else {
            await supplierStore.createSupplier(storeId.value, data);
        }
        closeFormModal();
        fetchSuppliers();
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('supplier.saveFailed');
    } finally {
        formLoading.value = false;
    }
};

// Delete
const showDeleteModal = ref(false);
const deleteLoading = ref(false);
const deleteError = ref(null);

const openDelete = (supplier) => {
    selectedSupplier.value = supplier;
    deleteError.value = null;
    showDeleteModal.value = true;
};

const handleDelete = async () => {
    deleteLoading.value = true;
    deleteError.value = null;
    try {
        await supplierStore.deleteSupplier(storeId.value, selectedSupplier.value.id);
        showDeleteModal.value = false;
        // The last supplier of this page is gone: show the page before it
        changePage(suppliers.value.length ? currentPage.value : Math.max(0, currentPage.value - 1));
    } catch (err) {
        deleteError.value = tServer(err.response?.data?.message) ?? t('supplier.deleteFailed');
    } finally {
        deleteLoading.value = false;
    }
};

onMounted(() => {
    fetchSuppliers();
});
</script>
