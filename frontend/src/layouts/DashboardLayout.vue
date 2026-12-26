<template>
  <div class="min-h-dvh bg-desk" @keydown.esc="closeMenu">
    <header class="sticky top-0 z-40 flex h-14 items-center gap-2 border-b border-sky-line bg-white px-2 sm:px-4">
      <button ref="menuButton" type="button" :aria-label="t('nav.openMenu')" :aria-expanded="menuOpen"
        class="flex size-11 items-center justify-center rounded-lg text-ink/80 hover:bg-ink/5 hover:text-ink lg:hidden"
        @click="openMenu">
        <i class="fa-solid fa-bars" aria-hidden="true"></i>
      </button>
      <RouterLink :to="{ name: ROUTE_NAMES.DASHBOARD }" class="rounded-md text-brand">
        <AppLogo />
      </RouterLink>
      <div class="ml-auto">
        <AccountMenu />
      </div>
    </header>

    <div class="flex">
      <div v-if="menuOpen" class="fixed inset-0 z-40 bg-ink/50 lg:hidden" @click="closeMenu"></div>

      <!-- A drawer on small screens, a column on large ones -->
      <aside ref="sidebar" class="flex w-64 shrink-0 flex-col border-r border-line bg-white" :class="[
        menuOpen ? 'max-lg:fixed max-lg:inset-y-0 max-lg:left-0 max-lg:z-50' : 'max-lg:hidden',
        'lg:sticky lg:top-14 lg:h-[calc(100dvh-3.5rem)]',
        collapsed ? 'lg:w-16' : 'lg:w-56',
      ]">
        <div class="flex h-14 shrink-0 items-center justify-between border-b border-line pr-2 pl-4 text-brand lg:hidden">
          <AppLogo />
          <button type="button" :aria-label="t('nav.closeMenu')"
            class="flex size-11 items-center justify-center rounded-lg text-muted hover:bg-ink/5" @click="closeMenu">
            <i class="fa-solid fa-xmark text-lg" aria-hidden="true"></i>
          </button>
        </div>

        <nav class="flex-1 space-y-0.5 overflow-y-auto overscroll-contain p-2" :aria-label="t('nav.menu')"
          @click="menuOpen = false">
          <template v-if="storeName">
            <RouterLink v-if="isOwner" :to="{ name: ROUTE_NAMES.OWNER_STORES }" :title="t('nav.stores')"
              class="flex h-10 items-center gap-3 rounded-lg px-3.5 text-sm text-muted hover:bg-ink/5 hover:text-ink">
              <i class="fa-solid fa-arrow-left w-5 shrink-0 text-center" aria-hidden="true"></i>
              <span :class="labelClass">{{ t('nav.stores') }}</span>
            </RouterLink>
            <p class="truncate px-3.5 pt-2 pb-1.5 font-bold" :class="labelClass" :title="storeName">{{ storeName }}</p>
          </template>

          <RouterLink v-for="item in navItems" :key="item.label" :to="{ name: item.name, params: item.params }"
            :title="t(item.label)" :aria-current="isActive(item) ? 'page' : undefined"
            class="flex h-11 items-center gap-3 rounded-lg px-3.5 text-sm transition-colors lg:h-10"
            :class="isActive(item) ? 'bg-brand-soft font-semibold text-brand' : 'text-ink/80 hover:bg-ink/5 hover:text-ink'">
            <i class="fa-solid w-5 shrink-0 text-center" :class="item.icon" aria-hidden="true"></i>
            <span class="truncate" :class="labelClass">{{ t(item.label) }}</span>
          </RouterLink>
        </nav>

        <button type="button" :aria-expanded="!collapsed" :title="t(collapsed ? 'nav.expand' : 'nav.collapse')"
          class="hidden h-12 shrink-0 items-center gap-3 border-t border-line px-5.5 text-sm text-muted hover:text-ink lg:flex"
          @click="toggleCollapsed">
          <i class="fa-solid w-5 shrink-0 text-center" :class="collapsed ? 'fa-angles-right' : 'fa-angles-left'"
            aria-hidden="true"></i>
          <span :class="labelClass">{{ t('nav.collapse') }}</span>
        </button>
      </aside>

      <main class="min-w-0 flex-1 p-4 md:p-6">
        <slot></slot>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue';
import { useRoute } from 'vue-router';
import { storeToRefs } from 'pinia';
import AppLogo from '../components/common/AppLogo.vue';
import AccountMenu from '../components/layout/AccountMenu.vue';
import { t } from '../i18n';
import { useAuthStore } from '../stores/auth';
import { useStoreStore } from '../stores/storeStore';
import { ROUTE_NAMES, ROLES } from '../utils/constants';

const { OWNER, ADMIN, MANAGER, STAFF, SUPER_ADMIN } = ROLES;

// Daily work first. The route name is STORE_<key> for the owner and EMPLOYEE_STORE_<key> for employees.
const STORE_MENU = [
  { key: 'DASHBOARD', label: 'nav.dashboard', icon: 'fa-chart-simple', roles: [OWNER, ADMIN, MANAGER, STAFF] },
  { key: 'ORDERS', label: 'nav.orders', icon: 'fa-receipt', roles: [OWNER, ADMIN, MANAGER, STAFF] },
  { key: 'PRODUCTS', label: 'nav.products', icon: 'fa-box', roles: [OWNER, ADMIN, MANAGER, STAFF] },
  { key: 'CATEGORIES', label: 'nav.categories', icon: 'fa-folder', roles: [OWNER, ADMIN, MANAGER] },
  { key: 'PURCHASE_ORDER', label: 'nav.purchaseOrders', icon: 'fa-file-invoice', roles: [OWNER, ADMIN, MANAGER, STAFF] },
  { key: 'SUPPLIER', label: 'nav.suppliers', icon: 'fa-truck-field', roles: [OWNER, ADMIN, MANAGER] },
  { key: 'EMPLOYEES', label: 'nav.employees', icon: 'fa-users', roles: [OWNER, ADMIN, MANAGER] },
  { key: 'SETTINGS', label: 'nav.settings', icon: 'fa-gear', roles: [OWNER] },
];
const MY_STORES_PAGES = [ROUTE_NAMES.DASHBOARD_OWNER, ROUTE_NAMES.OWNER_STORES];
const SIDEBAR_KEY = 'sidebar-collapsed';

const route = useRoute();
const authStore = useAuthStore();
const storeStore = useStoreStore();
const { userRole, assignedStore, ownerStores } = storeToRefs(authStore);
const { activeStore } = storeToRefs(storeStore);

const isOwner = computed(() => userRole.value === OWNER);
const currentStore = computed(() => {
  if (userRole.value === SUPER_ADMIN) return null;
  return isOwner.value ? activeStore.value : assignedStore.value;
});
const storeName = computed(() => currentStore.value?.name);

const navItems = computed(() => {
  const storeId = currentStore.value?.id;
  const profile = { label: 'nav.profile', icon: 'fa-user', name: ROUTE_NAMES.PROFILE };
  const storeItems = storeId
    ? STORE_MENU.filter((item) => item.roles.includes(userRole.value)).map((item) => ({
      ...item,
      name: ROUTE_NAMES[`${isOwner.value ? '' : 'EMPLOYEE_'}STORE_${item.key}`],
      params: { storeId },
    }))
    : [];

  if (isOwner.value) {
    return storeId ? storeItems : [{ label: 'nav.stores', icon: 'fa-store', name: ROUTE_NAMES.OWNER_STORES }, profile];
  }
  if (userRole.value === SUPER_ADMIN) {
    return [{ label: 'nav.allStores', icon: 'fa-store', name: ROUTE_NAMES.DASHBOARD_ADMIN }, profile];
  }
  return [...storeItems, profile];
});

const isActive = (item) => route.name === item.name
  || (item.name === ROUTE_NAMES.OWNER_STORES && MY_STORES_PAGES.includes(route.name));

// Every page has its own copy of this layout, so the choice is kept in the browser
const readCollapsed = () => {
  try {
    return localStorage.getItem(SIDEBAR_KEY) === 'true';
  } catch {
    return false;
  }
};
const collapsed = ref(readCollapsed());
// The drawer on small screens always shows the text
const labelClass = computed(() => (collapsed.value ? 'lg:sr-only' : ''));

const toggleCollapsed = () => {
  collapsed.value = !collapsed.value;
  try {
    localStorage.setItem(SIDEBAR_KEY, collapsed.value);
  } catch {
    // Storage is blocked: the choice lasts until the next page
  }
};

const menuOpen = ref(false);
const menuButton = ref(null);
const sidebar = ref(null);

const openMenu = async () => {
  menuOpen.value = true;
  await nextTick();
  sidebar.value.querySelector('button').focus();
};
const closeMenu = () => {
  if (!menuOpen.value) return;
  menuOpen.value = false;
  menuButton.value.focus();
};
// Keyboard focus that leaves the open drawer closes it
const closeOnFocusOutside = (event) => {
  if (menuOpen.value && !sidebar.value?.contains(event.target)) menuOpen.value = false;
};

onMounted(() => {
  document.addEventListener('focusin', closeOnFocusOutside);

  if (isOwner.value) {
    if (MY_STORES_PAGES.includes(route.name)) {
      storeStore.setActiveStore(null);
      return;
    }
    // After a refresh, take the store from the URL
    const ownStore = ownerStores.value?.find((store) => store.id === route.params.storeId);
    if (ownStore && activeStore.value?.id !== ownStore.id) storeStore.setActiveStore(ownStore);
  } else if (userRole.value !== SUPER_ADMIN && assignedStore.value) {
    storeStore.setActiveStore(assignedStore.value);
  }
});
onUnmounted(() => document.removeEventListener('focusin', closeOnFocusOutside));
</script>
