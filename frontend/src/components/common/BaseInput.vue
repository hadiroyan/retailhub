<template>
    <div class="w-full">
        <!-- Label -->
        <label v-if="label" :for="id" class="block text-sm font-medium text-ink mb-1">
            {{ label }}
            <span v-if="required" class="text-danger" aria-hidden="true">*</span>
        </label>

        <!-- Input field -->
        <input :id="id" :type="type" :value="modelValue" :placeholder="placeholder" :disabled="disabled"
            :required="required" :aria-invalid="!!error" :aria-describedby="error || helpText ? messageId : undefined"
            :class="inputClasses" @input="handleInput" />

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
import { computed, useId } from 'vue';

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

const inputClasses = computed(() => {
    const classes = [
        // 16px text on phones: iOS zooms the page into smaller inputs
        'w-full h-10 px-3 rounded-md border bg-white text-base sm:text-sm placeholder:text-muted/90',
        'disabled:bg-ink/5 disabled:text-muted disabled:cursor-not-allowed',
        props.error ? 'border-danger' : 'border-field',
    ];

    return classes.join(' ');
});

const handleInput = (event) => {
    emit('update:modelValue', event.target.value);
};
</script>

<style scoped></style>