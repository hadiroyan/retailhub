<template>
    <dialog v-if="open" :aria-labelledby="titleId"
        class="m-auto w-[calc(100%-2rem)] overflow-hidden rounded-xl bg-card text-ink shadow-xl backdrop:bg-ink/50"
        :class="WIDTHS[size]" @vue:mounted="show" @vue:before-unmount="hide" @keydown.esc.prevent="close"
        @cancel.self.prevent="close" @close="open = false" @mousedown.self="closeFromOutside">
        <form novalidate class="flex max-h-[calc(100dvh-2rem)] flex-col" @submit.prevent="$emit('submit')">
            <!-- Native dialog: keeps the focus inside, blocks the page behind it and returns the focus when it closes -->
            <header class="px-5 pt-5 pb-3 sm:px-6">
                <h2 :id="titleId" class="text-lg font-semibold wrap-anywhere">{{ title }}</h2>
                <p v-if="subtitle" class="mt-0.5 text-sm text-muted wrap-anywhere">{{ subtitle }}</p>
            </header>

            <div class="min-h-0 flex-1 overflow-y-auto overscroll-contain px-5 pt-1 pb-5 text-sm sm:px-6">
                <slot></slot>
            </div>

            <!-- Outside the scrolling part, so the message and the buttons are always visible -->
            <footer class="border-t border-line/60 px-5 py-4 sm:px-6">
                <p v-if="error" role="alert" class="mb-3 text-sm text-danger wrap-anywhere">
                    <i class="fa-solid fa-circle-exclamation mr-1" aria-hidden="true"></i>{{ error }}
                </p>
                <div class="flex justify-end gap-3 max-sm:*:flex-1">
                    <BaseButton variant="secondary" :disabled="loading" @click="close">
                        {{ cancelLabel || t(submitLabel ? 'common.cancel' : 'common.close') }}
                    </BaseButton>
                    <BaseButton v-if="submitLabel" type="submit" :variant="submitVariant" :loading="loading">
                        {{ submitLabel }}
                    </BaseButton>
                </div>
            </footer>
        </form>
    </dialog>
</template>

<script setup>
import { useId } from 'vue';
import { t } from '../../i18n';
import BaseButton from './BaseButton.vue';

const WIDTHS = { sm: 'max-w-md', md: 'max-w-lg', lg: 'max-w-2xl' };

const open = defineModel({ type: Boolean, required: true });
const props = defineProps({
    title: { type: String, required: true },
    subtitle: { type: String, default: null },
    size: { type: String, default: 'md' },
    // Without a submit label the dialog only shows information
    submitLabel: { type: String, default: null },
    submitVariant: { type: String, default: 'primary' },
    cancelLabel: { type: String, default: null },
    loading: { type: Boolean, default: false },
    error: { type: String, default: null },
});
defineEmits(['submit']);

const titleId = useId();

const show = ({ el }) => {
    el.showModal();
    el.querySelector('input, select, textarea')?.focus();
};
const hide = ({ el }) => el.close();

const close = () => {
    if (!props.loading) open.value = false;
};
// A missed click must not throw away what was typed
const closeFromOutside = () => {
    if (!props.submitLabel) close();
};
</script>
