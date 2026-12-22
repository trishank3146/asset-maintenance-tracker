<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { api } from '../api.js'
import { ASSET_TYPES, CRITICALITIES, cleanPayload, label } from '../utils/workOrders.js'

const props = defineProps({
  version: { type: Number, default: 0 },
})
const emit = defineEmits(['changed'])

const assets = ref([])
const filters = reactive({ type: '', status: '', search: '' })
const emptyForm = () => ({ assetTag: '', name: '', type: 'HVAC', location: '', criticality: 'MEDIUM', installDate: '' })
const form = reactive(emptyForm())
const fieldErrors = ref({})
const message = ref('')
const isError = ref(false)

async function load() {
  try {
    assets.value = await api.listAssets(filters)
  } catch (err) {
    showMessage(err.message, true)
  }
}

function showMessage(text, error = false) {
  message.value = text
  isError.value = error
}

async function createAsset() {
  fieldErrors.value = {}
  try {
    const created = await api.createAsset(cleanPayload(form))
    showMessage(`Asset ${created.assetTag} added`)
    Object.assign(form, emptyForm())
    await load()
    emit('changed')
  } catch (err) {
    fieldErrors.value = err.fieldErrors || {}
    showMessage(err.message, true)
  }
}

async function setStatus(asset, status) {
  try {
    await api.updateAsset(asset.id, { ...asset, status })
    showMessage(`${asset.assetTag} is now ${label(status).toLowerCase()}`)
    await load()
    emit('changed')
  } catch (err) {
    showMessage(err.message, true)
  }
}

async function remove(asset) {
  if (!window.confirm(`Delete ${asset.assetTag}?`)) return
  try {
    await api.deleteAsset(asset.id)
    showMessage(`${asset.assetTag} deleted`)
    await load()
    emit('changed')
  } catch (err) {
    showMessage(err.message, true)
  }
}

watch(filters, load)
watch(() => props.version, load)
onMounted(load)
</script>

<template>
  <div class="grid">
    <section class="card" aria-labelledby="add-asset-title">
      <h2 id="add-asset-title">Add an asset</h2>
      <form class="form" novalidate @submit.prevent="createAsset">
        <label>
          Asset tag
          <input v-model="form.assetTag" placeholder="e.g. HVAC-0003" maxlength="30"
                 :aria-invalid="!!fieldErrors.assetTag" aria-describedby="err-assetTag" />
          <span id="err-assetTag" class="field-error">{{ fieldErrors.assetTag }}</span>
        </label>
        <label>
          Name
          <input v-model="form.name" maxlength="120" :aria-invalid="!!fieldErrors.name" aria-describedby="err-name" />
          <span id="err-name" class="field-error">{{ fieldErrors.name }}</span>
        </label>
        <div class="row">
          <label>
            Type
            <select v-model="form.type">
              <option v-for="t in ASSET_TYPES" :key="t" :value="t">{{ label(t) }}</option>
            </select>
          </label>
          <label>
            Criticality
            <select v-model="form.criticality">
              <option v-for="c in CRITICALITIES" :key="c" :value="c">{{ label(c) }}</option>
            </select>
          </label>
        </div>
        <label>
          Location
          <input v-model="form.location" maxlength="120" :aria-invalid="!!fieldErrors.location"
                 aria-describedby="err-location" />
          <span id="err-location" class="field-error">{{ fieldErrors.location }}</span>
        </label>
        <label>
          Install date (optional)
          <input v-model="form.installDate" type="date" aria-describedby="err-installDate" />
          <span id="err-installDate" class="field-error">{{ fieldErrors.installDate }}</span>
        </label>
        <button type="submit">Add asset</button>
      </form>
      <p v-if="message" :class="isError ? 'alert' : 'notice'" :role="isError ? 'alert' : 'status'">{{ message }}</p>
    </section>

    <section class="card wide" aria-labelledby="assets-title">
      <div class="list-header">
        <h2 id="assets-title">Assets ({{ assets.length }})</h2>
        <div class="filters">
          <label class="visually-hidden" for="asset-search">Search assets</label>
          <input id="asset-search" v-model="filters.search" placeholder="Search tag, name, location…" />
          <label class="visually-hidden" for="asset-type">Type</label>
          <select id="asset-type" v-model="filters.type">
            <option value="">All types</option>
            <option v-for="t in ASSET_TYPES" :key="t" :value="t">{{ label(t) }}</option>
          </select>
          <label class="visually-hidden" for="asset-status">Status</label>
          <select id="asset-status" v-model="filters.status">
            <option value="">All statuses</option>
            <option value="ACTIVE">Active</option>
            <option value="UNDER_MAINTENANCE">Under maintenance</option>
            <option value="RETIRED">Retired</option>
          </select>
        </div>
      </div>
      <div class="table-wrap">
        <table>
          <caption class="visually-hidden">Assets</caption>
          <thead>
            <tr>
              <th scope="col">Tag</th>
              <th scope="col">Name</th>
              <th scope="col">Type</th>
              <th scope="col">Location</th>
              <th scope="col">Status</th>
              <th scope="col">Open work</th>
              <th scope="col"><span class="visually-hidden">Actions</span></th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="asset in assets" :key="asset.id">
              <td><strong>{{ asset.assetTag }}</strong></td>
              <td>{{ asset.name }}</td>
              <td>{{ label(asset.type) }}</td>
              <td>{{ asset.location }}</td>
              <td><span class="badge" :class="`status-${asset.status.toLowerCase()}`">{{ label(asset.status) }}</span></td>
              <td>{{ asset.openWorkOrders }}</td>
              <td class="actions">
                <button v-if="asset.status !== 'RETIRED'" type="button" class="link"
                        :aria-label="`Retire ${asset.assetTag}`" @click="setStatus(asset, 'RETIRED')">Retire</button>
                <button v-else type="button" class="link" :aria-label="`Reactivate ${asset.assetTag}`"
                        @click="setStatus(asset, 'ACTIVE')">Reactivate</button>
                <button type="button" class="link danger" :aria-label="`Delete ${asset.assetTag}`"
                        @click="remove(asset)">Delete</button>
              </td>
            </tr>
            <tr v-if="assets.length === 0">
              <td colspan="7" class="muted">No assets match.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </div>
</template>
