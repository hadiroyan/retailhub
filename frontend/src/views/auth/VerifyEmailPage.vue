<template>
    <AuthLayout>
        <h1 class="mb-3 text-3xl leading-tight font-extrabold tracking-tight">{{ t('verify.title') }}</h1>

        <EmailOtpVerificationForm :email="userEmail" auto-sent @verified="handleVerified" />

        <p class="mt-4 text-sm">
            <RouterLink :to="nextPage" class="font-semibold text-brand underline underline-offset-2">
                {{ t('verify.later') }}
            </RouterLink>
        </p>
    </AuthLayout>
</template>

<script setup>
import { storeToRefs } from 'pinia';
import { useRoute, useRouter } from 'vue-router';
import { t } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { afterLogin } from '../../utils/afterLogin';
import AuthLayout from '../../layouts/AuthLayout.vue';
import EmailOtpVerificationForm from '../../components/forms/EmailOtpVerificationForm.vue';

const route = useRoute();
const router = useRouter();
const { user, userEmail, userRole } = storeToRefs(useAuthStore());

const nextPage = afterLogin(router, route, userRole.value);

// Nothing to verify, for example when this page is opened again from the history
if (user.value?.emailVerified) router.replace(nextPage);

const handleVerified = () => {
    setTimeout(() => router.push(nextPage), 1200);
};
</script>
