<template>
    <CustomerLayout>
        <div class="mx-auto max-w-6xl px-4 py-8 sm:px-6">
            <div class="mb-6 flex flex-wrap items-center justify-between gap-2">
                <h1 class="text-2xl font-bold">{{ t('nav.cart') }}</h1>
                <BaseButton v-if="cartStores.length > 1" variant="ghost" size="sm" class="text-danger!"
                    @click="askRemove(null)">
                    {{ t('cart.clear') }}
                </BaseButton>
            </div>

            <!-- A cart belongs to an account -->
            <ListState :empty="isEmpty" icon="fa-cart-shopping" :title="t(isAuthenticated ? 'cart.empty' : 'cart.guest')"
                :text="t(isAuthenticated ? 'cart.emptyText' : 'cart.guestText')">
                <template #action>
                    <BaseButton v-if="isAuthenticated" @click="router.push({ name: ROUTE_NAMES.EXPLORE })">
                        {{ t('order.shop') }}
                    </BaseButton>
                    <BaseButton v-else @click="router.push({ name: ROUTE_NAMES.LOGIN })">{{ t('nav.login') }}</BaseButton>
                </template>

                <div class="grid grid-cols-1 items-start gap-6 lg:grid-cols-3">
                    <div class="min-w-0 space-y-4 lg:col-span-2">
                        <section v-for="group in cartStores" :key="group.storeId"
                            class="rounded-xl border border-line bg-card">
                            <div class="flex items-center justify-between gap-4 border-b border-line/60 px-4 py-2">
                                <h2 class="min-w-0 font-semibold wrap-anywhere">
                                    <RouterLink class="hover:text-brand hover:underline"
                                        :to="{ name: ROUTE_NAMES.STORE_DETAIL, params: { slug: group.storeSlug } }">
                                        {{ group.storeName }}
                                    </RouterLink>
                                </h2>
                                <BaseButton variant="ghost" size="sm" class="shrink-0 text-danger!" @click="askRemove(group)">
                                    {{ t('cart.removeAll') }}
                                </BaseButton>
                            </div>

                            <ul class="divide-y divide-line/60">
                                <li v-for="item in group.items" :key="item.productId" class="flex gap-3 p-4 sm:gap-4">
                                    <ProductPhoto :src="item.imageUrl"
                                        class="size-16 shrink-0 rounded-lg border border-line sm:size-20" />
                                    <div class="min-w-0 flex-1">
                                        <RouterLink class="text-sm font-medium wrap-anywhere hover:text-brand hover:underline"
                                            :to="{ name: ROUTE_NAMES.PRODUCT_DETAIL, params: { storeSlug: item.storeSlug, sku: item.sku } }">
                                            {{ item.name }}
                                        </RouterLink>
                                        <p class="mt-0.5 text-sm text-muted">{{ formatCurrency(item.price) }}</p>
                                        <CartNotice :item="item" />

                                        <div class="mt-3 flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
                                            <div class="flex items-center gap-2">
                                                <CartControl v-if="item.available !== false && item.stock !== 0" class="w-32"
                                                    :product="{ id: item.productId, name: item.name, stockQuantity: item.stock }"
                                                    :store="{ id: item.storeId }" />
                                                <BaseButton variant="ghost" size="sm"
                                                    :aria-label="t('cart.removeItem', { name: item.name })"
                                                    @click="cartStore.removeItem(item.productId, item.storeId)">
                                                    {{ t('common.delete') }}
                                                </BaseButton>
                                            </div>
                                            <p class="font-semibold">{{ formatCurrency(item.price * item.quantity) }}</p>
                                        </div>
                                    </div>
                                </li>
                            </ul>
                        </section>
                    </div>

                    <CartSummary>
                        <p v-if="hasProblem" class="mb-3 text-sm text-danger">{{ t('cart.fixFirst') }}</p>
                        <BaseButton size="lg" full-width :disabled="hasProblem"
                            @click="router.push({ name: ROUTE_NAMES.CHECKOUT })">
                            {{ t('cart.checkout') }}
                        </BaseButton>
                    </CartSummary>
                </div>
            </ListState>
        </div>

        <DeleteConfirmModal v-model="showRemove"
            :title="toRemove ? t('cart.removeStoreTitle', { name: toRemove.storeName }) : t('cart.clearTitle')"
            :description="t('cart.removeText')" @confirm="remove" />
    </CustomerLayout>
</template>

<script setup>
import { onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import CustomerLayout from '../../layouts/CustomerLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import ListState from '../../components/common/ListState.vue';
import DeleteConfirmModal from '../../components/modals/DeleteConfirmModal.vue';
import CartControl from '../../components/shop/CartControl.vue';
import CartNotice from '../../components/shop/CartNotice.vue';
import CartSummary from '../../components/shop/CartSummary.vue';
import ProductPhoto from '../../components/shop/ProductPhoto.vue';
import { t } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { useCartStore } from '../../stores/cartStore';
import { ROUTE_NAMES } from '../../utils/constants';
import { formatCurrency } from '../../utils/helper';

const router = useRouter();
const cartStore = useCartStore();
const { isEmpty, cartStores, hasProblem } = storeToRefs(cartStore);
const { isAuthenticated } = storeToRefs(useAuthStore());

const showRemove = ref(false);
// A store of the cart, or null for the whole cart
const toRemove = ref(null);

const askRemove = (group) => {
    toRemove.value = group;
    showRemove.value = true;
};
const remove = () => {
    if (toRemove.value) cartStore.removeStoreItems(toRemove.value.storeId);
    else cartStore.clearCart();
    showRemove.value = false;
};

onMounted(cartStore.refresh);
</script>
