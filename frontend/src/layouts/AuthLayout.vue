<template>
    <div class="flex min-h-screen items-center justify-center bg-paper px-4 py-8">
        <div class="w-full max-w-md">
            <div class="mb-4 text-center">
                <h1 class="mb-2 text-4xl font-bold text-brand">RetailHub</h1>
                <p class="text-muted">{{ t('footer.tagline') }}</p>
            </div>

            <div class="rounded-lg border border-line bg-white p-8">
                <slot></slot>
            </div>

            <div class="mt-4 flex justify-center">
                <LanguageSwitcher />
            </div>
        </div>
    </div>
</template>

<script setup>
import LanguageSwitcher from '../components/common/LanguageSwitcher.vue';
import { t } from '../i18n';
</script>
