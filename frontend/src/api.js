// Thin wrapper around fetch for the Spring Boot REST API.
import { buildQuery } from './utils/workOrders.js'

async function request(path, options = {}) {
  const res = await fetch(`/api${path}`, {
    headers: { 'Content-Type': 'application/json' },
    ...options,
  })
  if (res.status === 204) return null
  const body = await res.json().catch(() => ({}))
  if (!res.ok) {
    const error = new Error(body.message || `Request failed (${res.status})`)
    error.fieldErrors = body.fieldErrors || {}
    throw error
  }
  return body
}

export const api = {
  listAssets: (filters) => request(`/assets${buildQuery(filters)}`),
  createAsset: (asset) => request('/assets', { method: 'POST', body: JSON.stringify(asset) }),
  updateAsset: (id, asset) => request(`/assets/${id}`, { method: 'PUT', body: JSON.stringify(asset) }),
  deleteAsset: (id) => request(`/assets/${id}`, { method: 'DELETE' }),

  listWorkOrders: (filters) => request(`/work-orders${buildQuery(filters)}`),
  createWorkOrder: (workOrder) => request('/work-orders', { method: 'POST', body: JSON.stringify(workOrder) }),
  changeStatus: (id, status, assignedTo) =>
    request(`/work-orders/${id}/status`, { method: 'PATCH', body: JSON.stringify({ status, assignedTo }) }),

  summary: () => request('/reports/summary'),
}
