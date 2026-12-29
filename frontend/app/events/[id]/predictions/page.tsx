'use client'

import { useCallback, useEffect, useState } from 'react'
import { useParams } from 'next/navigation'
import Link from 'next/link'
import { AlertCircle, ArrowLeft, Loader2, Sparkles } from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import ForecastProgress from '@/components/predictions/forecast-progress'
import { useAuth } from '@/components/auth-context'
import { getEvent } from '@/lib/api/events'
import { listDishes } from '@/lib/api/dishes'
import { generatePrediction, getLatestPrediction } from '@/lib/api/predictions'
import { ApiClientError } from '@/lib/api/client'
import type { PredictionResponse } from '@/lib/types/api'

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
  const params = useParams<{ id: string }>()
  const eventId = Number(params.id)
  const { accessToken, signOut } = useAuth()

  const [eventName, setEventName] = useState<string | null>(null)
  const [dishNames, setDishNames] = useState<Record<number, string>>({})
  const [prediction, setPrediction] = useState<PredictionResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [generating, setGenerating] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadLatest = useCallback(async () => {
    if (!accessToken || !Number.isInteger(eventId) || eventId <= 0) return
    setLoading(true)
    setError(null)
    try {
      const [ev, dishes] = await Promise.all([
        getEvent(accessToken, eventId, signOut).catch(() => null),
        listDishes(accessToken, { onUnauthorized: signOut }).catch(() => []),
      ])
      if (ev?.name) setEventName(ev.name)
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
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Prediction generation failed.')
    } finally {
      setGenerating(false)
    }
  }

  return (
    <DashboardShell
      title={
        loading ? (
          <>
            AI Forecast ·{' '}
            <span
              aria-label="Loading event"
              className="inline-block h-8 w-44 animate-pulse rounded-xl bg-[#231a15]/10 align-middle"
            />
          </>
        ) : eventName ? (
          `AI Forecast · ${eventName}`
        ) : error ? (
          'AI Forecast · Unable to load event'
        ) : (
          'AI Forecast · Event not found'
        )
      }
      subtitle={
        loading
          ? 'Loading event forecast…'
          : "Generate a retrieval-augmented consumption forecast powered by Gemini and your organization's historical data."
      }
      actions={
        <>
          <Link
            href={`/events/${eventId}`}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2 text-sm font-semibold text-[#231a15] hover:bg-[#fdf8f2]"
          >
            <ArrowLeft className="h-4 w-4" /> Back to Event
          </Link>
          <button
            type="button"
            disabled={generating}
            onClick={handleGenerate}
            style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
            className="inline-flex cursor-pointer items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold hover:opacity-92 disabled:opacity-60"
          >
            {generating ? <Loader2 className="h-4 w-4 animate-spin" /> : <Sparkles className="h-4 w-4" />}
            {generating ? 'Generating (~15s)…' : 'Generate Forecast'}
          </button>
        </>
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
      ) : !prediction ? (
        <div className="rounded-2xl border border-dashed border-[#231a15]/20 bg-white p-10 text-center">
          <p className="text-sm font-medium text-[#231a15]">No forecast generated for this event yet.</p>
          <p className="mt-1 text-xs text-[#68584e]">Click “Generate Forecast” to run the AI estimator (timeout ~15s).</p>
        </div>
      ) : (
        <div className="space-y-6">
          <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
            {prediction.items.map((item, idx) => {
              const theme = CARD_GRADIENTS[idx % CARD_GRADIENTS.length]
              return (
                <article
                  key={item.predictionItemId}
                  style={{
                    background: theme.bg,
                    borderColor: theme.border,
                    borderTopColor: theme.accent,
                  }}
                  className="flex min-h-[290px] flex-col justify-between rounded-3xl border border-t-4 p-6 shadow-sm transition-all duration-200 hover:-translate-y-1 hover:brightness-105 hover:saturate-150 hover:shadow-lg"
                >
                  <div>
                    {/* Top badges */}
                    <div className="mb-4 flex items-center justify-between gap-2">
                      <span
                        style={{ color: theme.accent, backgroundColor: 'rgba(255,255,255,0.78)' }}
                        className="rounded-full px-2.5 py-1 font-mono text-xs font-bold tracking-wider shadow-xs"
                      >
                        {String(idx + 1).padStart(2, '0')}
                      </span>
                      <span
                        style={{ color: '#231a15', backgroundColor: 'rgba(255,255,255,0.78)' }}
                        className="rounded-full px-2.5 py-1 text-[11px] font-semibold uppercase tracking-wider"
                      >
                        {item.confidence}
                      </span>
                    </div>

                    {/* Dish Name */}
                    <h3
                      className="text-xl font-semibold leading-snug text-[#231a15]"
                      style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
                    >
                      {dishNames[item.dishId] ?? `Dish #${item.dishId}`}
                    </h3>

                    {/* Highlighted Quantity Box */}
                    <div
                      style={{
                        backgroundColor: 'rgba(255,255,255,0.85)',
                        borderColor: theme.border,
                      }}
                      className="mt-4 inline-flex items-baseline gap-2 rounded-2xl border px-4 py-2.5 shadow-xs"
                    >
                      <span
                        style={{ color: theme.accent }}
                        className="text-3xl font-extrabold leading-none tabular-nums sm:text-4xl"
                      >
                        {item.estimatedConsumption}
                      </span>
                      <span className="text-xs font-bold uppercase tracking-wider text-[#53463e]">
                        {item.unit}
                      </span>
                    </div>

                    {/* Reasoning */}
                    <p className="mt-4 text-sm leading-relaxed text-[#3d322b]">{item.reasoning}</p>
                  </div>

                  {/* Assumptions Footer */}
                  {item.assumptions?.length > 0 && (
                    <ul
                      style={{ borderColor: theme.border }}
                      className="mt-5 list-disc space-y-1 border-t pt-3.5 pl-4 text-xs leading-relaxed text-[#53463e] sm:text-[13px]"
                    >
                      {item.assumptions.map((a, aIdx) => (
                        <li key={aIdx}>{a}</li>
                      ))}
                    </ul>
                  )}
                </article>
              )
            })}
          </div>
        </div>
      )}
    </DashboardShell>
  )
}
