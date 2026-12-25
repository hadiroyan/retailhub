<template>
    <div class="flex aspect-square items-center justify-center overflow-hidden bg-white">
        <img v-if="src && src !== broken" :src="src" :alt="alt" loading="lazy" class="size-full object-contain"
            @error="broken = src" />
        <i v-else class="fa-solid fa-image text-3xl text-line" aria-hidden="true"></i>
    </div>
</template>

<script setup>
import { ref } from 'vue';

defineProps({
    src: { type: String, default: null },
    alt: { type: String, default: '' },
});
const broken = ref(null);
</script>
