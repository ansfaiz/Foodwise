// Lightweight browser-side tracker for event IDs created/opened by the user,
// since the backend does not currently expose GET /api/events.

import type { EventStatus } from '@/lib/types/api'

export interface TrackedEventSummary {
  id: number
  name: string
  eventDate: string
  expectedGuestCount: number
  status: EventStatus
}

function storageKey(orgId: number): string {
  return `foodwise_recent_events_${orgId}`
}

export function loadTrackedEvents(orgId: number): TrackedEventSummary[] {
  if (typeof window === 'undefined') return []
  try {
    const raw = window.localStorage.getItem(storageKey(orgId))
    if (!raw) return []
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed : []
  } catch {
    return []
  }
}

export function saveTrackedEvent(orgId: number, item: TrackedEventSummary): TrackedEventSummary[] {
  if (typeof window === 'undefined') return []
  const existing = loadTrackedEvents(orgId).filter((e) => e.id !== item.id)
  const next = [item, ...existing].slice(0, 30)
  try {
    window.localStorage.setItem(storageKey(orgId), JSON.stringify(next))
  } catch {
    // Ignore storage quota errors
  }
  return next
}
