<template>
    <DashboardLayout>
        <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
            <div>
                <h1 class="text-2xl font-bold">{{ t('category.title') }}</h1>
                <p class="mt-0.5 text-sm text-muted">{{ t('category.text') }}</p>
            </div>
            <BaseButton v-if="canWrite" @click="openCreate(null)">
                <i class="fa-solid fa-plus" aria-hidden="true"></i>{{ t('category.add') }}
            </BaseButton>
        </div>

        <ListState :loading="loading" :error="error" :empty="!categories.length" icon="fa-folder"
            :title="t('category.empty')" :text="t('category.emptyText')" @retry="changePage(currentPage)">
            <template #action>
                <BaseButton v-if="canWrite" @click="openCreate(null)">{{ t('category.add') }}</BaseButton>
            </template>

            <!-- One list: a subcategory is indented below its category -->
            <ul class="divide-y divide-line/60 rounded-xl border border-line bg-card">
                <li v-for="category in categories" :key="category.id" class="py-2">
                    <div class="flex items-center justify-between gap-3 px-4 py-1">
                        <div class="min-w-0">
                            <p class="font-medium wrap-anywhere">{{ category.name }}</p>
                            <p class="text-xs text-muted">
                                {{ t('category.products', { count: category.productCount ?? 0 }) }}
                            </p>
                        </div>
                        <div v-if="canWrite" class="shrink-0">
                            <button type="button" class="icon-button" :title="t('category.addSub')"
                                @click="openCreate(category)">
                                <i class="fa-solid fa-plus" aria-hidden="true"></i>
                            </button>
                            <button type="button" class="icon-button" :title="t('common.edit')"
                                @click="openEdit(category)">
                                <i class="fa-solid fa-pen" aria-hidden="true"></i>
                            </button>
                            <button type="button" class="icon-button hover:text-danger" :title="t('common.delete')"
                                @click="openDelete(category)">
                                <i class="fa-solid fa-trash" aria-hidden="true"></i>
                            </button>
                        </div>
                    </div>

                    <ul v-if="category.children?.length" class="ml-6 border-l border-line">
                        <li v-for="child in category.children" :key="child.id"
                            class="flex items-center justify-between gap-3 py-1 pr-4 pl-4">
                            <div class="min-w-0">
                                <p class="text-sm wrap-anywhere">{{ child.name }}</p>
                                <p class="text-xs text-muted">
                                    {{ t('category.products', { count: child.productCount ?? 0 }) }}
                                </p>
                            </div>
                            <div v-if="canWrite" class="shrink-0">
                                <button type="button" class="icon-button" :title="t('common.edit')"
                                    @click="openEdit(child, category)">
                                    <i class="fa-solid fa-pen" aria-hidden="true"></i>
                                </button>
                                <button type="button" class="icon-button hover:text-danger"
                                    :title="t('common.delete')" @click="openDelete(child)">
                                    <i class="fa-solid fa-trash" aria-hidden="true"></i>
                                </button>
                            </div>
                        </li>
                    </ul>
                </li>
            </ul>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalCategories" @change="changePage" />
        </ListState>

        <BaseModal v-model="showFormModal" size="sm" :title="isEdit ? t('category.edit') : parentCategory
            ? t('category.addIn', { name: parentCategory.name }) : t('category.add')"
            :submit-label="t(isEdit ? 'common.saveChanges' : 'category.add')" :loading="formLoading" :error="formError"
            @submit="handleSubmit">
            <div class="space-y-4">
                <label class="block">
                    <span class="form-label">{{ t('common.name') }} <span class="text-danger">*</span></span>
                    <input v-model="form.name" type="text" class="form-field" :placeholder="t('category.nameExample')" />
                </label>
                <label class="block">
                    <span class="form-label">{{ t('common.description') }}</span>
                    <textarea v-model="form.description" rows="2" class="form-field"
                        :placeholder="t('common.descriptionHint')"></textarea>
                </label>
            </div>
        </BaseModal>

        <DeleteConfirmModal v-model="showDeleteModal" :title="t('common.deleteTitle', { name: selectedCategory?.name })"
            :description="t('category.deleteText')" :loading="deleteLoading" :error="deleteError"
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
import { useStoreStore } from '../../stores/storeStore';
import { useAuthStore } from '../../stores/auth';
import { ROLES } from '../../utils/constants';
import { t, tServer } from '../../i18n';

const route = useRoute();
const storeStore = useStoreStore();
const authStore = useAuthStore();

const { categories, totalCategories, loading, error } = storeToRefs(storeStore);
const { userRole } = storeToRefs(authStore);

const storeId = computed(() => route.params.storeId || storeStore.activeStore?.id);
const pageSize = ref(10);
const currentPage = ref(0);

const canWrite = computed(() =>
    [ROLES.OWNER, ROLES.ADMIN, ROLES.MANAGER].includes(userRole.value)
);

// Form state
const showFormModal = ref(false);
const formLoading = ref(false);
const formError = ref(null);
const isEdit = ref(false);
const parentCategory = ref(null);
const selectedCategory = ref(null);

const form = ref({ name: '', description: '' });

const openCreate = (parent) => {
    isEdit.value = false;
    parentCategory.value = parent;
    selectedCategory.value = null;
    form.value = { name: '', description: '' };
    formError.value = null;
    showFormModal.value = true;
};

const openEdit = (category, parent = null) => {
    console.log('parent: ', parent);
    console.log('category: ', category);
    isEdit.value = true;
    selectedCategory.value = category;
    selectedCategory.value.parent = parent; 
    parentCategory.value = parent;
    form.value = { name: category.name, description: category.description || '' };
    formError.value = null;
    showFormModal.value = true;
};

const closeFormModal = () => {
    showFormModal.value = false;
    formError.value = null;
};

const handleSubmit = async () => {
    if (!form.value.name.trim()) {
        formError.value = t('category.required');
        return;
    }
    formLoading.value = true;
    formError.value = null;
    try {
        const data = { ...form.value };
        if (parentCategory.value) data.parentId = parentCategory.value.id;

        if (isEdit.value) {
            await storeStore.updateCategory(storeId.value, selectedCategory.value.id, data);
        } else {
            await storeStore.createCategory(storeId.value, data);
        }

        closeFormModal();
        storeStore.fetchCategories(storeId.value, currentPage.value, pageSize.value);
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('category.saveFailed');
    } finally {
        formLoading.value = false;
    }
};

// Delete
const showDeleteModal = ref(false);
const deleteLoading = ref(false);
const deleteError = ref(null);

const openDelete = (category) => {
    selectedCategory.value = category;
    deleteError.value = null;
    showDeleteModal.value = true;
};

const handleDelete = async () => {
    deleteLoading.value = true;
    deleteError.value = null;
    try {
        await storeStore.deleteCategory(storeId.value, selectedCategory.value.id);
        showDeleteModal.value = false;
        // The last category of this page is gone: show the page before it
        changePage(categories.value.length ? currentPage.value : Math.max(0, currentPage.value - 1));
    } catch (err) {
        deleteError.value = tServer(err.response?.data?.message) ?? t('category.deleteFailed');
    } finally {
        deleteLoading.value = false;
    }
};

const changePage = (page) => {
    currentPage.value = page;
    storeStore.fetchCategories(storeId.value, page, pageSize.value);
};

onMounted(() => {
    storeStore.fetchCategories(storeId.value, 0, pageSize.value);
});
</script>
