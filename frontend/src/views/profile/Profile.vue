<template>
    <component :is="isCustomer ? CustomerLayout : DashboardLayout">
        <div class="mx-auto max-w-5xl" :class="{ 'px-4 py-8 sm:px-6': isCustomer }">
            <h1 class="text-2xl font-bold">{{ t('nav.profile') }}</h1>
            <p class="mt-0.5 mb-6 text-sm text-muted">{{ t('profile.text') }}</p>

            <section v-if="user && !user.emailVerified" class="mb-6 rounded-xl border border-line bg-card p-4 sm:p-6">
                <h2 class="font-semibold">{{ t('profile.unverified') }}</h2>
                <p class="mt-1 mb-4 text-sm text-muted">{{ t('profile.unverifiedText') }}</p>
                <EmailOtpVerificationForm class="max-w-sm" :email="userEmail" />
            </section>

            <section v-if="isDemo" class="mb-6 rounded-xl border border-line bg-card p-4 sm:p-6">
                <h2 class="font-semibold">{{ t('demo.locked') }}</h2>
                <p class="mt-1 text-sm text-muted">{{ t('demo.lockedText') }}</p>
            </section>

            <div class="grid grid-cols-1 items-start gap-6 lg:grid-cols-[3fr_2fr]">
                <section class="min-w-0 rounded-xl border border-line bg-card p-4 sm:p-6">
                    <h2 class="font-semibold">{{ t('profile.account') }}</h2>
                    <dl class="my-4 space-y-2 border-b border-line/60 pb-4 text-sm [&>div]:flex [&>div]:justify-between [&>div]:gap-4 [&_dd]:text-right [&_dd]:font-medium [&_dd]:wrap-anywhere [&_dt]:shrink-0 [&_dt]:text-muted">
                        <div>
                            <dt>{{ t('common.email') }}</dt>
                            <dd>
                                {{ userEmail }}
                                <span v-if="user?.emailVerified" class="block text-xs text-success">
                                    <i class="fa-solid fa-circle-check mr-1" aria-hidden="true"></i>{{ t('profile.verified') }}
                                </span>
                            </dd>
                        </div>
                        <div v-if="userRole">
                            <dt>{{ t('profile.role') }}</dt>
                            <dd>{{ t(`role.${userRole}`) }}</dd>
                        </div>
                    </dl>

                    <form novalidate @input="profileSuccess = false" @submit.prevent="handleUpdateProfile">
                        <fieldset :disabled="isDemo" class="space-y-4">
                            <BaseInput v-model="profileForm.fullName" :label="t('auth.fullName')" required maxlength="100"
                                autocomplete="name" :placeholder="t('profile.nameHint')" :error="nameError" />
                            <BaseInput v-model="profileForm.phone" type="tel" maxlength="20" autocomplete="tel"
                                :label="t('common.phone')" placeholder="08123456789" />
                            <label class="block">
                                <span class="form-label">{{ t('common.address') }}</span>
                                <textarea v-model="profileForm.address" rows="3" class="form-field"
                                    autocomplete="street-address" :placeholder="t('profile.addressHint')"></textarea>
                            </label>
                            <p v-if="profileError" role="alert" class="text-sm text-danger">{{ profileError }}</p>
                            <div class="flex flex-wrap items-center gap-3">
                                <BaseButton type="submit" :loading="profileLoading">{{ t('common.saveChanges') }}</BaseButton>
                                <p v-if="profileSuccess" role="status" class="text-sm text-success">
                                    <i class="fa-solid fa-circle-check mr-1" aria-hidden="true"></i>{{ t('profile.saved') }}
                                </p>
                            </div>
                        </fieldset>
                    </form>
                </section>

                <section v-if="!isDemo" class="min-w-0 rounded-xl border border-line bg-card p-4 sm:p-6">
                    <h2 class="mb-4 font-semibold">{{ t('profile.password') }}</h2>
                    <form novalidate class="space-y-4" @submit.prevent="openConfirmModal">
                        <BaseInput v-model="passwordForm.currentPassword" type="password" autocomplete="current-password"
                            :label="t('profile.current')" :placeholder="t('profile.currentHint')"
                            :error="passwordErrors.current" />
                        <BaseInput v-model="passwordForm.newPassword" type="password" autocomplete="new-password"
                            :label="t('profile.new')" :placeholder="t('employee.passwordHint')"
                            :error="passwordErrors.new" />
                        <BaseInput v-model="passwordForm.confirmPassword" type="password" autocomplete="new-password"
                            :label="t('profile.repeat')" :placeholder="t('profile.repeatHint')"
                            :error="passwordErrors.confirm" />
                        <p v-if="passwordError" role="alert" class="text-sm text-danger">{{ passwordError }}</p>
                        <BaseButton type="submit" variant="outline">{{ t('profile.change') }}</BaseButton>
                    </form>
                </section>
            </div>

            <section v-if="canDelete" class="mt-6 rounded-xl border border-line bg-card p-4 sm:p-6">
                <h2 class="font-semibold">{{ t('deleteAccount.title') }}</h2>
                <p class="mt-1 text-sm text-muted">{{ t('deleteAccount.text') }}</p>
                <p class="mt-1 mb-4 text-sm text-muted">
                    {{ t(userRole === ROLES.OWNER ? 'deleteAccount.rulesOwner' : 'deleteAccount.rules') }}
                </p>
                <BaseButton variant="danger" @click="openDeleteModal">{{ t('deleteAccount.title') }}</BaseButton>
            </section>
        </div>

        <BaseModal v-model="showConfirmModal" size="sm" :title="t('password.confirmTitle')"
            :submit-label="t('password.confirm')" :loading="passwordLoading" @submit="handleChangePassword">
            <p class="text-muted">{{ t('password.confirmText') }}</p>
        </BaseModal>

        <BaseModal v-model="showDeleteModal" size="sm" :title="t('deleteAccount.confirmTitle')" submit-variant="danger"
            :submit-label="t('deleteAccount.confirm')" :loading="deleteLoading" :error="deleteError"
            @submit="handleDeleteAccount">
            <p class="mb-4 text-muted">{{ t('deleteAccount.confirmText') }}</p>
            <BaseInput v-model="deletePassword" type="password" autocomplete="current-password"
                :label="t('auth.password')" />
        </BaseModal>

        <!-- The session has ended, so every way to close these leads to the login page -->
        <BaseModal :model-value="showDeletedModal" size="sm" :title="t('deleteAccount.doneTitle')"
            @update:model-value="handleDeletedConfirm">
            <p class="text-muted">{{ t('deleteAccount.doneText') }}</p>
        </BaseModal>
        <BaseModal :model-value="showSuccessModal" size="sm" :title="t('password.doneTitle')"
            :cancel-label="t('password.done')" @update:model-value="handleSuccessConfirm">
            <p class="text-muted">{{ t('password.doneText') }}</p>
        </BaseModal>
    </component>
</template>

<script setup>
import { computed, ref } from 'vue';
import { storeToRefs } from 'pinia';
import DashboardLayout from '../../layouts/DashboardLayout.vue';
import CustomerLayout from '../../layouts/CustomerLayout.vue';
import BaseButton from '../../components/common/BaseButton.vue';
import BaseInput from '../../components/common/BaseInput.vue';
import BaseModal from '../../components/common/BaseModal.vue';
import { t, tServer } from '../../i18n';
import { useAuthStore } from '../../stores/auth';
import { ROLES } from '../../utils/constants';
import EmailOtpVerificationForm from '../../components/forms/EmailOtpVerificationForm.vue';

const authStore = useAuthStore();
const { user, userEmail, userRole, isDemo } = storeToRefs(authStore);

const isCustomer = computed(() => userRole.value === ROLES.CUSTOMER);
const canDelete = computed(() => !isDemo.value && userRole.value !== ROLES.SUPER_ADMIN);

// Profile form
const profileForm = ref({
    fullName: user.value?.fullName || '',
    phone: user.value?.phone || '',
    address: user.value?.address || '',
});
const profileLoading = ref(false);
const nameError = ref('');
const profileError = ref(null);
const profileSuccess = ref(false);

const handleUpdateProfile = async () => {
    profileError.value = null;
    profileSuccess.value = false;
    nameError.value = profileForm.value.fullName.trim() ? '' : t('auth.fullNameRequired');
    if (nameError.value) return;

    profileLoading.value = true;
    try {
        await authStore.updateProfile(profileForm.value);
        profileSuccess.value = true;
    } catch (err) {
        profileError.value = tServer(err.response?.data?.message) ?? t('profile.saveFailed');
    } finally {
        profileLoading.value = false;
    }
};

// Change password
const passwordForm = ref({ currentPassword: '', newPassword: '', confirmPassword: '' });
const passwordLoading = ref(false);
const passwordErrors = ref({});
const passwordError = ref(null);
const showConfirmModal = ref(false);
const showSuccessModal = ref(false);

const openConfirmModal = () => {
    const { currentPassword, newPassword, confirmPassword } = passwordForm.value;
    const errors = {};
    if (!currentPassword) errors.current = t('profile.currentRequired');
    if (newPassword.length < 8 || newPassword.length > 72) errors.new = t('auth.passwordLength');
    else if (newPassword === currentPassword) errors.new = t('profile.samePassword');
    else if (newPassword !== confirmPassword) errors.confirm = t('auth.confirmMismatch');

    passwordError.value = null;
    passwordErrors.value = errors;
    showConfirmModal.value = !Object.keys(errors).length;
};

const handleChangePassword = async () => {
    passwordLoading.value = true;
    try {
        await authStore.changePassword(passwordForm.value);
        showSuccessModal.value = true;
        passwordForm.value = { currentPassword: '', newPassword: '', confirmPassword: '' };
    } catch (err) {
        passwordError.value = tServer(err.response?.data?.message) ?? t('profile.changeFailed');
    } finally {
        showConfirmModal.value = false;
        passwordLoading.value = false;
    }
};

// Delete account
const showDeleteModal = ref(false);
const showDeletedModal = ref(false);
const deletePassword = ref('');
const deleteLoading = ref(false);
const deleteError = ref(null);

const openDeleteModal = () => {
    deletePassword.value = '';
    deleteError.value = null;
    showDeleteModal.value = true;
};

const handleDeleteAccount = async () => {
    deleteError.value = deletePassword.value ? null : t('auth.passwordRequired');
    if (deleteError.value) return;

    deleteLoading.value = true;
    try {
        await authStore.deleteAccount(deletePassword.value);
        showDeleteModal.value = false;
        showDeletedModal.value = true;
    } catch (err) {
        deleteError.value = tServer(err.response?.data?.message) ?? t('deleteAccount.failed');
    } finally {
        deleteLoading.value = false;
    }
};

const handleDeletedConfirm = async () => {
    showDeletedModal.value = false;
    await authStore.logout();
};

const handleSuccessConfirm = async () => {
    showSuccessModal.value = false;
    await authStore.logout();
};
</script>
