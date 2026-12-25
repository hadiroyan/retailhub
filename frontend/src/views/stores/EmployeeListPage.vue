<template>
    <DashboardLayout>
        <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
            <div>
                <h1 class="text-2xl font-bold">{{ t('employee.title') }}</h1>
                <p class="mt-0.5 text-sm text-muted">{{ t('employee.text') }}</p>
            </div>
            <BaseButton v-if="canWrite" @click="openCreate">
                <i class="fa-solid fa-plus" aria-hidden="true"></i>{{ t('employee.add') }}
            </BaseButton>
        </div>

        <ListState :loading="loading" :error="error" :empty="!employees.length" icon="fa-users"
            :title="t('employee.empty')" :text="t('employee.emptyText')" @retry="changePage(currentPage)">
            <template #action>
                <BaseButton v-if="canWrite" @click="openCreate">{{ t('employee.add') }}</BaseButton>
            </template>

            <div class="overflow-x-auto rounded-xl border border-line bg-card">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>{{ t('employee.name') }}</th>
                            <th>{{ t('common.email') }}</th>
                            <th>{{ t('employee.role') }}</th>
                            <th>{{ t('employee.verified') }}</th>
                            <th v-if="canWrite"></th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="employee in employees" :key="employee.id">
                            <td class="font-medium">{{ employee.fullName }}</td>
                            <td :data-label="t('common.email')">{{ employee.email }}</td>
                            <td :data-label="t('employee.role')">{{ t(`role.${employee.role}`) }}</td>
                            <td :data-label="t('employee.verified')"
                                :class="employee.emailVerified ? 'text-success' : 'text-muted'">
                                {{ t(employee.emailVerified ? 'employee.yes' : 'employee.no') }}
                            </td>
                            <td v-if="canWrite" class="whitespace-nowrap md:text-right">
                                <template v-if="canManage(employee)">
                                    <button type="button" class="icon-button" :title="t('employee.editRole')"
                                        @click="openEditRole(employee)">
                                        <i class="fa-solid fa-pen" aria-hidden="true"></i>
                                    </button>
                                    <button type="button" class="icon-button hover:text-danger"
                                        :title="t('employee.remove')" @click="openDelete(employee)">
                                        <i class="fa-solid fa-user-minus" aria-hidden="true"></i>
                                    </button>
                                </template>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalEmployees" @change="changePage" />
        </ListState>

        <BaseModal v-model="showCreateModal" size="sm" :title="t('employee.add')" :submit-label="t('employee.add')"
            :loading="createLoading" :error="createError" @submit="handleCreate">
            <div class="space-y-4">
                <label class="block">
                    <span class="form-label">{{ t('employee.name') }} <span class="text-danger">*</span></span>
                    <input v-model="createForm.fullName" type="text" class="form-field" autocomplete="off"
                        :placeholder="t('employee.nameExample')" />
                </label>
                <label class="block">
                    <span class="form-label">{{ t('common.email') }} <span class="text-danger">*</span></span>
                    <input v-model.trim="createForm.email" type="email" class="form-field" autocomplete="off"
                        :placeholder="t('employee.emailExample')" />
                </label>
                <BaseInput v-model="createForm.password" type="password" :label="t('auth.password')" required
                    autocomplete="new-password" :placeholder="t('employee.passwordHint')" />
                <label class="block">
                    <span class="form-label">{{ t('employee.role') }} <span class="text-danger">*</span></span>
                    <select v-model="createForm.role" class="form-field">
                        <option value="">{{ t('employee.chooseRole') }}</option>
                        <option v-for="role in assignableRoles" :key="role" :value="role">{{ t(`role.${role}`) }}</option>
                    </select>
                    <span v-if="createForm.role" class="mt-1 block text-muted">{{ t(`employee.can.${createForm.role}`) }}</span>
                </label>
            </div>
        </BaseModal>

        <BaseModal v-model="showEditModal" size="sm" :title="t('employee.editRole')"
            :subtitle="selectedEmployee?.fullName" :submit-label="t('common.save')" :loading="editLoading"
            :error="editError" @submit="handleEditRole">
            <label class="block">
                <span class="form-label">{{ t('employee.role') }}</span>
                <select v-model="editRole" class="form-field">
                    <option v-for="role in assignableRoles" :key="role" :value="role">{{ t(`role.${role}`) }}</option>
                </select>
                <span class="mt-1 block text-muted">{{ t(`employee.can.${editRole}`) }}</span>
            </label>
        </BaseModal>

        <DeleteConfirmModal v-model="showDeleteModal"
            :title="t('employee.removeTitle', { name: selectedEmployee?.fullName })"
            :description="t('employee.removeText')" :confirm-label="t('employee.removeConfirm')" :loading="deleteLoading" :error="deleteError"
            @confirm="handleDelete" />
    </DashboardLayout>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue';
import { useRoute } from 'vue-router';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import BaseInput from '../../components/common/BaseInput.vue';
import BaseModal from '../../components/common/BaseModal.vue';
import DeleteConfirmModal from '../../components/modals/DeleteConfirmModal.vue';
import ListState from '../../components/common/ListState.vue';
import PaginationBar from '../../components/common/PaginationBar.vue';
import { useStoreStore } from '../../stores/storeStore';
import { useAuthStore } from '../../stores/auth';
import { ROLES } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const route = useRoute();
const storeStore = useStoreStore();
const authStore = useAuthStore();

const { employees, totalEmployees, loading, error } = storeToRefs(storeStore);
const { userRole } = storeToRefs(authStore);

const storeId = computed(() => route.params.storeId || storeStore.activeStore?.id);
const pageSize = ref(10);
const currentPage = ref(0);

// Permission
const canWrite = computed(() =>
    [ROLES.OWNER, ROLES.ADMIN].includes(userRole.value)
);

// Only the OWNER may change or remove an ADMIN
const canManage = (employee) => userRole.value === ROLES.OWNER || employee.role !== ROLES.ADMIN;

// Assignable roles — ADMIN cannot assign ADMIN
const assignableRoles = computed(() => {
    if (userRole.value === ROLES.OWNER) return ['ADMIN', 'MANAGER', 'STAFF'];
    return ['MANAGER', 'STAFF'];
});

// Create
const showCreateModal = ref(false);
const createLoading = ref(false);
const createError = ref(null);
const emptyForm = () => ({ fullName: '', email: '', password: '', role: '' });
const createForm = ref(emptyForm());

const openCreate = () => {
    createForm.value = emptyForm();
    createError.value = null;
    showCreateModal.value = true;
};

const handleCreate = async () => {
    createError.value = null;
    if (!createForm.value.fullName.trim() || !createForm.value.email ||
        !createForm.value.password || !createForm.value.role) {
        createError.value = t('employee.required');
        return;
    }
    if (createForm.value.password.length < 8) {
        createError.value = t('auth.passwordShort');
        return;
    }
    createLoading.value = true;
    try {
        await storeStore.createEmployee(storeId.value, createForm.value);
        showCreateModal.value = false;
    } catch (err) {
        // The message of the server tells the person to log in, but this is an account of someone else
        createError.value = err.response?.status === 409 ? t('employee.emailTaken') : tServer(err.response?.data?.message) ?? t('employee.addFailed');
    } finally {
        createLoading.value = false;
    }
};

// Edit role
const showEditModal = ref(false);
const editLoading = ref(false);
const editError = ref(null);
const editRole = ref('');
const selectedEmployee = ref(null);

const openEditRole = (employee) => {
    selectedEmployee.value = employee;
    editRole.value = employee.role;
    editError.value = null;
    showEditModal.value = true;
};

const handleEditRole = async () => {
    editError.value = null;
    editLoading.value = true;
    try {
        await storeStore.updateEmployeeRole(storeId.value, selectedEmployee.value.id, { role: editRole.value });
        showEditModal.value = false;
    } catch (err) {
        editError.value = tServer(err.response?.data?.message) ?? t('employee.roleFailed');
    } finally {
        editLoading.value = false;
    }
};

// Delete
const showDeleteModal = ref(false);
const deleteLoading = ref(false);
const deleteError = ref(null);

const openDelete = (employee) => {
    selectedEmployee.value = employee;
    deleteError.value = null;
    showDeleteModal.value = true;
};

const handleDelete = async () => {
    deleteLoading.value = true;
    deleteError.value = null;
    try {
        await storeStore.removeEmployee(storeId.value, selectedEmployee.value.id);
        showDeleteModal.value = false;
        // The last employee of this page is gone: show the page before it
        changePage(employees.value.length ? currentPage.value : Math.max(0, currentPage.value - 1));
    } catch (err) {
        deleteError.value = tServer(err.response?.data?.message) ?? t('employee.removeFailed');
    } finally {
        deleteLoading.value = false;
    }
};

const changePage = (page) => {
    currentPage.value = page;
    storeStore.fetchEmployees(storeId.value, page, pageSize.value);
};

onMounted(() => {
    storeStore.fetchEmployees(storeId.value, 0, pageSize.value);
});
</script>
