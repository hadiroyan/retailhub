<template>
    <CustomerLayout>
        <div class="mx-auto max-w-6xl px-4 py-8 sm:px-6">
            <!-- Placing the orders empties the cart -->
            <div v-if="orderSuccess" role="status" class="mx-auto flex max-w-md flex-col items-center py-16 text-center">
                <i class="fa-solid fa-circle-check text-4xl text-success" aria-hidden="true"></i>
                <h1 class="mt-4 text-2xl font-bold">{{ t('checkout.success') }}</h1>
                <p class="mt-1 mb-6 text-sm text-muted">{{ t('checkout.successText') }}</p>
                <div class="flex flex-wrap justify-center gap-3">
                    <BaseButton @click="router.replace({ name: ROUTE_NAMES.ORDER_HISTORY })">{{ t('checkout.toOrders') }}</BaseButton>
                    <BaseButton variant="outline" @click="router.replace({ name: ROUTE_NAMES.EXPLORE })">
                        {{ t('checkout.shopMore') }}
                    </BaseButton>
                </div>
            </div>

            <template v-else>
                <RouterLink :to="{ name: ROUTE_NAMES.CART }"
                    class="mb-4 inline-flex h-10 items-center gap-2 rounded-lg text-sm text-muted hover:text-ink">
                    <i class="fa-solid fa-arrow-left" aria-hidden="true"></i>{{ t('nav.cart') }}
                </RouterLink>
                <h1 class="mb-6 text-2xl font-bold">{{ t('title.checkout') }}</h1>

                <ListState :empty="isEmpty" icon="fa-cart-shopping" :title="t('cart.empty')" :text="t('cart.emptyText')">
                    <template #action>
                        <BaseButton @click="router.push({ name: ROUTE_NAMES.EXPLORE })">{{ t('order.shop') }}</BaseButton>
                    </template>

                    <form ref="formElement" class="grid grid-cols-1 items-start gap-6 lg:grid-cols-3" novalidate
                        @submit.prevent="handlePlaceOrder">
                        <div class="min-w-0 space-y-4 lg:col-span-2">
                            <section class="rounded-xl border border-line bg-card p-4 sm:p-6">
                                <h2 class="mb-4 font-semibold">{{ t('checkout.shipping') }}</h2>

                                <div v-if="!isProfileComplete">
                                    <p class="font-medium">{{ t('checkout.profileTitle') }}</p>
                                    <p class="mt-1 mb-4 text-sm text-muted">{{ t('checkout.profileText') }}</p>
                                    <BaseButton @click="router.push({ name: ROUTE_NAMES.PROFILE })">
                                        {{ t('checkout.profileConfirm') }}
                                    </BaseButton>
                                </div>

                                <div v-else class="grid gap-4 sm:grid-cols-2">
                                    <BaseInput v-model="form.fullName" :label="t('order.recipient')" required maxlength="100"
                                        autocomplete="name" :error="errors.fullName" />
                                    <BaseInput v-model="form.phone" type="tel" :label="t('common.phone')" required
                                        maxlength="20" autocomplete="tel" :placeholder="t('checkout.phoneExample')"
                                        :error="errors.phone" />
                                    <div class="sm:col-span-2">
                                        <label for="shipping-address" class="form-label">
                                            {{ t('order.address') }}
                                            <span class="text-danger" aria-hidden="true">*</span>
                                        </label>
                                        <textarea id="shipping-address" v-model="form.shippingAddress" rows="3" required
                                            autocomplete="street-address" class="form-field"
                                            :class="{ 'border-danger!': errors.shippingAddress }"
                                            :aria-invalid="!!errors.shippingAddress"
                                            :aria-describedby="errors.shippingAddress ? 'shipping-address-error' : undefined"></textarea>
                                        <p v-if="errors.shippingAddress" id="shipping-address-error"
                                            class="mt-1 text-sm text-danger">{{ errors.shippingAddress }}</p>
                                    </div>
                                    <div class="sm:col-span-2">
                                        <BaseInput v-model="form.notes" :label="t('common.notes')"
                                            :help-text="t('common.notesHint')" />
                                    </div>
                                </div>
                            </section>

                            <section v-for="group in cartStores" :key="group.storeId"
                                class="rounded-xl border border-line bg-card">
                                <h2 class="border-b border-line/60 px-4 py-3 font-semibold wrap-anywhere">{{ group.storeName }}</h2>
                                <ul class="divide-y divide-line/60">
                                    <li v-for="item in group.items" :key="item.productId" class="flex gap-3 px-4 py-3 text-sm">
                                        <ProductPhoto :src="item.imageUrl" class="size-12 shrink-0 rounded-lg border border-line" />
                                        <div class="min-w-0 flex-1">
                                            <p class="font-medium wrap-anywhere">{{ item.name }}</p>
                                            <p class="text-xs text-muted">{{ item.quantity }} x {{ formatCurrency(item.price) }}</p>
                                            <CartNotice :item="item" />
                                        </div>
                                        <p class="shrink-0 font-medium">{{ formatCurrency(item.price * item.quantity) }}</p>
                                    </li>
                                </ul>
                            </section>
                        </div>

                        <CartSummary>
                            <p v-if="serverError" role="alert" class="mb-3 text-sm text-danger">{{ serverError }}</p>
                            <p v-if="hasProblem" class="mb-3 text-sm text-danger">
                                {{ t('cart.fixFirst') }}
                                <RouterLink :to="{ name: ROUTE_NAMES.CART }" class="font-semibold underline">
                                    {{ t('checkout.editCart') }}
                                </RouterLink>
                            </p>
                            <BaseButton type="submit" size="lg" full-width :loading="loading"
                                :disabled="!isProfileComplete || hasProblem">
                                {{ t('checkout.place') }}
                            </BaseButton>
                        </CartSummary>
                    </form>
                </ListState>
            </template>
        </div>
    </CustomerLayout>
</template>

<script setup>
import { ref, computed, nextTick, onMounted } from 'vue';
import { useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import CustomerLayout from '../../layouts/CustomerLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import BaseInput from '../../components/common/BaseInput.vue';
import ListState from '../../components/common/ListState.vue';
import CartNotice from '../../components/shop/CartNotice.vue';
import CartSummary from '../../components/shop/CartSummary.vue';
import ProductPhoto from '../../components/shop/ProductPhoto.vue';
import { t, tServer } from '../../i18n';
import { useCartStore } from '../../stores/cartStore';
import { useAuthStore } from '../../stores/auth';
import { useOrderStore } from '../../stores/orderStore';
import { ROUTE_NAMES } from '../../utils/constants';
import { formatCurrency } from '../../utils/helper';

const router = useRouter();
const cartStore = useCartStore();
const orderStore = useOrderStore();

const { cartStores, isEmpty, hasProblem } = storeToRefs(cartStore);
const { user } = storeToRefs(useAuthStore());

const isProfileComplete = computed(() => !!(user.value?.phone && user.value?.address));

const form = ref({
    fullName: user.value?.fullName || '',
    phone: user.value?.phone || '',
    shippingAddress: user.value?.address || '',
    notes: '',
});
const formElement = ref(null);
const errors = ref({});
const loading = ref(false);
const serverError = ref(null);
const orderSuccess = ref(false);

const validate = () => {
    errors.value = {};
    if (!form.value.fullName.trim()) errors.value.fullName = t('checkout.recipientRequired');
    if (!form.value.phone.trim()) errors.value.phone = t('checkout.phoneRequired');
    if (!form.value.shippingAddress.trim()) errors.value.shippingAddress = t('checkout.addressRequired');
    return !Object.keys(errors.value).length;
};

const handlePlaceOrder = async () => {
    if (loading.value || !isProfileComplete.value || hasProblem.value) return;
    serverError.value = null;
    if (!validate()) {
        // On a phone the fields are far above the button
        await nextTick();
        formElement.value.querySelector('[aria-invalid="true"]')?.focus();
        return;
    }

    loading.value = true;
    const placedStores = [];

    try {
        // The server charges the price of now, so the customer must have seen that price
        if (await cartStore.refresh()) {
            serverError.value = t('checkout.changed');
            return;
        }

        // Loop cartStores — create one order per store
        for (const storeGroup of cartStores.value) {
            await orderStore.createOrder({
                storeId: storeGroup.storeId,
                recipientName: form.value.fullName,
                phone: form.value.phone,
                shippingAddress: form.value.shippingAddress,
                notes: form.value.notes || undefined,
                items: storeGroup.items.map(item => ({
                    productId: item.productId,
                    quantity: item.quantity,
                })),
            });
            // Remove it right away, so a retry after a failure does not order it again
            cartStore.removeStoreItems(storeGroup.storeId);
            placedStores.push(storeGroup.storeName);
        }
        orderSuccess.value = true;
    } catch (err) {
        const message = tServer(err.response?.data?.message) ?? t('checkout.failed');
        serverError.value = placedStores.length
            ? t('checkout.partial', { stores: placedStores.join(', '), message })
            : message;
    } finally {
        loading.value = false;
    }
};

onMounted(cartStore.refresh);
</script>
