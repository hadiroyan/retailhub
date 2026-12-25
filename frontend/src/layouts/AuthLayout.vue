<template>
    <div class="on-dark relative isolate flex min-h-dvh flex-col overflow-hidden">
        <!-- A quiet street on both sides, a little lighter than the sky -->
        <svg v-for="street in STREETS" :key="street.side" :viewBox="`0 -${street.height} 480 ${street.height}`"
            class="street" :class="street.side" aria-hidden="true">
            <rect v-for="[x, height, width] in street.far" :key="x" :x="x" :y="-height" :width="width"
                :height="height + 20" rx="14" class="distant" />
            <g v-for="[x, height] in street.buildings" :key="x" :transform="`translate(${x} -${height})`">
                <rect width="96" :height="height + 20" rx="14" />
                <rect v-for="i in 6" :key="i" :x="i % 2 ? 20 : 56" :y="22 + Math.ceil(i / 2 - 1) * 38" width="20"
                    height="22" rx="5" class="lit" />
            </g>
            <g v-for="x in street.trees" :key="x" :transform="`translate(${x})`">
                <path d="M-3-50h6V0h-6z" />
                <rect x="-19" y="-88" width="38" height="52" rx="19" />
            </g>
            <g v-for="x in street.shops" :key="x" :transform="`translate(${x})`">
                <rect y="-124" width="150" height="144" rx="12" />
                <path d="M-6-92h162v12a9 9 0 0 1-18 0 9 9 0 0 1-18 0 9 9 0 0 1-18 0 9 9 0 0 1-18 0 9 9 0 0 1-18 0 9 9 0 0 1-18 0 9 9 0 0 1-18 0 9 9 0 0 1-18 0 9 9 0 0 1-18 0z"
                    class="lit" />
                <rect x="14" y="-60" width="76" height="40" rx="6" class="lit" />
                <rect x="104" y="-60" width="32" height="80" rx="6" class="lit" />
            </g>
        </svg>

        <header class="flex items-center justify-between px-4 py-3 sm:px-8">
            <RouterLink to="/" class="rounded-md">
                <AppLogo />
            </RouterLink>
            <LanguageSwitcher />
        </header>

        <main class="m-auto w-full max-w-md px-4 pt-1 pb-4">
            <div class="rounded-2xl border border-line bg-card p-5 sm:px-7">
                <slot></slot>
            </div>
        </main>
    </div>
</template>

<script setup>
import AppLogo from '../components/common/AppLogo.vue';
import LanguageSwitcher from '../components/common/LanguageSwitcher.vue';

// x positions from the left; far buildings are [x, height, width], buildings are [x, height]
const STREETS = [
    { side: 'left-0', height: 240, far: [[56, 180, 84], [236, 160, 90]], buildings: [[-34, 210]], shops: [92, 312], trees: [276] },
    { side: 'right-0', height: 330, far: [[120, 210, 84], [296, 250, 80]], buildings: [[218, 190], [346, 300]], shops: [24], trees: [196, 330] },
];
</script>

<style scoped>
.street {
    position: absolute;
    bottom: 0;
    z-index: -10;
    width: 50vw;
    fill: #21398f;
}

.distant {
    fill: #1f3586;
}

.lit {
    fill: #2c48aa;
}

@media (min-width: 48rem) {
    .street {
        width: 34vw;
    }
}
</style>
