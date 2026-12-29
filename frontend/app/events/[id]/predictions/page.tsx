'use client'

import { useCallback, useEffect, useState } from 'react'
import { useParams, useRouter } from 'next/navigation'
import Link from 'next/link'
import { AlertCircle, ArrowLeft, History, Loader2, Sparkles } from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import ForecastProgress from '@/components/predictions/forecast-progress'
import { useAuth } from '@/components/auth-context'
import { getEvent } from '@/lib/api/events'
import { listDishes } from '@/lib/api/dishes'
import { generatePrediction, getLatestPrediction } from '@/lib/api/predictions'
import { ApiClientError } from '@/lib/api/client'
import type { EventDetailResponse, PredictionResponse } from '@/lib/types/api'

const CARD_GRADIENTS = [
  {
    bg: 'linear-gradient(135deg, #fff5f2 0%, #fde8e1 100%)',
    border: '#f2c9bc',
    accent: '#c84b31',
  },
  {
    bg: 'linear-gradient(135deg, #f3f9f5 0%, #e1f0e6 100%)',
    border: '#bddbc7',
    accent: '#2d5a3f',
  },
  {
    bg: 'linear-gradient(135deg, #fffaf0 0%, #faedd2 100%)',
    border: '#ebd2a0',
    accent: '#9a6510',
  },
  {
    bg: 'linear-gradient(135deg, #f3f7fc 0%, #e2ebf6 100%)',
    border: '#c2d4ea',
    accent: '#2c5482',
  },
  {
    bg: 'linear-gradient(135deg, #f8f4fb 0%, #ece2f4 100%)',
    border: '#d6c3e6',
    accent: '#5f3b80',
  },
  {
    bg: 'linear-gradient(135deg, #fdf4f6 0%, #f6e1e7 100%)',
    border: '#e5bfc9',
    accent: '#9b3552',
  },
] as const

export default function EventPredictionsPage() {
  const router = useRouter()
  const params = useParams<{ id: string }>()
  const eventId = Number(params.id)
  const { accessToken, signOut } = useAuth()

  const [event, setEvent] = useState<EventDetailResponse | null>(null)
  const [dishNames, setDishNames] = useState<Record<number, string>>({})
  const [prediction, setPrediction] = useState<PredictionResponse | null>(null)
  const [pastForecasts, setPastForecasts] = useState<PredictionResponse[]>([])
  const [showPast, setShowPast] = useState(false)
  const [loading, setLoading] = useState(true)
  const [generating, setGenerating] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const storePastForecast = (item: PredictionResponse) => {
    setPastForecasts((prev) => {
      const merged = [item, ...prev.filter((p) => p.id !== item.id)].slice(0, 10)
      try {
        window.localStorage.setItem(`foodwise_past_forecasts_${eventId}`, JSON.stringify(merged))
      } catch {
        // Ignore storage errors
      }
      return merged
    })
  }

  const loadLatest = useCallback(async () => {
    if (!accessToken || !Number.isInteger(eventId) || eventId <= 0) return
    setLoading(true)
    setError(null)
    try {
      const [ev, dishes] = await Promise.all([
        getEvent(accessToken, eventId, signOut).catch(() => null),
        listDishes(accessToken, { onUnauthorized: signOut }).catch(() => []),
      ])
      if (ev) setEvent(ev)
      const nameMap: Record<number, string> = {}
      for (const d of dishes) {
        nameMap[d.id] = d.name
      }
      if (ev?.mainCourseDishes) {
        for (const d of ev.mainCourseDishes) {
          if (d.dishName) nameMap[d.dishId] = d.dishName
        }
      }
      setDishNames(nameMap)

      const latest = await getLatestPrediction(accessToken, eventId, signOut)
      setPrediction(latest)
      try {
        const raw = window.localStorage.getItem(`foodwise_past_forecasts_${eventId}`)
        const saved = raw ? (JSON.parse(raw) as PredictionResponse[]) : []
        const merged = [latest, ...saved.filter((p) => p.id !== latest.id)].slice(0, 10)
        setPastForecasts(merged)
      } catch {
        setPastForecasts([latest])
      }
    } catch (err) {
      if (err instanceof ApiClientError && err.status === 404) {
        setPrediction(null)
      } else {
        setError(err instanceof ApiClientError ? err.message : 'Unable to load latest prediction.')
      }
    } finally {
      setLoading(false)
    }
  }, [accessToken, eventId, signOut])

  useEffect(() => {
    loadLatest()
  }, [loadLatest])

  const handleGenerate = async () => {
    if (!accessToken) return
    setGenerating(true)
    setError(null)
    try {
      const created = await generatePrediction(accessToken, eventId, signOut)
      setPrediction(created)
      storePastForecast(created)
      router.push(`/events/${eventId}/predictions/result`)
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Prediction generation failed.')
      setGenerating(false)
    }
  }

  return (
    <DashboardShell
      title={event?.name ? `AI Forecast · ${event.name}` : 'AI Forecast'}
      subtitle="Generate a retrieval-augmented consumption forecast powered by Gemini and your organization's historical data."
      actions={
        <div className="flex flex-wrap items-center gap-2.5">
          <Link
            href={`/events/${eventId}`}
            className="inline-flex w-44 items-center justify-center gap-2 whitespace-nowrap rounded-xl border border-[#231a15]/15 bg-white px-4 py-2.5 text-sm font-semibold text-[#231a15] transition hover:bg-[#fdf8f2]"
          >
            <ArrowLeft className="h-4 w-4 shrink-0" /> Back to Event
          </Link>
          {pastForecasts.length > 0 && (
            <Link
              href={`/events/${eventId}/predictions/result`}
              className="inline-flex w-44 items-center justify-center gap-2 whitespace-nowrap rounded-xl border border-[#231a15]/15 bg-white px-4 py-2.5 text-sm font-semibold text-[#231a15] transition hover:bg-[#fdf8f2]"
            >
              <History className="h-4 w-4 shrink-0 text-[#c84b31]" />
              Past Forecasting
            </Link>
          )}
        </div>
      }
    >
      {error && (
        <div role="alert" className="mb-5 flex items-start gap-2.5 rounded-2xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {generating ? (
        <ForecastProgress />
      ) : loading ? (
        <div className="flex items-center justify-center py-16 text-sm text-[#68584e]">
          <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Loading forecast…
        </div>
      ) : (
        <div className="space-y-6">
          {/* Pre-Forecast Event Summary Review Card */}
          {event && (
            <section className="overflow-hidden rounded-3xl border border-[#231a15]/10 bg-white shadow-[0_14px_36px_rgba(35,26,21,0.06)]">
              {/* Warm Editorial Header */}
              <div
                style={{
                  background: 'linear-gradient(135deg, #fffaf6 0%, #fdeee6 100%)',
                }}
                className="flex flex-wrap items-center justify-between gap-3 border-b border-[#f0cfc0]/70 px-6 py-5 sm:px-7"
              >
                <div>
                  <h2
                    className="text-xl font-semibold text-[#231a15] sm:text-2xl"
                    style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
                  >
                    Event Summary Review
                  </h2>
                  <p className="mt-0.5 text-xs text-[#68584e] sm:text-sm">
                    Verify all details below before running the AI forecast.
                  </p>
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  {event.isFestivalOrHoliday && (
                    <span className="rounded-full border border-[#ebd09b] bg-[#fff5db] px-3 py-1 text-xs font-semibold text-[#8c5a0c]">
                      Festival / Holiday
                    </span>
                  )}
                  <span className="rounded-full border border-[#231a15]/12 bg-white px-3 py-1 text-xs font-semibold text-[#231a15] shadow-xs">
                    {event.status}
                  </span>
                </div>
              </div>

              <div className="space-y-6 p-6 sm:p-7">
                {/* 5 Core Stat Tiles */}
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
                  {[
                    { label: 'Date', value: event.eventDate },
                    { label: 'Guests', value: String(event.expectedGuestCount) },
                    { label: 'Event Type', value: event.eventType },
                    { label: 'Meal Type', value: event.mealType },
                    { label: 'Serving Style', value: event.servingStyle },
                  ].map((stat) => (
                    <div
                      key={stat.label}
                      className="rounded-2xl border border-[#231a15]/8 bg-[#fdfaf5] px-4 py-3"
                    >
                      <p className="text-[11px] font-bold uppercase tracking-wider text-[#8a796e]">
                        {stat.label}
                      </p>
                      <p className="mt-1 text-sm font-bold text-[#231a15] tabular-nums sm:text-[15px]">
                        {stat.value}
                      </p>
                    </div>
                  ))}
                </div>

                {/* Balanced 2-Column Body */}
                <div className="grid gap-5 lg:grid-cols-2">
                  {/* Other Category Counts */}
                  {event.plannedOtherCategoryCounts && (
                    <div className="rounded-2xl border border-[#b7dac5]/80 bg-[#f4fbf7] p-4 sm:p-5">
                      <p className="mb-3 text-[11px] font-bold uppercase tracking-wider text-[#2d5a3f]">
                        Other Category Counts
                      </p>
                      <div className="grid grid-cols-3 gap-2.5">
                        {[
                          ['Starters', event.plannedOtherCategoryCounts.starterCount],
                          ['Desserts', event.plannedOtherCategoryCounts.dessertCount],
                          ['Beverages', event.plannedOtherCategoryCounts.beverageCount],
                          ['Salads', event.plannedOtherCategoryCounts.saladCount],
                          ['Sides', event.plannedOtherCategoryCounts.accompanimentCount],
                          ['Other', event.plannedOtherCategoryCounts.otherCount],
                        ].map(([label, count]) => (
                          <div
                            key={label as string}
                            className="rounded-xl border border-[#b7dac5]/60 bg-white px-3 py-2 text-center"
                          >
                            <p className="text-lg font-extrabold leading-none text-[#2d5a3f] tabular-nums">
                              {count as number}
                            </p>
                            <p className="mt-1 text-[10px] font-semibold uppercase tracking-wide text-[#5a7364]">
                              {label as string}
                            </p>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {/* Attached Dishes */}
                  <div className="rounded-2xl border border-[#231a15]/10 bg-[#fdfaf5] p-4 sm:p-5">
                    <p className="mb-3 text-[11px] font-bold uppercase tracking-wider text-[#8a796e]">
                      Attached Main Course Dishes ({event.mainCourseDishes.length})
                    </p>
                    {event.mainCourseDishes.length === 0 ? (
                      <p className="text-xs text-[#9f3520]">
                        No dishes attached yet. Go back and attach at least one dish before generating a forecast.
                      </p>
                    ) : (
                      <div className="flex flex-wrap gap-2">
                        {event.mainCourseDishes.map((d) => (
                          <span
                            key={d.eventDishId}
                            className="inline-flex items-center gap-1.5 rounded-xl border border-[#231a15]/10 bg-white px-3 py-1.5 text-xs font-semibold text-[#231a15] shadow-xs"
                          >
                            {d.dishName ?? dishNames[d.dishId] ?? `Dish #${d.dishId}`}
                            <span className="rounded bg-[#fdf0ed] px-1.5 py-0.5 font-mono text-[10px] font-bold text-[#c84b31]">
                              {d.unit}
                            </span>
                          </span>
                        ))}
                      </div>
                    )}
                  </div>
                </div>

                {/* Notes Callout */}
                {event.notes && (
                  <div className="rounded-2xl border border-[#ebd09b] border-l-4 border-l-[#c98a22] bg-[#fffaf0] px-4 py-3 text-xs leading-relaxed text-[#53463e] sm:text-sm">
                    <strong className="font-semibold text-[#231a15]">Notes:</strong> {event.notes}
                  </div>
                )}

                {/* Footer Actions */}
                <div className="flex flex-col-reverse gap-3 border-t border-[#231a15]/10 pt-5 sm:flex-row sm:items-center sm:justify-end">
                  {pastForecasts.length > 0 && (
                    <Link
                      href={`/events/${eventId}/predictions/result`}
                      className="inline-flex items-center justify-center gap-2 rounded-xl border border-[#231a15]/15 bg-white px-5 py-3 text-sm font-semibold text-[#231a15] transition hover:bg-[#fdf8f2]"
                    >
                      <History className="h-4 w-4 text-[#c84b31]" />
                      {`View Past Forecasting (${pastForecasts.length})`}
                    </Link>
                  )}
                  <button
                    type="button"
                    disabled={generating}
                    onClick={handleGenerate}
                    style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
                    className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl px-6 py-3 text-sm font-semibold shadow-sm transition hover:opacity-92 disabled:opacity-60"
                  >
                    {generating ? <Loader2 className="h-4 w-4 animate-spin" /> : <Sparkles className="h-4 w-4" />}
                    {generating ? 'Generating…' : 'Generate Forecast'}
                  </button>
                </div>
              </div>
            </section>
          )}

          {!prediction ? (
            <div className="rounded-2xl border border-dashed border-[#231a15]/20 bg-white p-10 text-center">
              <p className="text-sm font-medium text-[#231a15]">No forecast generated for this event yet.</p>
              <p className="mt-1 text-xs text-[#68584e]">Review the summary above and click “Generate Forecast” to run the AI estimator.</p>
            </div>
          ) : !showPast ? (
            <div className="rounded-2xl border border-[#231a15]/10 bg-[#fdf8f2] px-5 py-4 text-center text-sm text-[#68584e]">
              A previous forecast is saved in <strong className="text-[#231a15]">Past Forecasting</strong>. Click{' '}
              <Link
                href={`/events/${eventId}/predictions/result`}
                style={{ color: '#c84b31' }}
                className="font-semibold hover:underline"
              >
                View Past Forecasting
              </Link>{' '}
              to view it.
            </div>
          ) : (
            <div className="overflow-hidden rounded-3xl border border-[#231a15]/10 bg-white shadow-[0_12px_32px_rgba(35,26,21,0.06)]">
            <div className="hidden items-center justify-between border-b border-[#231a15]/10 bg-[#fdf8f2] px-6 py-3 text-[11px] font-bold uppercase tracking-[0.14em] text-[#8a796e] sm:grid sm:grid-cols-[1fr_auto]">
              <span>Dish &amp; Planning Notes</span>
              <span>Estimated Quantity</span>
            </div>

            <div className="divide-y divide-[#231a15]/8">
              {prediction.items.map((item, idx) => {
                const theme = CARD_GRADIENTS[idx % CARD_GRADIENTS.length]
                return (
                  <article
                    key={item.predictionItemId}
                    className="group flex flex-col gap-4 px-5 py-5 transition-colors duration-200 hover:bg-[#fdf8f2]/90 sm:flex-row sm:items-center sm:justify-between sm:gap-6 sm:px-7 sm:py-6"
                  >
                    <div className="flex min-w-0 items-start gap-4">
                      <span
                        style={{
                          backgroundColor: `${theme.accent}15`,
                          color: theme.accent,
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
                              style={{ backgroundColor: theme.accent }}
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
                        style={{ color: theme.accent }}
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
        </div>
      )}
    </DashboardShell>
  )
}
