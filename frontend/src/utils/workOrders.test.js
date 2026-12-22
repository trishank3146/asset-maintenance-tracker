import { describe, expect, it } from 'vitest'
import { actionLabel, buildQuery, cleanPayload, daysUntil, dueLabel, label } from './workOrders.js'

const today = new Date(2026, 10, 23) // 23 Nov 2026 (months are 0-based)

describe('label', () => {
  it('turns enum names into readable text', () => {
    expect(label('IN_PROGRESS')).toBe('In progress')
    expect(label('HVAC')).toBe('Hvac')
    expect(label('')).toBe('')
  })
})

describe('actionLabel', () => {
  it('names each status change', () => {
    expect(actionLabel('IN_PROGRESS', 'OPEN')).toBe('Start work')
    expect(actionLabel('COMPLETED', 'IN_PROGRESS')).toBe('Complete')
    expect(actionLabel('CANCELLED', 'OPEN')).toBe('Cancel')
    expect(actionLabel('OPEN', 'IN_PROGRESS')).toBe('Back to queue')
  })
})

describe('daysUntil and dueLabel', () => {
  it('counts whole days', () => {
    expect(daysUntil('2026-11-23', today)).toBe(0)
    expect(daysUntil('2026-11-30', today)).toBe(7)
    expect(daysUntil('2026-11-20', today)).toBe(-3)
    expect(daysUntil('2027-01-01', today)).toBe(39)
  })

  it('describes active work orders', () => {
    expect(dueLabel({ status: 'OPEN', dueDate: '2026-11-23' }, today)).toBe('Due today')
    expect(dueLabel({ status: 'OPEN', dueDate: '2026-11-24' }, today)).toBe('Due in 1 day')
    expect(dueLabel({ status: 'IN_PROGRESS', dueDate: '2026-11-26' }, today)).toBe('Due in 3 days')
    expect(dueLabel({ status: 'OPEN', dueDate: '2026-11-22' }, today)).toBe('Overdue by 1 day')
    expect(dueLabel({ status: 'OPEN', dueDate: '2026-11-18' }, today)).toBe('Overdue by 5 days')
  })

  it('shows the final status for closed work orders', () => {
    expect(dueLabel({ status: 'COMPLETED', dueDate: '2026-11-01' }, today)).toBe('Completed')
    expect(dueLabel({ status: 'CANCELLED', dueDate: '2026-11-01' }, today)).toBe('Cancelled')
  })
})

describe('buildQuery and cleanPayload', () => {
  it('skips empty filters', () => {
    expect(buildQuery({})).toBe('')
    expect(buildQuery({ status: '', priority: 'HIGH', overdue: false })).toBe('?priority=HIGH')
    expect(buildQuery({ search: 'chiller 2', overdue: true })).toBe('?search=chiller+2&overdue=true')
  })

  it('removes empty optional fields', () => {
    expect(cleanPayload({ title: 'Fix', dueDate: '', assignedTo: null, assetId: 3 })).toEqual({ title: 'Fix', assetId: 3 })
  })
})
