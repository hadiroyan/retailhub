<template>
    <!-- The other roles cannot order -->
    <div v-if="!isAuthenticated || userRole === ROLES.CUSTOMER">
        <BaseButton v-if="product.stockQuantity <= 0" variant="secondary" :size="large ? 'lg' : 'md'" full-width disabled>
            {{ t('stock.out') }}
        </BaseButton>

        <!-- The router returns the guest to this page after the login -->
        <BaseButton v-else-if="!isAuthenticated" :variant="large ? 'primary' : 'outline'" :size="large ? 'lg' : 'md'"
            full-width @click="router.push({ name: ROUTE_NAMES.LOGIN })">
            {{ t('cart.login') }}
        </BaseButton>

        <BaseButton v-else-if="!quantity" :variant="large ? 'primary' : 'outline'" :size="large ? 'lg' : 'md'" full-width
            @click="cartStore.addItem(product, store)">
            <i class="fa-solid fa-cart-plus" aria-hidden="true"></i>{{ t(large ? 'cart.addLong' : 'cart.add') }}
        </BaseButton>

        <div v-else class="flex items-center justify-between rounded-lg border border-field" role="group"
            :aria-label="t('cart.quantityOf', { name: product.name })">
            <button type="button" class="icon-button" :title="t('cart.decrease')"
                @click="cartStore.updateQuantity(product.id, store.id, quantity - 1)">
                <i class="fa-solid" :class="quantity === 1 ? 'fa-trash' : 'fa-minus'" aria-hidden="true"></i>
            </button>
            <span class="font-semibold" aria-live="polite">{{ quantity }}</span>
            <button type="button" class="icon-button" :title="t('cart.increase')"
                :disabled="quantity >= product.stockQuantity" @click="cartStore.addItem(product, store)">
                <i class="fa-solid fa-plus" aria-hidden="true"></i>
            </button>
        </div>
    </div>
</template>

<script setup>
import { computed } from 'vue';
import { useRouter } from 'vue-router';
import { storeToRefs } from 'pinia';
import BaseButton from '../common/BaseButton.vue';
import { t } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { useCartStore } from '../../stores/cartStore';
import { ROLES, ROUTE_NAMES } from '../../utils/constants';

const props = defineProps({
    product: { type: Object, required: true },
    store: { type: Object, required: true },
    large: { type: Boolean, default: false },
});

const router = useRouter();
const cartStore = useCartStore();
const { isAuthenticated, userRole } = storeToRefs(useAuthStore());

const quantity = computed(() => cartStore.getQuantity(props.product.id, props.store.id));
</script>
