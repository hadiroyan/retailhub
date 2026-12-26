<template>
    <div class="relative isolate flex min-h-dvh flex-col overflow-hidden bg-sky">
        <StreetScene />

        <header class="flex items-center justify-between px-4 py-3 sm:px-8">
            <RouterLink to="/" class="rounded-md text-brand">
                <AppLogo />
            </RouterLink>
            <LanguageSwitcher />
        </header>

        <main class="m-auto w-full max-w-md px-4 pt-1 pb-4">
            <div class="rounded-2xl border border-sky-line bg-haze p-5 sm:px-7">
                <slot></slot>
            </div>
        </main>
    </div>
</template>

<script setup>
import AppLogo from '../components/common/AppLogo.vue';
import LanguageSwitcher from '../components/common/LanguageSwitcher.vue';
import StreetScene from '../components/layout/StreetScene.vue';
</script>
