<script setup>
import { storeToRefs } from "pinia";
import DemoWelcomeModal from "./components/modals/DemoWelcomeModal.vue";
import { useAuthStore } from "./stores/auth";

const { showDemoWelcome } = storeToRefs(useAuthStore());
</script>

<template>
  <RouterView />
  <DemoWelcomeModal v-model="showDemoWelcome" />
</template>

<style scoped></style>