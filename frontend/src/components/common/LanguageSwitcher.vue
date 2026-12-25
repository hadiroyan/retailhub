<template>
    <div role="group" :aria-label="t('language.label')"
        class="inline-flex shrink-0 rounded-md border border-line bg-card p-0.5 text-xs font-semibold">
        <button v-for="code in LOCALES" :key="code" type="button" :lang="code" :title="NAMES[code]"
            :aria-pressed="locale === code" class="h-7 min-w-9 rounded px-2 transition-colors"
            :class="locale === code ? 'bg-brand text-on-brand' : 'text-muted hover:text-ink'" @click="setLocale(code)">
            {{ code.toUpperCase() }}
        </button>
    </div>
</template>

<script setup>
import { LOCALES, locale, setLocale, t } from '../../i18n';

const NAMES = { id: 'Bahasa Indonesia', en: 'English' };
</script>
