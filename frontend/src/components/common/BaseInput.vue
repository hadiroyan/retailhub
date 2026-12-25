<template>
    <div class="w-full">
        <!-- Label -->
        <label v-if="label" :for="id" class="block text-sm font-medium text-ink mb-1">
            {{ label }}
            <span v-if="required" class="text-danger" aria-hidden="true">*</span>
        </label>

        <!-- Input field -->
        <div class="relative">
            <input v-bind="$attrs" :id="id" :type="type === 'password' && visible ? 'text' : type" :value="modelValue"
                :placeholder="placeholder" :disabled="disabled" :required="required" :aria-invalid="!!error"
                :aria-describedby="error || helpText ? messageId : undefined" :class="inputClasses"
                @input="handleInput" />
            <button v-if="type === 'password'" type="button"
                :aria-label="t(visible ? 'auth.hidePassword' : 'auth.showPassword')"
                class="absolute inset-y-0 right-0 flex w-11 items-center justify-center rounded-md text-muted hover:text-ink"
                @click="visible = !visible">
                <i class="fa-solid" :class="visible ? 'fa-eye-slash' : 'fa-eye'" aria-hidden="true"></i>
            </button>
        </div>

        <!-- Help text -->
        <p v-if="helpText && !error" :id="messageId" class="mt-1 text-sm text-muted">
            {{ helpText }}
        </p>

        <!-- Error message -->
        <p v-if="error" :id="messageId" class="mt-1 text-sm text-danger">
            {{ error }}
        </p>
    </div>
</template>

<script setup>
import { computed, ref, useId } from 'vue';
import { t } from '../../i18n';

// autocomplete, inputmode and other attributes belong on the input, not on the wrapper
defineOptions({ inheritAttrs: false });

const props = defineProps({
    modelValue: {
        type: [String, Number],
        default: '',
    },
    label: {
        type: String,
        default: '',
    },
    type: {
        type: String,
        default: 'text',
    },
    placeholder: {
        type: String,
        default: '',
    },
    error: {
        type: String,
        default: '',
    },
    disabled: {
        type: Boolean,
        default: false,
    },
    required: {
        type: Boolean,
        default: false,
    },
    helpText: {
        type: String,
        default: '',
    },
});

const emit = defineEmits(['update:modelValue']);

const id = useId();
const messageId = `${id}-message`;
const visible = ref(false);

const inputClasses = computed(() => {
    const classes = [
        // 16px text on phones: iOS zooms the page into smaller inputs
        'w-full h-11 px-3 rounded-lg border bg-surface text-base sm:text-sm placeholder:text-muted/90',
        'transition-shadow focus:outline-none focus:ring-4',
        'disabled:bg-ink/5 disabled:text-muted disabled:cursor-not-allowed',
        props.error
            ? 'border-danger focus:ring-danger/15'
            : 'border-field focus:border-brand focus:ring-brand/15',
        props.type === 'password' ? 'pr-11' : '',
    ];

    return classes.join(' ');
});

const handleInput = (event) => {
    emit('update:modelValue', event.target.value);
};
</script>

<style scoped></style>