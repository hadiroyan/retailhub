<template>
    <form novalidate class="space-y-4" @submit.prevent="handleSubmit">
        <BaseInput v-model="form.name" :label="t('storeForm.name')" required maxlength="255"
            :placeholder="t('storeForm.nameExample')" :error="errors.name" />
        <label class="block">
            <span class="form-label">{{ t('common.description') }}</span>
            <textarea v-model="form.description" rows="3" maxlength="500" class="form-field"
                :placeholder="t('storeForm.descriptionHint')"></textarea>
        </label>
        <label class="block">
            <span class="form-label">{{ t('common.address') }}</span>
            <textarea v-model="form.address" rows="2" class="form-field"
                :placeholder="t('storeForm.addressExample')"></textarea>
        </label>
        <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <BaseInput v-model="form.phone" type="tel" maxlength="20" :label="t('common.phone')"
                placeholder="08123456789" />
            <BaseInput v-model.trim="form.email" type="email" maxlength="255" :label="t('storeForm.email')"
                :placeholder="t('storeForm.emailExample')" :error="errors.email" />
        </div>

        <p v-if="serverError" role="alert" class="text-sm text-danger">{{ serverError }}</p>

        <div class="flex justify-end gap-3 pt-2 max-sm:*:flex-1">
            <BaseButton variant="secondary" :disabled="loading" @click="$emit('cancel')">{{ t('common.cancel') }}</BaseButton>
            <BaseButton type="submit" :loading="loading">{{ t(isEdit ? 'common.saveChanges' : 'store.create') }}</BaseButton>
        </div>
    </form>
</template>

<script setup>
import { ref } from 'vue';
import { t } from '../../i18n';
import BaseButton from '../common/BaseButton.vue';
import BaseInput from '../common/BaseInput.vue';
import { isValidEmail } from '../../utils/helper';

const props = defineProps({
    initialData: {
        type: Object,
        default: null,
    },
    loading: {
        type: Boolean,
        default: false,
    },
    serverError: {
        type: String,
        default: null,
    },
    isEdit: {
        type: Boolean,
        default: false,
    },
});

const emit = defineEmits(['submit', 'cancel']);

// Read once: a later change of the store, such as its status, must not undo what was typed
const form = ref({
    name: props.initialData?.name || '',
    description: props.initialData?.description || '',
    address: props.initialData?.address || '',
    phone: props.initialData?.phone || '',
    email: props.initialData?.email || '',
});

const errors = ref({});

const validate = () => {
    errors.value = {};
    if (!form.value.name.trim()) {
        errors.value.name = t('storeForm.nameRequired');
    }
    if (form.value.email && !isValidEmail(form.value.email)) {
        errors.value.email = t('auth.emailInvalid');
    }
    return Object.keys(errors.value).length === 0;
};

const handleSubmit = () => {
    if (!validate()) return;
    emit('submit', { ...form.value });
};
</script>
