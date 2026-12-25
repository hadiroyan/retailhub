<template>
    <AuthLayout>
        <h1 class="mb-2 text-3xl leading-tight font-extrabold tracking-tight">{{ t(`error.${kind}`) }}</h1>
        <p class="mb-5 text-sm text-muted">{{ t(`error.${kind}Text`) }}</p>

        <div class="flex flex-wrap gap-2">
            <Button v-if="kind === 'server'" @click="reload">{{ t('error.retry') }}</Button>
            <Button v-else @click="router.push({ name: home })">
                {{ t(home === ROUTE_NAMES.HOME ? 'error.toHome' : 'error.toDashboard') }}
            </Button>
            <Button v-if="canGoBack && kind !== 'server'" variant="outline" @click="router.back()">
                {{ t('error.back') }}
            </Button>
        </div>

        <button v-if="type === 'forbidden' && isAuthenticated" type="button"
            class="mt-4 text-sm font-semibold text-brand underline underline-offset-2" @click="authStore.logout()">
            {{ t('error.otherAccount') }}
        </button>
    </AuthLayout>
</template>

<script setup>
import { computed } from 'vue';
import { storeToRefs } from 'pinia';
import { useRouter } from 'vue-router';
import Button from '../components/common/BaseButton.vue';
import { t } from '../i18n';
import AuthLayout from '../layouts/AuthLayout.vue';
import { useAuthStore } from '../stores/auth';
import { ROLES, ROUTE_NAMES } from '../utils/constants';

const props = defineProps({
    type: { type: String, required: true, validator: (value) => ['notFound', 'forbidden', 'server'].includes(value) },
});

const router = useRouter();
const authStore = useAuthStore();
const { isAuthenticated, userRole, assignedStore } = storeToRefs(authStore);

// An employee without a store has no dashboard: that link would only come back here
const noStore = computed(() => [ROLES.ADMIN, ROLES.MANAGER, ROLES.STAFF].includes(userRole.value) && !assignedStore.value);
const kind = computed(() => (props.type === 'forbidden' && noStore.value ? 'noStore' : props.type));
const home = computed(() => (userRole.value && !noStore.value ? ROUTE_NAMES.DASHBOARD : ROUTE_NAMES.HOME));

// Empty when the page was opened from a link or a new tab
const canGoBack = !!window.history.state?.back;

const reload = () => window.location.reload();
</script>
