<template>
    <form class="space-y-3" novalidate @submit.prevent="handleVerify">
        <template v-if="showForm">
            <p class="text-sm text-muted">{{ t('verify.sentTo', { email }) }}</p>
            <Input :model-value="otp" :label="t('verify.code')" :placeholder="t('verify.codeHint')"
                inputmode="numeric" autocomplete="one-time-code" @input="handleInput" />
            <div class="flex flex-wrap gap-2">
                <Button type="submit" :loading="verifying" :disabled="sending || otp.length !== 6">
                    {{ t('verify.submit') }}
                </Button>
                <Button variant="ghost" :loading="sending" :disabled="verifying" @click="handleSend">
                    {{ t('verify.resend') }}
                </Button>
            </div>
        </template>
        <Button v-else size="sm" :loading="sending" @click="handleSend">{{ t('verify.send') }}</Button>

        <p v-if="errorMsg" role="alert" class="text-sm text-danger">{{ tServer(errorMsg) }}</p>
        <p v-if="successKey" role="status" class="text-sm text-success">{{ t(successKey) }}</p>
    </form>
</template>

<script setup>
import { ref } from 'vue';
import { t, tServer } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import Button from '../common/BaseButton.vue';
import Input from '../common/BaseInput.vue';

const props = defineProps({
    email: { type: String, required: true },
    autoSent: { type: Boolean, default: false },
});
const emit = defineEmits(['verified']);

const authStore = useAuthStore();

const showForm = ref(props.autoSent);
const otp = ref('');
const sending = ref(false);
const verifying = ref(false);
const errorMsg = ref(null);
const successKey = ref(null);

// Also accepts a pasted code with spaces, such as "123 456"
const handleInput = (event) => {
    otp.value = event.target.value.replace(/\D/g, '').slice(0, 6);
    event.target.value = otp.value;
};

const handleSend = async () => {
    errorMsg.value = null;
    successKey.value = null;
    sending.value = true;
    try {
        await authStore.resendOtp();
        showForm.value = true;
        otp.value = '';
        successKey.value = 'verify.sent';
    } catch (err) {
        errorMsg.value = err.response?.data?.message || 'Failed to send OTP';
    } finally {
        sending.value = false;
    }
};

const handleVerify = async () => {
    errorMsg.value = null;
    successKey.value = null;
    verifying.value = true;
    try {
        await authStore.verifyEmail(otp.value);
        successKey.value = 'verify.done';
        otp.value = '';
        emit('verified');
    } catch (err) {
        errorMsg.value = err.response?.data?.message || 'Failed to verify email';
    } finally {
        verifying.value = false;
    }
};
</script>
