<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { api } from '../api.js'
import { PRIORITIES, STATUSES, WORK_ORDER_TYPES, actionLabel, cleanPayload, dueLabel, label } from '../utils/workOrders.js'

const props = defineProps({
  assets: { type: Array, default: () => [] },
  version: { type: Number, default: 0 },
})
const emit = defineEmits(['changed'])

const workOrders = ref([])
const filters = reactive({ status: '', priority: '', overdue: false })
const emptyForm = () => ({ assetId: '', title: '', description: '', type: 'CORRECTIVE', priority: 'MEDIUM', assignedTo: '', dueDate: '' })
const form = reactive(emptyForm())
const fieldErrors = ref({})
const message = ref('')
const isError = ref(false)
const technicians = reactive({})

// Retired assets can't get new work orders, so they're not offered in the form
const assignableAssets = computed(() => props.assets.filter((a) => a.status !== 'RETIRED'))

async function load() {
  try {
    workOrders.value = await api.listWorkOrders(filters)
  } catch (err) {
    showMessage(err.message, true)
  }
}

function showMessage(text, error = false) {
  message.value = text
  isError.value = error
}

async function createWorkOrder() {
  fieldErrors.value = {}
  try {
    const payload = cleanPayload({ ...form, assetId: form.assetId === '' ? '' : Number(form.assetId) })
    const created = await api.createWorkOrder(payload)
    showMessage(`Work order #${created.id} created for ${created.assetTag}, ${dueLabel(created).toLowerCase()}`)
    Object.assign(form, emptyForm())
    await load()
    emit('changed')
  } catch (err) {
    fieldErrors.value = err.fieldErrors || {}
    showMessage(err.message, true)
  }
}

async function move(workOrder, status) {
  try {
    const assignedTo = technicians[workOrder.id] || undefined
    await api.changeStatus(workOrder.id, status, assignedTo)
    showMessage(`Work order #${workOrder.id}: ${label(status).toLowerCase()}`)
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
    <section class="card" aria-labelledby="new-wo-title">
      <h2 id="new-wo-title">New work order</h2>
      <form class="form" novalidate @submit.prevent="createWorkOrder">
        <label>
          Asset
          <select v-model="form.assetId" :aria-invalid="!!fieldErrors.assetId" aria-describedby="err-assetId">
            <option value="" disabled>Choose an asset</option>
            <option v-for="a in assignableAssets" :key="a.id" :value="a.id">{{ a.assetTag }} · {{ a.name }}</option>
          </select>
          <span id="err-assetId" class="field-error">{{ fieldErrors.assetId }}</span>
        </label>
        <label>
          Title
          <input v-model="form.title" maxlength="150" :aria-invalid="!!fieldErrors.title" aria-describedby="err-title" />
          <span id="err-title" class="field-error">{{ fieldErrors.title }}</span>
        </label>
        <label>
          Description (optional)
          <textarea v-model="form.description" rows="3" maxlength="2000" />
        </label>
        <div class="row">
          <label>
            Type
            <select v-model="form.type">
              <option v-for="t in WORK_ORDER_TYPES" :key="t" :value="t">{{ label(t) }}</option>
            </select>
          </label>
          <label>
            Priority
            <select v-model="form.priority">
              <option v-for="p in PRIORITIES" :key="p" :value="p">{{ label(p) }}</option>
            </select>
          </label>
        </div>
        <div class="row">
          <label>
            Technician (optional)
            <input v-model="form.assignedTo" maxlength="100" />
          </label>
          <label>
            Due date (optional)
            <input v-model="form.dueDate" type="date" aria-describedby="err-dueDate due-help" />
            <span id="due-help" class="muted small">Blank = set from priority</span>
            <span id="err-dueDate" class="field-error">{{ fieldErrors.dueDate }}</span>
          </label>
        </div>
        <button type="submit">Create work order</button>
      </form>
      <p v-if="message" :class="isError ? 'alert' : 'notice'" :role="isError ? 'alert' : 'status'">{{ message }}</p>
    </section>

    <section class="card wide" aria-labelledby="queue-title">
      <div class="list-header">
        <h2 id="queue-title">Work queue ({{ workOrders.length }})</h2>
        <div class="filters">
          <label class="visually-hidden" for="wo-status">Status</label>
          <select id="wo-status" v-model="filters.status">
            <option value="">All statuses</option>
            <option v-for="s in STATUSES" :key="s" :value="s">{{ label(s) }}</option>
          </select>
          <label class="visually-hidden" for="wo-priority">Priority</label>
          <select id="wo-priority" v-model="filters.priority">
            <option value="">All priorities</option>
            <option v-for="p in PRIORITIES" :key="p" :value="p">{{ label(p) }}</option>
          </select>
          <label class="checkbox">
            <input v-model="filters.overdue" type="checkbox" />
            Overdue only
          </label>
        </div>
      </div>
      <div class="table-wrap">
        <table>
          <caption class="visually-hidden">Work orders, most urgent first</caption>
          <thead>
            <tr>
              <th scope="col">#</th>
              <th scope="col">Work order</th>
              <th scope="col">Priority</th>
              <th scope="col">Status</th>
              <th scope="col">Due</th>
              <th scope="col">Technician</th>
              <th scope="col">Actions</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="wo in workOrders" :key="wo.id" :class="{ overdue: wo.overdue }">
              <td>{{ wo.id }}</td>
              <td>
                <strong>{{ wo.title }}</strong>
                <div class="muted small">{{ wo.assetTag }} · {{ label(wo.type) }}</div>
              </td>
              <td><span class="badge" :class="`priority-${wo.priority.toLowerCase()}`">{{ label(wo.priority) }}</span></td>
              <td>{{ label(wo.status) }}</td>
              <td :class="{ 'overdue-text': wo.overdue }">{{ dueLabel(wo) }}</td>
              <td>
                <span v-if="wo.assignedTo">{{ wo.assignedTo }}</span>
                <template v-else-if="wo.allowedNextStatuses.includes('IN_PROGRESS')">
                  <label class="visually-hidden" :for="`tech-${wo.id}`">Technician for work order {{ wo.id }}</label>
                  <input :id="`tech-${wo.id}`" v-model="technicians[wo.id]" class="small-input" placeholder="Assign…" />
                </template>
                <span v-else class="muted">–</span>
              </td>
              <td class="actions">
                <button
                  v-for="next in wo.allowedNextStatuses"
                  :key="next"
                  type="button"
                  class="small-btn"
                  :class="{ secondary: next === 'CANCELLED' || next === 'OPEN' }"
                  :aria-label="`${actionLabel(next, wo.status)} work order ${wo.id}`"
                  @click="move(wo, next)"
                >
                  {{ actionLabel(next, wo.status) }}
                </button>
              </td>
            </tr>
            <tr v-if="workOrders.length === 0">
              <td colspan="7" class="muted">No work orders match.</td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  </div>
</template>
