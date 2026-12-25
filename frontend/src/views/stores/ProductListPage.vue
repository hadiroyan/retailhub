<template>
    <DashboardLayout>
        <div class="mb-6 flex flex-wrap items-center justify-between gap-3">
            <div>
                <h1 class="text-2xl font-bold">{{ t('product.title') }}</h1>
                <p class="mt-0.5 text-sm text-muted">{{ t('product.text') }}</p>
            </div>
            <BaseButton v-if="canWrite" @click="openCreate">
                <i class="fa-solid fa-plus" aria-hidden="true"></i>{{ t('product.add') }}
            </BaseButton>
        </div>

        <div class="mb-4 grid gap-3 sm:grid-cols-3">
            <input v-model="searchName" type="search" class="form-field" :placeholder="t('product.search')"
                :aria-label="t('product.search')" @input="onSearchInput" />
            <select v-model="filterCategory" class="form-field" :aria-label="t('product.category')"
                @change="fetchWithFilters">
                <option value="">{{ t('product.allCategories') }}</option>
                <option v-for="cat in categories" :key="cat.id" :value="cat.id">{{ cat.name }}</option>
            </select>
            <select v-model="sortByPrice" class="form-field" :aria-label="t('product.sortDefault')"
                @change="fetchWithFilters">
                <option value="">{{ t('product.sortDefault') }}</option>
                <option value="asc">{{ t('product.sortAsc') }}</option>
                <option value="desc">{{ t('product.sortDesc') }}</option>
            </select>
        </div>

        <ListState :loading="loading" :error="error" :empty="!products.length"
            :filtered="!!(searchName || filterCategory)" icon="fa-box" :title="t('product.empty')"
            :text="t('product.emptyText')" @retry="changePage(currentPage)" @reset="resetFilters">
            <template #action>
                <BaseButton v-if="canWrite" @click="openCreate">{{ t('product.add') }}</BaseButton>
            </template>

            <div class="overflow-x-auto rounded-xl border border-line bg-card">
                <table class="data-table">
                    <thead>
                        <tr>
                            <th>{{ t('product.name') }}</th>
                            <th>SKU</th>
                            <th>{{ t('product.category') }}</th>
                            <th>{{ t('product.price') }}</th>
                            <th>{{ t('product.costPrice') }}</th>
                            <th>{{ t('product.stock') }}</th>
                            <th>{{ t('common.status') }}</th>
                            <th v-if="canManageImages"></th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="product in products" :key="product.id">
                            <td>
                                <div class="flex items-center gap-3">
                                    <div
                                        class="flex size-10 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-ink/5">
                                        <img v-if="product.imageUrls?.length" :src="product.imageUrls[0].url" alt=""
                                            class="size-full object-cover" />
                                        <i v-else class="fa-solid fa-box text-field" aria-hidden="true"></i>
                                    </div>
                                    <div class="min-w-0">
                                        <p class="font-medium wrap-anywhere md:line-clamp-2 md:min-w-36">{{ product.name }}</p>
                                        <p v-if="product.description" class="truncate text-xs text-muted md:max-w-48">
                                            {{ product.description }}
                                        </p>
                                    </div>
                                </div>
                            </td>
                            <td data-label="SKU">{{ product.sku }}</td>
                            <td :data-label="t('product.category')">{{ product.category?.name || '-' }}</td>
                            <td :data-label="t('product.price')" class="font-medium md:whitespace-nowrap">
                                {{ formatCurrency(product.price) }}
                            </td>
                            <td :data-label="t('product.costPrice')" class="md:whitespace-nowrap">
                                {{ product.costPrice ? formatCurrency(product.costPrice) : '-' }}
                            </td>
                            <td :data-label="t('product.stock')"
                                :class="{ 'font-medium text-danger': product.stockQuantity <= 0 }">
                                {{ product.stockQuantity }}
                            </td>
                            <td :data-label="t('common.status')"><StatusLabel :status="product.status" /></td>
                            <td v-if="canManageImages" class="whitespace-nowrap md:text-right">
                                <button type="button" class="icon-button" :title="t('product.images')"
                                    @click="openImages(product)">
                                    <i class="fa-solid fa-image" aria-hidden="true"></i>
                                </button>
                                <template v-if="canWrite">
                                    <button type="button" class="icon-button" :title="t('common.edit')"
                                        @click="openEdit(product)">
                                        <i class="fa-solid fa-pen" aria-hidden="true"></i>
                                    </button>
                                    <button type="button" class="icon-button hover:text-danger"
                                        :title="t('common.delete')" @click="openDelete(product)">
                                        <i class="fa-solid fa-trash" aria-hidden="true"></i>
                                    </button>
                                </template>
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
            <PaginationBar :page="currentPage" :size="pageSize" :total="totalProducts" @change="changePage" />
        </ListState>

        <BaseModal v-model="showFormModal" :title="t(isEdit ? 'product.edit' : 'product.add')"
            :submit-label="t(isEdit ? 'common.saveChanges' : 'product.add')" :loading="formLoading" :error="formError"
            @submit="handleSubmit">
            <div class="space-y-4">
                <!-- The SKU cannot be changed later -->
                <label v-if="!isEdit" class="block">
                    <span class="form-label">SKU <span class="text-danger">*</span></span>
                    <input v-model="form.sku" type="text" class="form-field" :placeholder="t('product.skuExample')" />
                </label>
                <label class="block">
                    <span class="form-label">{{ t('common.name') }} <span class="text-danger">*</span></span>
                    <input v-model="form.name" type="text" class="form-field" :placeholder="t('product.nameHint')" />
                </label>
                <label class="block">
                    <span class="form-label">{{ t('common.description') }}</span>
                    <textarea v-model="form.description" rows="2" class="form-field"
                        :placeholder="t('common.descriptionHint')"></textarea>
                </label>
                <div class="grid grid-cols-2 items-end gap-4">
                    <label class="block">
                        <span class="form-label">{{ t('product.price') }} <span class="text-danger">*</span></span>
                        <input v-model.number="form.price" type="number" min="0" class="form-field" placeholder="0" />
                    </label>
                    <label class="block">
                        <span class="form-label">{{ t('product.costPrice') }}</span>
                        <input v-model.number="form.costPrice" type="number" min="0" class="form-field"
                            placeholder="0" />
                    </label>
                    <label class="block">
                        <span class="form-label">{{ t('product.stock') }}</span>
                        <input v-model.number="form.stockQuantity" type="number" min="0" class="form-field"
                            placeholder="0" />
                    </label>
                    <label class="block">
                        <span class="form-label">{{ t('product.minStock') }}</span>
                        <input v-model.number="form.minStockLevel" type="number" min="0" class="form-field"
                            placeholder="10" />
                    </label>
                    <label class="block">
                        <span class="form-label">{{ t('product.category') }}</span>
                        <select v-model="form.categoryId" class="form-field">
                            <option value="">{{ t('product.noCategory') }}</option>
                            <option v-for="cat in allCategories" :key="cat.id" :value="cat.id">{{ cat.name }}</option>
                        </select>
                    </label>
                    <label class="block">
                        <span class="form-label">{{ t('common.status') }}</span>
                        <select v-model="form.status" class="form-field">
                            <option v-for="status in ['ACTIVE', 'DRAFT', 'OUT_OF_STOCK']" :key="status" :value="status">
                                {{ t(`status.${status}`) }}
                            </option>
                        </select>
                    </label>
                </div>
            </div>
        </BaseModal>

        <BaseModal v-model="showImageModal" :title="t('product.images')" :subtitle="selectedProduct?.name"
            :loading="imageLoading" :error="imageError">
            <p class="mb-3 text-muted">{{ t('product.imageCount', { count: selectedProduct?.imageUrls?.length || 0 }) }}</p>
            <ul v-if="selectedProduct?.imageUrls?.length" class="mb-5 grid grid-cols-2 gap-3 sm:grid-cols-3">
                <li v-for="(image, index) in selectedProduct.imageUrls" :key="image.publicId"
                    class="relative aspect-square overflow-hidden rounded-lg border border-line bg-white">
                    <img :src="image.url" :alt="t('product.image', { number: index + 1 })"
                        class="size-full object-contain" />
                    <span v-if="index === 0"
                        class="absolute bottom-1.5 left-1.5 rounded bg-card px-1.5 py-0.5 text-xs font-medium">
                        {{ t('product.mainImage') }}
                    </span>
                    <button type="button" class="icon-button absolute top-1.5 right-1.5 bg-card hover:text-danger"
                        :title="t('product.deleteImage', { number: index + 1 })" :disabled="imageLoading"
                        @click="handleDeleteImage(image.publicId)">
                        <i class="fa-solid fa-trash" aria-hidden="true"></i>
                    </button>
                </li>
            </ul>
            <p v-else class="mb-5 rounded-lg bg-ink/5 py-8 text-center text-muted">{{ t('product.noImages') }}</p>

            <div v-if="(selectedProduct?.imageUrls?.length || 0) < 5">
                <label class="form-label" for="product-image">{{ t('product.uploadLabel') }}</label>
                <p id="product-image-hint" class="mb-2 text-muted">{{ t('product.uploadHint') }}</p>
                <div class="flex flex-wrap items-center gap-3">
                    <input id="product-image" aria-describedby="product-image-hint" ref="fileInputRef" type="file" accept="image/jpeg,image/png,image/webp"
                        class="min-w-0 flex-1 text-sm text-muted file:mr-3 file:rounded-lg file:border file:border-field file:bg-transparent file:px-3 file:py-2 file:font-medium file:text-ink"
                        @change="handleFileSelect" />
                    <BaseButton :disabled="!selectedFile" :loading="imageLoading" @click="handleUploadImage">
                        {{ t('product.upload') }}
                    </BaseButton>
                </div>
            </div>
            <p v-else class="text-muted">{{ t('product.maxImages') }}</p>
        </BaseModal>

        <DeleteConfirmModal v-model="showDeleteModal" :title="t('common.deleteTitle', { name: selectedProduct?.name })"
            :description="t('product.deleteText')" :loading="deleteLoading" :error="deleteError"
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
import StatusLabel from '../../components/common/StatusLabel.vue';
import { useStoreStore } from '../../stores/storeStore';
import { useAuthStore } from '../../stores/auth';
import { ROLES } from '../../utils/constants';
import { formatCurrency, debounce } from '../../utils/helper';
import { t, tServer } from '../../i18n';

const route = useRoute();
const storeStore = useStoreStore();
const authStore = useAuthStore();

const { products, totalProducts, categories, loading, error } = storeToRefs(storeStore);
const { userRole } = storeToRefs(authStore);

const storeId = computed(() => route.params.storeId || storeStore.activeStore?.id);
const pageSize = ref(10);
const currentPage = ref(0);

// Filters
const searchName = ref('');
const filterCategory = ref('');
const sortByPrice = ref('');

const canWrite = computed(() =>
    [ROLES.OWNER, ROLES.ADMIN, ROLES.MANAGER].includes(userRole.value)
);
const canManageImages = computed(() => canWrite.value || userRole.value === ROLES.STAFF);

// Flatten categories for select (root + children)
const allCategories = computed(() => {
    const result = [];
    categories.value.forEach(cat => {
        result.push(cat);
        if (cat.children) cat.children.forEach(child => result.push(child));
    });
    return result;
});

const fetchWithFilters = () => {
    currentPage.value = 0;
    storeStore.fetchInternalProducts(storeId.value, {
        name: searchName.value || undefined,
        categoryId: filterCategory.value || undefined,
        sortByPrice: sortByPrice.value || undefined,
        page: 0,
        size: pageSize.value,
    });
};

const resetFilters = () => {
    searchName.value = '';
    filterCategory.value = '';
    fetchWithFilters();
};

const onSearchInput = debounce(fetchWithFilters, 400);

// Form state
const showFormModal = ref(false);
const formLoading = ref(false);
const formError = ref(null);
const isEdit = ref(false);
const selectedProduct = ref(null);

const defaultForm = () => ({
    sku: '', name: '', description: '',
    price: null, costPrice: null,
    stockQuantity: 0, minStockLevel: 10,
    categoryId: '', status: 'ACTIVE',
});

const form = ref(defaultForm());

const openCreate = () => {
    isEdit.value = false;
    selectedProduct.value = null;
    form.value = defaultForm();
    formError.value = null;
    showFormModal.value = true;
};

const openEdit = (product) => {
    isEdit.value = true;
    selectedProduct.value = product;
    form.value = {
        name: product.name,
        description: product.description || '',
        price: product.price,
        costPrice: product.costPrice || null,
        stockQuantity: product.stockQuantity,
        minStockLevel: product.minStockLevel || 0,
        categoryId: product.category?.id || '',
        status: product.status,
    };
    formError.value = null;
    showFormModal.value = true;
};

const closeFormModal = () => {
    showFormModal.value = false;
    formError.value = null;
};

const handleSubmit = async () => {
    if (!form.value.name?.trim() || !form.value.price) {
        formError.value = t('product.required');
        return;
    }
    if (!isEdit.value && !form.value.sku?.trim()) {
        formError.value = t('product.skuRequired');
        return;
    }
    formLoading.value = true;
    formError.value = null;
    try {
        const data = { ...form.value };
        if (!data.categoryId) delete data.categoryId;
        if (!data.costPrice) delete data.costPrice;

        if (isEdit.value) {
            // An order may have lowered the stock since this list was loaded
            if (data.stockQuantity === selectedProduct.value.stockQuantity) delete data.stockQuantity;
            await storeStore.updateProduct(storeId.value, selectedProduct.value.id, data);
        } else {
            await storeStore.createProduct(storeId.value, data);
        }
        closeFormModal();
        fetchWithFilters();
    } catch (err) {
        formError.value = tServer(err.response?.data?.message) ?? t('product.saveFailed');
    } finally {
        formLoading.value = false;
    }
};

// Delete
const showDeleteModal = ref(false);
const deleteLoading = ref(false);
const deleteError = ref(null);

const openDelete = (product) => {
    selectedProduct.value = product;
    deleteError.value = null;
    showDeleteModal.value = true;
};

const handleDelete = async () => {
    deleteLoading.value = true;
    deleteError.value = null;
    try {
        await storeStore.deleteProduct(storeId.value, selectedProduct.value.id);
        showDeleteModal.value = false;
        fetchWithFilters();
    } catch (err) {
        deleteError.value = tServer(err.response?.data?.message) ?? t('product.deleteFailed');
    } finally {
        deleteLoading.value = false;
    }
};

const changePage = (page) => {
    currentPage.value = page;
    storeStore.fetchInternalProducts(storeId.value, {
        name: searchName.value || undefined,
        categoryId: filterCategory.value || undefined,
        sortByPrice: sortByPrice.value || undefined,
        page,
        size: pageSize.value,
    });
};

// Image management
const showImageModal = ref(false);
const imageLoading = ref(false);
const imageError = ref(null);
const selectedFile = ref(null);
const fileInputRef = ref(null);

const openImages = (product) => {
    selectedProduct.value = product;
    selectedFile.value = null;
    imageError.value = null;
    showImageModal.value = true;
};

const handleFileSelect = (event) => {
    selectedFile.value = event.target.files[0] || null;
    imageError.value = null;
};

const handleUploadImage = async () => {
    if (!selectedFile.value) return;
    imageLoading.value = true;
    imageError.value = null;
    try {
        const formData = new FormData();
        formData.append('image', selectedFile.value);
        const result = await storeStore.uploadProductImage(
            storeId.value, selectedProduct.value.id, formData
        );
        // Update selectedProduct with new data
        selectedProduct.value = result;
        // Reset file input
        selectedFile.value = null;
        if (fileInputRef.value) fileInputRef.value.value = '';
        // Refresh list
        fetchWithFilters();
    } catch (err) {
        console.log(err);

        imageError.value = tServer(err.response?.data?.message) ?? t('product.uploadFailed');
    } finally {
        imageLoading.value = false;
    }
};

const handleDeleteImage = async (publicId) => {
    imageLoading.value = true;
    imageError.value = null;
    try {
        const result = await storeStore.deleteProductImage(
            storeId.value, selectedProduct.value.id, publicId
        );
        selectedProduct.value = result;
        fetchWithFilters();
    } catch (err) {
        imageError.value = tServer(err.response?.data?.message) ?? t('product.deleteImageFailed');
    } finally {
        imageLoading.value = false;
    }
};

onMounted(async () => {
    await storeStore.fetchCategories(storeId.value, 0, 100);
    fetchWithFilters();
});
</script>
