<template>
    <footer class="mt-auto bg-sky text-sm" :class="street ? 'relative isolate text-ink/80' : 'border-t border-sky-line text-muted'">
        <!-- The buildings are taller than the footer, the section above it leaves room for them -->
        <StreetScene v-if="street" />
        <div
            class="mx-auto flex max-w-7xl flex-col gap-4 px-4 py-6 sm:px-6 md:flex-row md:items-center md:justify-between lg:px-8">
            <div>
                <AppLogo class="mb-1 text-brand" />
                <p>{{ t('footer.tagline') }}</p>
            </div>

            <div class="flex flex-wrap items-center gap-x-6 gap-y-3">
                <RouterLink v-for="link in links" :key="link.name" :to="{ name: link.name }"
                    class="py-1 hover:text-ink hover:underline">
                    {{ t(link.label) }}
                </RouterLink>
                <LanguageSwitcher />
            </div>
        </div>
    </footer>
</template>

<script setup>
import { computed } from 'vue';
import { storeToRefs } from 'pinia';
import AppLogo from '../common/AppLogo.vue';
import LanguageSwitcher from '../common/LanguageSwitcher.vue';
import StreetScene from './StreetScene.vue';
import { t } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { ROUTE_NAMES } from '../../utils/constants';

defineProps({ street: { type: Boolean, default: false } });

const { isAuthenticated } = storeToRefs(useAuthStore());

const links = computed(() => isAuthenticated.value
    ? [{ name: ROUTE_NAMES.EXPLORE, label: 'nav.explore' }]
    : [{ name: ROUTE_NAMES.LOGIN, label: 'nav.login' }, { name: ROUTE_NAMES.REGISTER, label: 'nav.register' }]);
</script>
