<script setup>
import { computed } from 'vue'

const props = defineProps({
  summary: { type: Object, default: null },
})

const cards = computed(() => {
  const s = props.summary
  if (!s) return []
  const open = (s.workOrdersByStatus.OPEN || 0) + (s.workOrdersByStatus.IN_PROGRESS || 0)
  const urgent = (s.openWorkOrdersByPriority.CRITICAL || 0) + (s.openWorkOrdersByPriority.HIGH || 0)
  return [
    { label: 'Active assets', value: s.assetsByStatus.ACTIVE || 0 },
    { label: 'Under maintenance', value: s.assetsByStatus.UNDER_MAINTENANCE || 0 },
    { label: 'Open work orders', value: open },
    { label: 'Critical + high open', value: urgent },
    { label: 'Overdue', value: s.overdueWorkOrders, warn: s.overdueWorkOrders > 0 },
    {
      label: 'Mean time to repair',
      value: s.meanTimeToRepairHours === null ? '–' : `${s.meanTimeToRepairHours} h`,
    },
  ]
})
</script>

<template>
  <ul v-if="cards.length" class="stats" aria-label="Maintenance summary">
    <li v-for="card in cards" :key="card.label" class="stat" :class="{ warn: card.warn }">
      <span class="stat-value">{{ card.value }}</span>
      <span class="stat-label">{{ card.label }}</span>
    </li>
  </ul>
</template>
