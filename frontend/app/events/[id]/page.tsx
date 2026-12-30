'use client'

import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useParams } from 'next/navigation'
import Link from 'next/link'
import {
  AlertCircle,
  CheckCircle2,
  ClipboardCheck,
  Loader2,
  Plus,
  Sparkles,
  Trash2,
  XCircle,
} from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import SwipeForecastButton from '@/components/ui/swipe-forecast-button'
import { useAuth } from '@/components/auth-context'
import { addEventDishes, cancelEvent, getEvent, removeEventDish } from '@/lib/api/events'
import { listDishes } from '@/lib/api/dishes'
import { ApiClientError } from '@/lib/api/client'
import type { DishResponse, EventDetailResponse } from '@/lib/types/api'

export default function EventDetailPage() {
  const params = useParams<{ id: string }>()
  const eventId = Number(params.id)
  const { accessToken, signOut } = useAuth()

  const [event, setEvent] = useState<EventDetailResponse | null>(null)
  const [catalog, setCatalog] = useState<DishResponse[]>([])
  const [selectedDishIds, setSelectedDishIds] = useState<number[]>([])
  const [plannedQty, setPlannedQty] = useState('')
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  const loadData = useCallback(async () => {
    if (!accessToken || !Number.isInteger(eventId) || eventId <= 0) return
    setLoading(true)
    setError(null)
    try {
      const [ev, dishes] = await Promise.all([
        getEvent(accessToken, eventId, signOut),
        listDishes(accessToken, { active: true, onUnauthorized: signOut }),
      ])
      setEvent(ev)
      setCatalog(dishes)
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load event.')
    } finally {
      setLoading(false)
    }
  }, [accessToken, eventId, signOut])

  useEffect(() => {
    loadData()
  }, [loadData])

  const toggleDishSelection = (dishId: number) => {
    setSelectedDishIds((prev) =>
      prev.includes(dishId) ? prev.filter((id) => id !== dishId) : [...prev, dishId],
    )
  }

  const handleAddDishes = async (e: FormEvent) => {
    e.preventDefault()
    if (!accessToken || selectedDishIds.length === 0) return
    setBusy(true)
    setError(null)
    setSuccess(null)
    try {
      const qty = plannedQty ? Number(plannedQty) : undefined
      const response = await addEventDishes(
        accessToken,
        eventId,
        {
          dishes: selectedDishIds.map((dishId) => ({
            dishId,
            plannedPortionQty: qty,
          })),
        },
        signOut,
      )
      setEvent((prev) => {
        if (!prev) return prev
        const newItems = response.added.map((a) => ({
          eventDishId: a.eventDishId,
          dishId: a.dishId,
          dishName: dishNameById.get(a.dishId),
          unit: a.unit,
          plannedPortionQty: qty ?? null,
          servingStatus: a.servingStatus,
          unplanned: a.unplanned,
          addedAfterPrediction: a.addedAfterPrediction,
        }))
        return {
          ...prev,
          mainCourseDishes: [...prev.mainCourseDishes, ...newItems],
        }
      })
      const count = response.added.length
      setSelectedDishIds([])
      setPlannedQty('')
      setSuccess(`Attached ${count} ${count === 1 ? 'dish' : 'dishes'} to event.`)
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to attach dishes.')
    } finally {
      setBusy(false)
    }
  }

  const handleRemoveDish = async (eventDishId: number) => {
    if (!accessToken) return
    setBusy(true)
    setError(null)
    setSuccess(null)
    try {
      await removeEventDish(accessToken, eventId, eventDishId, signOut)
      setEvent((prev) =>
        prev
          ? {
              ...prev,
              mainCourseDishes: prev.mainCourseDishes.filter((d) => d.eventDishId !== eventDishId),
            }
          : prev,
      )
      setSuccess('Dish removed from event.')
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to remove dish.')
    } finally {
      setBusy(false)
    }
  }

  const handleCancelEvent = async () => {
    if (!accessToken) return
    setBusy(true)
    setError(null)
    try {
      await cancelEvent(accessToken, eventId, signOut)
      setSuccess('Event cancelled.')
      await loadData()
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to cancel event.')
    } finally {
      setBusy(false)
    }
  }

  const dishNameById = new Map(catalog.map((d) => [d.id, d.name]))

  return (
    <DashboardShell
      title={event ? event.name : loading ? 'Loading Event…' : 'Event Details'}
      subtitle={event ? `${event.eventDate} · ${event.expectedGuestCount} expected guests · ${event.status}` : 'Manage event details, dishes, forecasts, and feedback.'}
      actions={
        event && (
          <>
            <Link
              href={`/events/${eventId}/predictions`}
              style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
              className="inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold hover:opacity-92"
            >
              <Sparkles className="h-4 w-4" /> Review Before Forecast
            </Link>
            <Link
              href={`/events/${eventId}/feedback`}
              className="inline-flex items-center gap-2 rounded-xl border border-[#231a15]/15 bg-white px-4 py-2 text-sm font-semibold text-[#231a15] hover:bg-[#fdf8f2]"
            >
              <ClipboardCheck className="h-4 w-4" /> Feedback
            </Link>
            {event.status !== 'CANCELLED' && event.status !== 'COMPLETED' && (
              <button
                type="button"
                disabled={busy}
                onClick={handleCancelEvent}
                className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl border border-[#c84b31]/30 bg-[#fdf0ed] px-3.5 py-2 text-sm font-semibold text-[#9f3520] hover:bg-[#fae2dc]"
              >
                <XCircle className="h-4 w-4" /> Cancel
              </button>
            )}
          </>
        )
      }
    >
      {error && (
        <div role="alert" className="mb-5 flex items-start gap-2.5 rounded-2xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}
      {success && (
        <div role="status" className="mb-5 flex items-start gap-2.5 rounded-2xl border border-[#3f6b4b]/30 bg-[#eef7f0] px-4 py-3 text-sm text-[#244c2e]">
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{success}</span>
        </div>
      )}

      {loading ? (
        <div className="flex items-center justify-center py-16 text-sm text-[#68584e]">
          <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Loading event details…
        </div>
      ) : !event ? (
        <div className="rounded-2xl border border-dashed border-[#231a15]/20 bg-white p-8 text-center text-sm text-[#68584e]">
          Event not found or inaccessible for your organization.
        </div>
      ) : (
        <div className="space-y-6">
          <div className="grid gap-4 rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm sm:grid-cols-4">
            <div>
              <p className="text-xs text-[#68584e]">Event Type</p>
              <p className="mt-1 text-sm font-semibold text-[#231a15]">{event.eventType}</p>
            </div>
            <div>
              <p className="text-xs text-[#68584e]">Meal Type</p>
              <p className="mt-1 text-sm font-semibold text-[#231a15]">{event.mealType}</p>
            </div>
            <div>
              <p className="text-xs text-[#68584e]">Serving Style</p>
              <p className="mt-1 text-sm font-semibold text-[#231a15]">{event.servingStyle}</p>
            </div>
            <div>
              <p className="text-xs text-[#68584e]">Feedback Revision</p>
              <p className="mt-1 font-mono text-sm font-semibold text-[#231a15]">{event.feedbackRevision}</p>
            </div>
          </div>

          {/* Attach Dishes */}
          <section className="rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm">
            <h2 className="text-lg font-semibold text-[#231a15]">Main Course Dishes</h2>
            {catalog.length === 0 && (
              <p className="mt-2 rounded-xl border border-[#e59838]/30 bg-[#fdf8f2] px-3.5 py-2.5 text-xs text-[#68584e]">
                Your Dishes Catalog is empty, so there are no dishes to attach yet.{' '}
                <Link href="/dishes" style={{ color: '#c84b31' }} className="font-semibold hover:underline">
                  Add a dish in Dishes Catalog →
                </Link>
              </p>
            )}
            <form onSubmit={handleAddDishes} className="mt-4 space-y-3">
              {catalog.length > 0 && (() => {
                const attachedIds = new Set(event.mainCourseDishes.map((d) => d.dishId))
                const available = catalog.filter((d) => !attachedIds.has(d.id))
                return available.length === 0 ? (
                  <p className="rounded-xl bg-[#eef7f0] px-3.5 py-2.5 text-xs font-medium text-[#2d5a3f]">
                    All active catalog dishes are already attached to this event.
                  </p>
                ) : (
                  <div className="space-y-2.5">
                    <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                      <span className="font-semibold text-[#68584e]">
                        Select one or more dishes ({selectedDishIds.length} selected)
                      </span>
                      <div className="flex gap-2">
                        <button
                          type="button"
                          onClick={() => setSelectedDishIds(available.map((d) => d.id))}
                          className="cursor-pointer font-semibold text-[#c84b31] hover:underline"
                        >
                          Select all
                        </button>
                        {selectedDishIds.length > 0 && (
                          <button
                            type="button"
                            onClick={() => setSelectedDishIds([])}
                            className="cursor-pointer font-semibold text-[#68584e] hover:underline"
                          >
                            Clear
                          </button>
                        )}
                      </div>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {available.map((d) => {
                        const checked = selectedDishIds.includes(d.id)
                        return (
                          <button
                            key={d.id}
                            type="button"
                            onClick={() => toggleDishSelection(d.id)}
                            className={`inline-flex cursor-pointer items-center gap-1.5 rounded-xl border px-3 py-1.5 text-xs font-semibold transition ${
                              checked
                                ? 'border-[#c84b31] bg-[#fdf0ed] text-[#c84b31] shadow-xs'
                                : 'border-[#231a15]/15 bg-white text-[#231a15] hover:bg-[#fdf8f2]'
                            }`}
                          >
                            <span>{checked ? '✓' : '+'}</span>
                            <span>{d.name}</span>
                            <span className="font-mono text-[10px] opacity-70">{d.defaultUnit}</span>
                          </button>
                        )
                      })}
                    </div>
                  </div>
                )
              })()}

              <div className="flex flex-col gap-3 sm:flex-row">
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={plannedQty}
                  onChange={(e) => setPlannedQty(e.target.value)}
                  placeholder="Planned portion (optional, applies to selected)"
                  className="flex-1 rounded-xl border border-[#231a15]/15 px-3.5 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none"
                />
                <button
                  type="submit"
                  disabled={busy || selectedDishIds.length === 0}
                  style={{ color: '#ffffff', backgroundColor: '#231a15' }}
                  className="inline-flex cursor-pointer items-center justify-center gap-1.5 whitespace-nowrap rounded-xl px-5 py-2.5 text-sm font-semibold hover:opacity-90 disabled:cursor-not-allowed disabled:opacity-60"
                >
                  <Plus className="h-4 w-4" />
                  {selectedDishIds.length > 1 ? `Attach ${selectedDishIds.length} Dishes` : 'Attach'}
                </button>
              </div>
            </form>

            {event.mainCourseDishes.length === 0 ? (
              <p className="mt-5 text-sm text-[#68584e]">No dishes attached yet. Attach at least one dish before generating a forecast.</p>
            ) : (
              <div className="mt-5 overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead>
                    <tr className="border-b border-[#231a15]/10 text-xs uppercase tracking-wider text-[#68584e]">
                      <th className="py-2 pr-3">Dish</th>
                      <th className="py-2 pr-3">Unit</th>
                      <th className="py-2 pr-3">Status</th>
                      <th className="py-2 text-right">Remove</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#231a15]/8">
                    {event.mainCourseDishes.map((d) => (
                      <tr key={d.eventDishId}>
                        <td className="py-3 pr-3 font-semibold text-[#231a15]">
                          {d.dishName ?? dishNameById.get(d.dishId) ?? `Dish #${d.dishId}`}
                        </td>
                        <td className="py-3 pr-3 font-mono text-xs">{d.unit}</td>
                        <td className="py-3 pr-3 text-xs text-[#68584e]">{d.servingStatus}</td>
                        <td className="py-3 text-right">
                          <button
                            type="button"
                            disabled={busy}
                            onClick={() => handleRemoveDish(d.eventDishId)}
                            className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#231a15]/15 px-2.5 py-1 text-xs font-semibold text-[#9f3520] hover:bg-[#fdf0ed]"
                          >
                            <Trash2 className="h-3.5 w-3.5" /> Remove
                          </button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            <div className="mt-7 flex justify-center border-t border-[#231a15]/10 pt-6">
              <SwipeForecastButton href={`/events/${eventId}/predictions`} label="Review Before Forecast" />
            </div>
          </section>
        </div>
      )}
    </DashboardShell>
  )
}
