'use client'

import { useCallback, useEffect, useState } from 'react'
import { useParams } from 'next/navigation'
import Link from 'next/link'
import { AlertCircle, ArrowLeft, ClipboardCheck, FileDown, Loader2, Printer } from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import { useAuth } from '@/components/auth-context'
import { getEvent } from '@/lib/api/events'
import { listDishes } from '@/lib/api/dishes'
import { getLatestPrediction } from '@/lib/api/predictions'
import { ApiClientError } from '@/lib/api/client'
import { downloadForecastDoc, printForecastPdf } from '@/lib/forecast-export'
import type { EventDetailResponse, PredictionResponse } from '@/lib/types/api'

const ACCENT_COLORS = [
  '#c84b31',
  '#2d5a3f',
  '#9a6510',
  '#2c5482',
  '#5f3b80',
  '#9b3552',
] as const

export default function ForecastResultPage() {
  const params = useParams<{ id: string }>()
  const eventId = Number(params.id)
  const { accessToken, signOut } = useAuth()

  const [event, setEvent] = useState<EventDetailResponse | null>(null)
  const [dishNames, setDishNames] = useState<Record<number, string>>({})
  const [prediction, setPrediction] = useState<PredictionResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)

  const loadResult = useCallback(async () => {
    if (!accessToken || !Number.isInteger(eventId) || eventId <= 0) return
    setLoading(true)
    setError(null)
    try {
      const [ev, dishes, latest] = await Promise.all([
        getEvent(accessToken, eventId, signOut).catch(() => null),
        listDishes(accessToken, { onUnauthorized: signOut }).catch(() => []),
        getLatestPrediction(accessToken, eventId, signOut),
      ])
      if (ev) setEvent(ev)
      const nameMap: Record<number, string> = {}
      for (const d of dishes) nameMap[d.id] = d.name
      for (const d of ev?.mainCourseDishes ?? []) {
        if (d.dishName) nameMap[d.dishId] = d.dishName
      }
      setDishNames(nameMap)
      setPrediction(latest)
    } catch (err) {
      if (err instanceof ApiClientError && err.status === 404) {
        setPrediction(null)
      } else {
        setError(err instanceof ApiClientError ? err.message : 'Unable to load forecast result.')
      }
    } finally {
      setLoading(false)
    }
  }, [accessToken, eventId, signOut])

  useEffect(() => {
    loadResult()
  }, [loadResult])

  return (
    <DashboardShell
      title={event?.name ? `Forecast Result · ${event.name}` : 'Forecast Result'}
      subtitle={
        event
          ? `${event.eventDate} · ${event.expectedGuestCount} expected guests · ${event.mealType}`
          : 'Your dish-wise AI food consumption forecast.'
      }
      actions={
        <div className="flex flex-wrap items-center gap-2.5">
          <Link
            href={`/events/${eventId}/predictions`}
            className="inline-flex w-44 items-center justify-center gap-2 whitespace-nowrap rounded-xl border border-[#231a15]/15 bg-white px-4 py-2.5 text-sm font-semibold text-[#231a15] transition hover:bg-[#fdf8f2]"
          >
            <ArrowLeft className="h-4 w-4 shrink-0" /> Back to Review
          </Link>
          <Link
            href={`/events/${eventId}/feedback`}
            style={{ color: '#ffffff', backgroundColor: '#2d5a3f' }}
            className="inline-flex w-44 items-center justify-center gap-2 whitespace-nowrap rounded-xl px-4 py-2.5 text-sm font-semibold transition hover:opacity-92"
          >
            <ClipboardCheck className="h-4 w-4 shrink-0" /> Log Feedback
          </Link>
        </div>
      }
    >
      {error && (
        <div
          role="alert"
          className="mb-5 flex items-start gap-2.5 rounded-2xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {loading ? (
        <div className="flex items-center justify-center py-16 text-sm text-[#68584e]">
          <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Loading forecast result…
        </div>
      ) : !prediction ? (
        <div className="rounded-2xl border border-dashed border-[#231a15]/20 bg-white p-10 text-center">
          <p className="text-sm font-medium text-[#231a15]">No forecast found for this event yet.</p>
          <Link
            href={`/events/${eventId}/predictions`}
            style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
            className="mt-4 inline-flex items-center gap-2 rounded-xl px-5 py-2.5 text-sm font-semibold hover:opacity-92"
          >
            Go to Review Before Forecast
          </Link>
        </div>
      ) : (
        <div className="overflow-hidden rounded-3xl border border-[#231a15]/10 bg-white shadow-[0_12px_32px_rgba(35,26,21,0.06)]">
          {/* Card Toolbar with Export Actions */}
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#231a15]/10 bg-gradient-to-r from-[#fffaf6] to-[#fdf8f2] px-5 py-4 sm:px-7">
            <div>
              <p className="text-sm font-bold text-[#231a15]">
                Dish Prep Sheet ({prediction.items.length} {prediction.items.length === 1 ? 'dish' : 'dishes'})
              </p>
              <p className="text-xs text-[#68584e]">Export or print this forecast with the FoodWise header.</p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                onClick={() => printForecastPdf(event, prediction, dishNames)}
                className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2 text-xs font-semibold text-[#231a15] shadow-xs transition hover:border-[#c84b31]/40 hover:bg-[#fdf0ed]"
              >
                <Printer className="h-3.5 w-3.5 text-[#c84b31]" /> Print / PDF
              </button>
              <button
                type="button"
                onClick={() => downloadForecastDoc(event, prediction, dishNames)}
                className="inline-flex cursor-pointer items-center gap-1.5 rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2 text-xs font-semibold text-[#231a15] shadow-xs transition hover:border-[#2d5a3f]/40 hover:bg-[#eef7f0]"
              >
                <FileDown className="h-3.5 w-3.5 text-[#2d5a3f]" /> Download DOCX
              </button>
            </div>
          </div>

          <div className="hidden items-center justify-between border-b border-[#231a15]/10 bg-[#fdf8f2] px-6 py-3.5 text-xs font-bold uppercase tracking-[0.12em] text-[#68584e] sm:grid sm:grid-cols-[1fr_auto] sm:px-7 sm:text-sm">
            <span>Dish &amp; Planning Notes</span>
            <span>Estimated Quantity</span>
          </div>

          <div className="divide-y divide-[#231a15]/8">
            {prediction.items.map((item, idx) => {
              const accent = ACCENT_COLORS[idx % ACCENT_COLORS.length]
              return (
                <article
                  key={item.predictionItemId}
                  className="group flex flex-col gap-4 px-5 py-5 transition-colors duration-200 hover:bg-[#fdf8f2]/90 sm:flex-row sm:items-center sm:justify-between sm:gap-6 sm:px-7 sm:py-6"
                >
                  <div className="flex min-w-0 items-start gap-4">
                    <span
                      style={{
                        backgroundColor: `${accent}15`,
                        color: accent,
                      }}
                      className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl font-mono text-xs font-bold"
                    >
                      {String(idx + 1).padStart(2, '0')}
                    </span>

                    <div className="min-w-0">
                      <div className="flex flex-wrap items-center gap-2.5">
                        <h3
                          className="text-lg font-bold tracking-tight text-[#231a15] sm:text-xl"
                          style={{ fontFamily: 'var(--font-jakarta), system-ui, sans-serif' }}
                        >
                          {dishNames[item.dishId] ?? `Dish #${item.dishId}`}
                        </h3>
                        <span className="inline-flex items-center gap-1.5 rounded-full bg-[#fdf8f2] px-2.5 py-0.5 text-[11px] font-semibold uppercase tracking-wider text-[#68584e]">
                          <span
                            style={{ backgroundColor: accent }}
                            className="h-1.5 w-1.5 rounded-full"
                          />
                          {item.confidence}
                        </span>
                      </div>

                      <p className="mt-1.5 text-sm leading-relaxed text-[#53463e]">
                        {item.reasoning}
                      </p>

                      {item.assumptions?.length > 0 && (
                        <div className="mt-2.5 flex flex-wrap gap-1.5">
                          {item.assumptions.map((a, aIdx) => (
                            <span
                              key={aIdx}
                              className="rounded-lg border border-[#231a15]/10 bg-[#faf6f1] px-2.5 py-1 text-xs text-[#68584e]"
                            >
                              {a}
                            </span>
                          ))}
                        </div>
                      )}
                    </div>
                  </div>

                  <div className="flex shrink-0 items-baseline justify-end gap-1.5 pl-13 sm:flex-col sm:items-end sm:gap-0 sm:pl-0">
                    <span
                      style={{ color: accent }}
                      className="text-3xl font-bold leading-none tabular-nums sm:text-4xl"
                    >
                      {item.estimatedConsumption}
                    </span>
                    <span className="mt-1 text-xs font-bold uppercase tracking-[0.14em] text-[#8a796e]">
                      {item.unit}
                    </span>
                  </div>
                </article>
              )
            })}
          </div>
        </div>
      )}
    </DashboardShell>
  )
}
