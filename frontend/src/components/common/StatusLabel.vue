<template>
    <span class="inline-flex items-center gap-1.5 whitespace-nowrap text-[13px] font-semibold" :class="style.color">
        <i class="fa-solid" :class="style.icon" aria-hidden="true"></i>{{ style.icon ? t(`status.${status}`) : status }}
    </span>
</template>

<script setup>
import { computed } from 'vue';
import { t } from '../../i18n';

const props = defineProps({
    // Status of an order, purchase order, store or product
    status: { type: String, default: '' },
});

const STYLES = {
    PENDING: { icon: 'fa-clock', color: 'rounded-[5px] bg-[#fef9c2] px-2 py-0.5 text-[#a65f00]' },
    PROCESSING: { icon: 'fa-box', color: 'text-[#2f52d0]' },
    CONFIRMED: { icon: 'fa-check', color: 'text-[#2f52d0]' },
    SHIPPED: { icon: 'fa-truck', color: 'text-brand-dark' },
    DELIVERED: { icon: 'fa-circle-check', color: 'text-success' },
    RECEIVED: { icon: 'fa-circle-check', color: 'text-success' },
    CANCELLED: { icon: 'fa-circle-xmark', color: 'text-danger' },
    ACTIVE: { icon: 'fa-circle-check', color: 'text-success' },
    CLOSED: { icon: 'fa-door-closed', color: 'text-muted' },
    SUSPEND: { icon: 'fa-ban', color: 'text-danger' },
    DRAFT: { icon: 'fa-pen', color: 'text-muted' },
    OUT_OF_STOCK: { icon: 'fa-box-open', color: 'text-danger' },
};

const style = computed(() => STYLES[props.status] ?? { color: 'text-muted' });
</script>
