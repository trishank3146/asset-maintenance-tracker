<script setup>
import { onMounted, ref } from 'vue'
import { api } from './api.js'
import SummaryCards from './components/SummaryCards.vue'
import AssetsPanel from './components/AssetsPanel.vue'
import WorkOrdersPanel from './components/WorkOrdersPanel.vue'

const tabs = [
  { id: 'work-orders', name: 'Work orders' },
  { id: 'assets', name: 'Assets' },
]
const activeTab = ref('work-orders')
const summary = ref(null)
const assets = ref([])
const error = ref('')
const version = ref(0) // bumped after every change so both panels reload

async function refresh() {
  try {
    const [summaryData, assetData] = await Promise.all([api.summary(), api.listAssets()])
    summary.value = summaryData
    assets.value = assetData
    error.value = ''
    version.value++
  } catch (err) {
    error.value = `Could not reach the API. Is the Spring Boot backend running? (${err.message})`
  }
}

onMounted(refresh)
</script>

<template>
  <a href="#main" class="skip-link">Skip to main content</a>
  <div class="app">
    <header class="header">
      <div>
        <h1>Asset Maintenance Tracker</h1>
        <p class="muted">Track assets, plan preventive maintenance and manage repair work orders.</p>
      </div>
    </header>

    <p v-if="error" class="alert" role="alert">{{ error }}</p>

    <SummaryCards :summary="summary" />

    <nav class="tabs" role="tablist" aria-label="Sections">
      <button
        v-for="tab in tabs"
        :id="`tab-${tab.id}`"
        :key="tab.id"
        type="button"
        role="tab"
        :aria-selected="activeTab === tab.id"
        :aria-controls="`panel-${tab.id}`"
        :class="{ active: activeTab === tab.id }"
        @click="activeTab = tab.id"
      >
        {{ tab.name }}
      </button>
    </nav>

    <main id="main">
      <section
        v-show="activeTab === 'work-orders'"
        id="panel-work-orders"
        role="tabpanel"
        aria-labelledby="tab-work-orders"
      >
        <WorkOrdersPanel :assets="assets" :version="version" @changed="refresh" />
      </section>
      <section v-show="activeTab === 'assets'" id="panel-assets" role="tabpanel" aria-labelledby="tab-assets">
        <AssetsPanel :version="version" @changed="refresh" />
      </section>
    </main>

    <footer class="footer">Built by Segu Gopi Trishank · Vue.js · Spring Boot · PostgreSQL</footer>
  </div>
</template>
