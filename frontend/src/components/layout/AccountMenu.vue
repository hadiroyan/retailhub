<template>
    <div ref="root" class="relative" @keydown.esc="close">
        <button ref="trigger" type="button" :aria-expanded="open" :aria-label="t('nav.account', { name: userName })"
            class="flex h-11 items-center gap-2.5 rounded-lg px-1.5 text-left transition-colors hover:bg-ink/5"
            @click="open = !open">
            <span
                class="flex size-8 shrink-0 items-center justify-center rounded-full bg-brand text-sm font-semibold text-on-brand"
                aria-hidden="true">{{ userName.charAt(0).toUpperCase() }}</span>
            <span class="hidden max-w-40 truncate text-sm font-medium md:block">{{ userName }}</span>
            <i class="fa-solid fa-chevron-down text-xs text-ink/80 max-md:hidden!" aria-hidden="true"></i>
        </button>

        <div v-if="open"
            class="absolute right-0 z-50 mt-1 w-60 rounded-lg border border-sky-line bg-haze p-1.5 text-sm shadow-lg">
            <div class="border-b border-sky-line px-3 pt-1.5 pb-2.5">
                <p class="truncate font-semibold">{{ userName }}</p>
                <p class="text-muted">{{ t(`role.${userRole}`) }}</p>
            </div>
            <nav class="py-1.5" @click="open = false">
                <RouterLink v-for="link in links" :key="link.name" :to="{ name: link.name }"
                    class="flex h-11 items-center gap-3 rounded-md px-3 hover:bg-ink/5">
                    <i class="fa-solid w-4 text-center text-muted" :class="link.icon" aria-hidden="true"></i>
                    {{ t(link.label) }}
                </RouterLink>
            </nav>
            <div class="flex items-center justify-between border-y border-sky-line px-3 py-2">
                {{ t('language.label') }}
                <LanguageSwitcher />
            </div>
            <button type="button"
                class="mt-1.5 flex h-11 w-full items-center gap-3 rounded-md px-3 text-danger hover:bg-danger/10"
                @click="authStore.logout()">
                <i class="fa-solid fa-arrow-right-from-bracket w-4 text-center" aria-hidden="true"></i>
                {{ t('nav.logout') }}
            </button>
        </div>
    </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue';
import { storeToRefs } from 'pinia';
import LanguageSwitcher from '../common/LanguageSwitcher.vue';
import { t } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { ROLES, ROUTE_NAMES } from '../../utils/constants';

const authStore = useAuthStore();
const { userName, userRole } = storeToRefs(authStore);

const root = ref(null);
const trigger = ref(null);
const open = ref(false);

const links = computed(() => [
    userRole.value === ROLES.CUSTOMER
        ? { name: ROUTE_NAMES.ORDER_HISTORY, label: 'nav.myOrders', icon: 'fa-receipt' }
        : { name: ROUTE_NAMES.DASHBOARD, label: 'nav.dashboard', icon: 'fa-chart-simple' },
    { name: ROUTE_NAMES.PROFILE, label: 'nav.profile', icon: 'fa-user' },
]);

const close = () => {
    open.value = false;
    trigger.value.focus();
};

const closeOutside = (event) => {
    if (!root.value?.contains(event.target)) open.value = false;
};

onMounted(() => document.addEventListener('click', closeOutside));
onUnmounted(() => document.removeEventListener('click', closeOutside));
</script>
