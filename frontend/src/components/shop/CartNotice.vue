<template>
    <div v-if="problem || item.oldPrice" class="mt-1 text-xs font-medium">
        <p v-if="problem" class="text-danger">
            <i class="fa-solid fa-circle-exclamation mr-1" aria-hidden="true"></i>{{ t(`cart.${problem}`, { count: item.stock }) }}
        </p>
        <p v-else>{{ t('cart.priceChanged', { price: formatCurrency(item.oldPrice) }) }}</p>
    </div>
</template>

<script setup>
import { computed } from 'vue';
import { t } from '../../i18n';
import { problemOf } from '../../stores/cartStore';
import { formatCurrency } from '../../utils/helper';

const props = defineProps({ item: { type: Object, required: true } });
const problem = computed(() => problemOf(props.item));
</script>
