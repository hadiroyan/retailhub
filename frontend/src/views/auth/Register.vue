<template>
    <AuthLayout>
        <h1 class="text-3xl leading-tight font-extrabold tracking-tight">{{ t('auth.registerTitle') }}</h1>
        <p class="mt-1 mb-4 text-sm text-muted">{{ t(ACCOUNT_TYPES[accountType].intro) }}</p>

        <form ref="form" class="space-y-3" novalidate @submit.prevent="handleRegister">
            <fieldset>
                <legend class="sr-only">{{ t('auth.registerAs') }}</legend>
                <div class="grid grid-cols-2 gap-2">
                    <label v-for="(option, key) in ACCOUNT_TYPES" :key="key"
                        class="flex h-12 cursor-pointer items-center gap-2.5 rounded-lg border border-field bg-surface px-3 text-sm font-semibold transition-colors hover:border-brand has-checked:border-brand has-checked:bg-brand-soft has-checked:text-brand">
                        <i class="fa-solid text-base max-[26rem]:hidden!" :class="option.icon" aria-hidden="true"></i>
                        {{ t(option.label) }}
                        <input v-model="accountType" type="radio" name="account-type" :value="key"
                            class="ml-auto size-4 shrink-0 appearance-none rounded-full border border-field checked:border-5 checked:border-brand" />
                    </label>
                </div>
            </fieldset>

            <Input v-model="fullName" :label="t('auth.fullName')" autocomplete="name" :error="errors.fullName"
                required />
            <Input v-model="email" type="email" :label="t('auth.email')" :placeholder="t('auth.emailExample')"
                autocomplete="username" :error="errors.email" required />
            <div class="grid gap-3 sm:grid-cols-2">
                <Input v-model="password" type="password" :label="t('auth.password')"
                    :placeholder="t('auth.passwordHint')" autocomplete="new-password" :error="errors.password"
                    required />
                <Input v-model="confirmPassword" type="password" :label="t('auth.confirmPassword')"
                    autocomplete="new-password" :error="errors.confirmPassword" required />
            </div>

            <p v-if="error" role="alert" class="rounded-lg bg-danger/10 px-3 py-2 text-sm text-danger">
                {{ tServer(error) }}
            </p>

            <Button type="submit" size="lg" full-width :loading="loading">
                {{ t(ACCOUNT_TYPES[accountType].submit) }}
            </Button>
        </form>

        <p class="mt-3 text-sm text-muted">
            {{ t('auth.hasAccount') }}
            <RouterLink :to="{ name: ROUTE_NAMES.LOGIN, query: route.query }"
                class="font-semibold text-brand underline underline-offset-2">{{ t('auth.login') }}</RouterLink>
        </p>
    </AuthLayout>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, ref } from 'vue';
import { storeToRefs } from 'pinia';
import { useRoute, useRouter } from 'vue-router';
import { t, tServer } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { ROUTE_NAMES } from '../../utils/constants';
import { isValidEmail } from '../../utils/helper';
import AuthLayout from '../../layouts/AuthLayout.vue';
import Button from '../../components/common/BaseButton.vue';
import Input from '../../components/common/BaseInput.vue';

const route = useRoute();
const router = useRouter();
const authStore = useAuthStore();
const { error, loading } = storeToRefs(authStore);

const ACCOUNT_TYPES = {
    customer: {
        label: 'auth.customer',
        icon: 'fa-bag-shopping',
        intro: 'auth.customerIntro',
        submit: 'auth.registerCustomer',
        register: authStore.registerCustomer,
    },
    owner: {
        label: 'auth.owner',
        icon: 'fa-store',
        intro: 'auth.ownerIntro',
        submit: 'auth.registerOwner',
        register: authStore.registerOwner,
    },
};

const form = ref(null);
const accountType = ref(route.query.as === 'owner' ? 'owner' : 'customer');
const fullName = ref('');
const email = ref('');
const password = ref('');
const confirmPassword = ref('');
const submitted = ref(false);

const fullNameError = () => {
    const { length } = fullName.value.trim();
    if (!length) return t('auth.fullNameRequired');
    return length < 2 || length > 255 ? t('auth.fullNameLength') : '';
};

const emailError = () => {
    if (!email.value) return t('auth.emailRequired');
    return isValidEmail(email.value) ? '' : t('auth.emailInvalid');
};

const passwordError = () => {
    const { length } = password.value;
    if (!length) return t('auth.passwordRequired');
    return length < 8 || length > 72 ? t('auth.passwordLength') : '';
};

const confirmPasswordError = () => {
    if (!confirmPassword.value) return t('auth.confirmRequired');
    return confirmPassword.value === password.value ? '' : t('auth.confirmMismatch');
};

// Shown after the first submit, then updated while typing
const errors = computed(() => (submitted.value ? {
    fullName: fullNameError(),
    email: emailError(),
    password: passwordError(),
    confirmPassword: confirmPasswordError(),
} : {}));

const handleRegister = async () => {
    authStore.clearError();
    submitted.value = true;

    if (Object.values(errors.value).some(Boolean)) {
        await nextTick();
        form.value.querySelector('[aria-invalid="true"]')?.focus();
        return;
    }

    try {
        await ACCOUNT_TYPES[accountType.value].register({
            fullName: fullName.value.trim(),
            email: email.value,
            password: password.value,
        });
        router.push({ name: ROUTE_NAMES.VERIFY_EMAIL, query: route.query });
    } catch (err) {
        console.error('Registration failed:', err);
    }
};

// The error is shared with the login page
onBeforeUnmount(() => authStore.clearError());
</script>
