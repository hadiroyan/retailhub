<template>
    <div class="flex min-h-dvh flex-col bg-paper">
        <header class="sticky top-0 z-40 border-b border-sky-line bg-white">
            <div class="mx-auto flex h-14 max-w-7xl items-center gap-1 px-3 sm:h-16 sm:gap-3 sm:px-6 lg:px-8">
                <RouterLink :to="{ name: ROUTE_NAMES.HOME }" class="rounded-md text-brand max-sm:mr-auto sm:mr-4">
                    <AppLogo />
                </RouterLink>

                <RouterLink :to="{ name: ROUTE_NAMES.EXPLORE }" :aria-label="t('nav.explore')" :class="linkClass"
                    class="hover:text-brand"
                    active-class="text-brand! font-semibold">
                    <i class="fa-solid fa-magnifying-glass text-lg sm:hidden!" aria-hidden="true"></i>
                    <span class="hidden sm:inline">{{ t('nav.explore') }}</span>
                </RouterLink>
                <RouterLink v-if="userRole === ROLES.CUSTOMER" :to="{ name: ROUTE_NAMES.ORDER_HISTORY }"
                    :class="linkClass" class="hover:text-brand max-md:hidden" active-class="text-brand! font-semibold">
                    {{ t('nav.myOrders') }}
                </RouterLink>

                <div class="ml-auto max-sm:hidden"></div>

                <!-- The other roles cannot order -->
                <RouterLink v-if="!isAuthenticated || userRole === ROLES.CUSTOMER" :to="{ name: ROUTE_NAMES.CART }"
                    :aria-label="t('nav.cartCount', { count: totalItems })" :class="linkClass"
                    class="relative" active-class="text-brand!">
                    <i class="fa-solid fa-cart-shopping text-lg" aria-hidden="true"></i>
                    <span v-if="totalItems > 0"
                        class="absolute top-0.5 right-0 flex h-5 min-w-5 items-center justify-center rounded-full bg-brand px-1 text-xs font-semibold text-on-brand">
                        {{ totalItems > 99 ? '99+' : totalItems }}
                    </span>
                </RouterLink>

                <AccountMenu v-if="isAuthenticated" />
                <template v-else>
                    <RouterLink :to="{ name: ROUTE_NAMES.LOGIN }"
                        class="flex h-10 items-center rounded-lg px-3 text-sm font-semibold text-brand hover:bg-ink/5">
                        {{ t('nav.login') }}
                    </RouterLink>
                    <RouterLink :to="{ name: ROUTE_NAMES.REGISTER }"
                        class="flex h-10 items-center rounded-lg bg-brand px-4 text-sm font-semibold text-on-brand hover:bg-brand-dark max-sm:hidden">
                        {{ t('nav.register') }}
                    </RouterLink>
                </template>
            </div>
        </header>

        <main class="flex-1">
            <slot></slot>
        </main>

        <AppFooter :street="street" />
    </div>
</template>

<script setup>
import { storeToRefs } from 'pinia';
import AppLogo from '../components/common/AppLogo.vue';
import AccountMenu from '../components/layout/AccountMenu.vue';
import AppFooter from '../components/layout/AppFooter.vue';
import { t } from '../i18n';
import { useAuthStore } from '../stores/auth';
import { useCartStore } from '../stores/cartStore';
import { ROLES, ROUTE_NAMES } from '../utils/constants';

defineProps({
    // The buildings of the login page behind the footer
    street: { type: Boolean, default: false },
});

const { isAuthenticated, userRole } = storeToRefs(useAuthStore());
const { totalItems } = storeToRefs(useCartStore());

const linkClass = 'flex h-11 min-w-11 items-center justify-center rounded-lg px-2 text-sm font-medium text-ink/80';
</script>
