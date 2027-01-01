<template>
    <AuthLayout>
        <h1 class="mb-6 text-3xl leading-tight font-extrabold tracking-tight">
            {{ t('auth.loginGreeting') }}<br />{{ t('auth.loginTitle') }}
        </h1>

        <form ref="form" class="space-y-4" novalidate @submit.prevent="handleLogin">
            <Input v-model="email" type="email" :label="t('auth.email')" :placeholder="t('auth.emailExample')"
                autocomplete="username" :error="errors.email" required />
            <Input v-model="password" type="password" :label="t('auth.password')" autocomplete="current-password"
                :error="errors.password" required />

            <p v-if="route.query.expired && !error" role="status" class="rounded-lg bg-brand-soft px-3 py-2 text-sm">
                {{ t('auth.expired') }}
            </p>
            <p v-if="error" role="alert" class="rounded-lg bg-danger/10 px-3 py-2 text-sm text-danger">
                {{ tServer(error) }}
            </p>

            <Button type="submit" size="lg" full-width :loading="loading">{{ t('auth.login') }}</Button>
        </form>

        <p class="mt-4 text-sm text-muted">
            {{ t('auth.noAccount') }}
            <RouterLink :to="{ name: ROUTE_NAMES.REGISTER, query: route.query }"
                class="font-semibold text-brand underline underline-offset-2">{{ t('auth.toRegister') }}</RouterLink>
        </p>
        <button type="button" class="mt-2 text-sm font-semibold text-brand underline underline-offset-2"
            @click="showDemo = true">{{ t('demo.open') }}</button>

        <DemoAccountsModal v-model="showDemo" @choose="fillDemo" />
    </AuthLayout>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { useRoute, useRouter } from 'vue-router';
import { t, tServer } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { afterLogin } from '../../utils/afterLogin';
import { ROUTE_NAMES } from '../../utils/constants';
import { isValidEmail } from '../../utils/helper';
import AuthLayout from '../../layouts/AuthLayout.vue';
import Button from '../../components/common/BaseButton.vue';
import Input from '../../components/common/BaseInput.vue';
import DemoAccountsModal from '../../components/modals/DemoAccountsModal.vue';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();
const { error, loading } = storeToRefs(authStore);

const form = ref(null);
const email = ref('');
const password = ref('');
const submitted = ref(false);
const showDemo = ref(true);

const fillDemo = (account) => {
    authStore.clearError();
    email.value = account.email;
    password.value = account.password;
    showDemo.value = false;
};

const emailError = () => {
    if (!email.value) return t('auth.emailRequired');
    return isValidEmail(email.value) ? '' : t('auth.emailInvalid');
};

const passwordError = () => {
    if (!password.value) return t('auth.passwordRequired');
    return password.value.length < 8 ? t('auth.passwordShort') : '';
};

// Shown after the first submit, then updated while typing
const errors = computed(() => (submitted.value ? { email: emailError(), password: passwordError() } : {}));

const handleLogin = async () => {
    authStore.clearError();
    submitted.value = true;

    if (errors.value.email || errors.value.password) {
        await nextTick();
        form.value.querySelector('[aria-invalid="true"]')?.focus();
        return;
    }

    try {
        await authStore.login({ email: email.value, password: password.value });
        router.push(afterLogin(router, route, authStore.userRole));
    } catch (err) {
        console.error('Login failed:', err);
    }
};

// The error is shared with the register page
onBeforeUnmount(() => authStore.clearError());
</script>
