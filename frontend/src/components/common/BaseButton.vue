<template>
    <button :type="type" :class="buttonClasses" :disabled="disabled || loading" :aria-busy="loading" @click="handleClick">
        <!-- Loading spinner -->
        <i v-if="loading" class="fa-solid fa-spinner animate-spin text-sm" aria-hidden="true"></i>

        <!-- Slot for button content -->
        <slot></slot>
    </button>
</template>

<script setup>
import { computed } from 'vue';

const props = defineProps({
    variant: {
        type: String,
        default: 'primary',
        validator: (value) => ['primary', 'secondary', 'outline', 'danger', 'ghost'].includes(value),
    },
    size: {
        type: String,
        default: 'md',
        validator: (value) => ['sm', 'md', 'lg'].includes(value),
    },
    loading: {
        type: Boolean,
        default: false,
    },
    disabled: {
        type: Boolean,
        default: false,
    },
    type: {
        type: String,
        default: 'button',
        validator: (value) => ['button', 'submit', 'reset'].includes(value),
    },
    fullWidth: {
        type: Boolean,
        default: false,
    },
});

const emit = defineEmits(['click']);

const buttonClasses = computed(() => {
    const classes = [
        'inline-flex items-center justify-center gap-2',
        'font-semibold rounded-lg transition-colors',
        'disabled:opacity-50 disabled:cursor-not-allowed',
    ];

    // Variant styles
    const variantClasses = {
        primary: 'bg-brand text-on-brand hover:bg-brand-dark',
        secondary: 'bg-ink/10 text-ink hover:bg-ink/15',
        outline: 'border border-field text-ink hover:bg-ink/5',
        danger: 'bg-danger text-white hover:bg-danger/90',
        ghost: 'text-ink hover:bg-ink/5',
    };

    // Size styles
    const sizeClasses = {
        sm: 'min-h-8 px-3 py-1 text-sm',
        md: 'min-h-10 px-4 py-2 text-sm',
        lg: 'min-h-11 px-5 py-2 text-base',
    };

    // Width
    if (props.fullWidth) {
        classes.push('w-full');
    }

    classes.push(variantClasses[props.variant]);
    classes.push(sizeClasses[props.size]);

    return classes.join(' ');
});

const handleClick = (event) => {
    if (!props.disabled && !props.loading) {
        emit('click', event);
    }
};
</script>

<style scoped></style>