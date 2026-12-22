// Pure helper functions (no Vue), covered by unit tests in workOrders.test.js.

export const ASSET_TYPES = ['HVAC', 'ELECTRICAL', 'PLUMBING', 'ELEVATOR', 'FIRE_SAFETY', 'IT_EQUIPMENT', 'VEHICLE', 'OTHER']
export const CRITICALITIES = ['LOW', 'MEDIUM', 'HIGH']
export const WORK_ORDER_TYPES = ['PREVENTIVE', 'CORRECTIVE', 'INSPECTION']
export const PRIORITIES = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW']
export const STATUSES = ['OPEN', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED']

/** Button text for moving a work order to the given status. */
export function actionLabel(nextStatus, currentStatus) {
  if (nextStatus === 'IN_PROGRESS') return 'Start work'
  if (nextStatus === 'COMPLETED') return 'Complete'
  if (nextStatus === 'CANCELLED') return 'Cancel'
  if (nextStatus === 'OPEN' && currentStatus === 'IN_PROGRESS') return 'Back to queue'
  return nextStatus
}

/** "HVAC" -> "Hvac", "IN_PROGRESS" -> "In progress" */
export function label(value) {
  if (!value) return ''
  const text = value.replace(/_/g, ' ').toLowerCase()
  return text.charAt(0).toUpperCase() + text.slice(1)
}

/** Whole days from today to the date (negative = in the past). Dates are YYYY-MM-DD strings. */
export function daysUntil(isoDate, today = new Date()) {
  const [y, m, d] = isoDate.split('-').map(Number)
  const due = Date.UTC(y, m - 1, d)
  const now = Date.UTC(today.getFullYear(), today.getMonth(), today.getDate())
  return Math.round((due - now) / 86_400_000)
}

/** Human-friendly due date text for a work order. */
export function dueLabel(workOrder, today = new Date()) {
  if (workOrder.status === 'COMPLETED' || workOrder.status === 'CANCELLED') return label(workOrder.status)
  const days = daysUntil(workOrder.dueDate, today)
  if (days < 0) return `Overdue by ${-days} day${days === -1 ? '' : 's'}`
  if (days === 0) return 'Due today'
  return `Due in ${days} day${days === 1 ? '' : 's'}`
}

/** Build "?a=1&b=2" from an object, skipping empty values. */
export function buildQuery(params = {}) {
  const entries = Object.entries(params).filter(([, v]) => v !== '' && v !== null && v !== undefined && v !== false)
  if (entries.length === 0) return ''
  return '?' + new URLSearchParams(entries.map(([k, v]) => [k, String(v)])).toString()
}

/** Remove empty optional fields before sending a form. */
export function cleanPayload(form) {
  return Object.fromEntries(Object.entries(form).filter(([, v]) => v !== '' && v !== null && v !== undefined))
}
