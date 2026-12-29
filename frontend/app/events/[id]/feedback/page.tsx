'use client'

import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { useParams } from 'next/navigation'
import Link from 'next/link'
import { AlertCircle, ArrowLeft, CheckCircle2, Loader2, Save } from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import { useAuth } from '@/components/auth-context'
import { getEvent } from '@/lib/api/events'
import { listDishes } from '@/lib/api/dishes'
import { getFeedback, submitFeedback } from '@/lib/api/feedback'
import { ApiClientError } from '@/lib/api/client'
import type { FeedbackResponse } from '@/lib/types/api'

interface DishOutcomeDraft {
  eventDishId: number
  dishLabel: string
  unit: string
  preparedQuantity: string
  actualConsumedQuantity: string
  leftoverQuantity: string
  outcomeNotes: string
}

export default function EventFeedbackPage() {
  const params = useParams<{ id: string }>()
  const eventId = Number(params.id)
  const { accessToken, signOut } = useAuth()

  const [eventName, setEventName] = useState<string | null>(null)
  const [feedback, setFeedback] = useState<FeedbackResponse | null>(null)
  const [actualGuestCount, setActualGuestCount] = useState('')
  const [feedbackNotes, setFeedbackNotes] = useState('')
  const [drafts, setDrafts] = useState<DishOutcomeDraft[]>([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  const loadFeedback = useCallback(async () => {
    if (!accessToken || !Number.isInteger(eventId) || eventId <= 0) return
    setLoading(true)
    setError(null)
    try {
      const [ev, dishes, data] = await Promise.all([
        getEvent(accessToken, eventId, signOut).catch(() => null),
        listDishes(accessToken, { onUnauthorized: signOut }).catch(() => []),
        getFeedback(accessToken, eventId, signOut),
      ])
      if (ev?.name) setEventName(ev.name)

      const dishNameById: Record<number, string> = {}
      for (const d of dishes) dishNameById[d.id] = d.name
      const dishNameByEventDishId: Record<number, string> = {}
      for (const ed of ev?.mainCourseDishes ?? []) {
        dishNameByEventDishId[ed.eventDishId] = ed.dishName ?? dishNameById[ed.dishId] ?? `Dish #${ed.dishId}`
      }

      setFeedback(data)
      setActualGuestCount(data.actualGuestCount != null ? String(data.actualGuestCount) : '')
      setFeedbackNotes(data.feedbackNotes ?? '')
      setDrafts(
        (data.dishOutcomes ?? []).map((o) => ({
          eventDishId: o.eventDishId,
          dishLabel:
            o.dishName ??
            dishNameByEventDishId[o.eventDishId] ??
            (o.dishId != null ? dishNameById[o.dishId] : undefined) ??
            `Dish #${o.eventDishId}`,
          unit: o.unit,
          preparedQuantity: o.preparedQuantity != null ? String(o.preparedQuantity) : '',
          actualConsumedQuantity: o.actualConsumedQuantity != null ? String(o.actualConsumedQuantity) : '',
          leftoverQuantity: o.leftoverQuantity != null ? String(o.leftoverQuantity) : '',
          outcomeNotes: o.outcomeNotes ?? '',
        })),
      )
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load feedback.')
    } finally {
      setLoading(false)
    }
  }, [accessToken, eventId, signOut])

  useEffect(() => {
    loadFeedback()
  }, [loadFeedback])

  const updateDraft = (idx: number, field: keyof DishOutcomeDraft, value: string) => {
    setDrafts((prev) => prev.map((d, i) => (i === idx ? { ...d, [field]: value } : d)))
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!accessToken || !feedback) return
    setSaving(true)
    setError(null)
    setSuccess(null)
    try {
      const updated = await submitFeedback(
        accessToken,
        eventId,
        {
          expectedFeedbackRevision: feedback.feedbackRevision,
          actualGuestCount: actualGuestCount ? Number(actualGuestCount) : null,
          feedbackNotes: feedbackNotes.trim() || null,
          dishOutcomes: drafts.map((d) => ({
            eventDishId: d.eventDishId,
            preparedQuantity: d.preparedQuantity ? Number(d.preparedQuantity) : null,
            actualConsumedQuantity: d.actualConsumedQuantity ? Number(d.actualConsumedQuantity) : null,
            leftoverQuantity: d.leftoverQuantity ? Number(d.leftoverQuantity) : null,
            outcomeNotes: d.outcomeNotes.trim() || null,
          })),
        },
        signOut,
      )
      setFeedback(updated)
      setSuccess(`Feedback saved (revision ${updated.feedbackRevision}). Historical records updated.`)
    } catch (err) {
      if (err instanceof ApiClientError && err.code === 'FEEDBACK_REVISION_CONFLICT') {
        setError('This feedback was updated elsewhere. Reload the latest revision and submit again.')
      } else {
        setError(err instanceof ApiClientError ? err.message : 'Unable to save feedback.')
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <DashboardShell
      title={
        loading ? (
          <>
            Post-Event Feedback ·{' '}
            <span
              aria-label="Loading event"
              className="inline-block h-8 w-44 animate-pulse rounded-xl bg-[#231a15]/10 align-middle"
            />
          </>
        ) : eventName ? (
          `Post-Event Feedback · ${eventName}`
        ) : error ? (
          'Post-Event Feedback · Unable to load event'
        ) : (
          'Post-Event Feedback · Event not found'
        )
      }
      subtitle={
        loading
          ? 'Loading event feedback…'
          : 'Record actual guest turnout and dish consumption to improve future AI forecasts.'
      }
      actions={
        <Link
          href={`/events/${eventId}`}
          className="inline-flex items-center gap-1.5 rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2 text-sm font-semibold text-[#231a15] hover:bg-[#fdf8f2]"
        >
          <ArrowLeft className="h-4 w-4" /> Back to Event
        </Link>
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
          <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Loading feedback…
        </div>
      ) : !feedback ? null : (
        <form onSubmit={handleSubmit} className="space-y-6 rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#231a15]/10 pb-4 text-xs text-[#68584e]">
            <span>Optimistic lock revision: <strong className="font-mono text-[#231a15]">{feedback.feedbackRevision}</strong></span>
            <span>Status: <strong className="text-[#231a15]">{feedback.status}</strong></span>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#231a15]">Actual Guest Count</label>
              <input
                type="number"
                min={0}
                value={actualGuestCount}
                onChange={(e) => setActualGuestCount(e.target.value)}
                className="w-full rounded-xl border border-[#231a15]/15 px-3.5 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none"
              />
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#231a15]">Feedback Notes</label>
              <input
                maxLength={1000}
                value={feedbackNotes}
                onChange={(e) => setFeedbackNotes(e.target.value)}
                placeholder="Observations from service"
                className="w-full rounded-xl border border-[#231a15]/15 px-3.5 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none"
              />
            </div>
          </div>

          <div className="space-y-3">
            <h2 className="text-sm font-semibold text-[#231a15]">Dish Outcomes</h2>
            {drafts.length === 0 ? (
              <p className="text-xs text-[#68584e]">No attached dishes found on this event.</p>
            ) : (
              drafts.map((d, idx) => (
                <div key={d.eventDishId} className="grid gap-3 rounded-xl border border-[#231a15]/10 bg-[#fdf8f2] p-4 sm:grid-cols-4">
                  <div>
                    <p className="text-xs font-semibold text-[#231a15]">{d.dishLabel}</p>
                    <p className="font-mono text-[11px] text-[#68584e]">Unit: {d.unit}</p>
                  </div>
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    value={d.preparedQuantity}
                    onChange={(e) => updateDraft(idx, 'preparedQuantity', e.target.value)}
                    placeholder="Prepared"
                    className="rounded-lg border border-[#231a15]/15 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    value={d.actualConsumedQuantity}
                    onChange={(e) => updateDraft(idx, 'actualConsumedQuantity', e.target.value)}
                    placeholder="Consumed"
                    className="rounded-lg border border-[#231a15]/15 bg-white px-3 py-2 text-xs"
                  />
                  <input
                    type="number"
                    min="0"
                    step="0.01"
                    value={d.leftoverQuantity}
                    onChange={(e) => updateDraft(idx, 'leftoverQuantity', e.target.value)}
                    placeholder="Leftover"
                    className="rounded-lg border border-[#231a15]/15 bg-white px-3 py-2 text-xs"
                  />
                </div>
              ))
            )}
          </div>

          <button
            type="submit"
            disabled={saving}
            style={{ color: '#ffffff', backgroundColor: '#2d5a3f' }}
            className="inline-flex cursor-pointer items-center gap-2 rounded-xl px-5 py-2.5 text-sm font-semibold hover:opacity-92 disabled:opacity-60"
          >
            {saving ? <Loader2 className="h-4 w-4 animate-spin" /> : <Save className="h-4 w-4" />}
            Save Feedback
          </button>
        </form>
      )}
    </DashboardShell>
  )
}
