'use client'

import { useEffect, useState } from 'react'
import { Check, Loader2, Sparkles } from 'lucide-react'

const STAGES = [
  {
    title: 'Initializing FoodWise AI',
    description: 'Preparing the retrieval-augmented forecasting engine…',
    durationMs: 2600,
  },
  {
    title: 'Fetching Event Data',
    description: 'Loading guest count, meal type, serving style, and attached dishes…',
    durationMs: 3000,
  },
  {
    title: 'Analyzing Historical Patterns',
    description: 'Reviewing your organization’s past consumption records for context…',
    durationMs: 3200,
  },
  {
    title: 'Planning Food Quantity Preparation',
    description: 'Calculating balanced, dish-wise portions to reduce waste…',
    durationMs: 3600,
  },
  {
    title: 'Finalizing Forecast',
    description: 'Validating estimates and preparing your kitchen plan…',
    durationMs: 3000,
  },
] as const

export default function ForecastProgress() {
  const [activeIndex, setActiveIndex] = useState(0)

  useEffect(() => {
    let elapsed = 0
    const timers: ReturnType<typeof setTimeout>[] = []

    for (let i = 0; i < STAGES.length - 1; i++) {
      elapsed += STAGES[i].durationMs
      const nextIdx = i + 1
      timers.push(setTimeout(() => setActiveIndex(nextIdx), elapsed))
    }

    return () => {
      for (const t of timers) clearTimeout(t)
    }
  }, [])

  return (
    <div
      style={{
        background: 'linear-gradient(135deg, #fffaf6 0%, #fdeee6 50%, #f3faf6 100%)',
        borderColor: '#eccdbf',
      }}
      className="mx-auto max-w-2xl rounded-3xl border p-6 shadow-md sm:p-8"
      role="status"
      aria-live="polite"
    >
      <div className="mb-7 flex items-center gap-3">
        <div
          style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
          className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl shadow-sm"
        >
          <Sparkles className="h-5 w-5 animate-pulse" />
        </div>
        <div>
          <h2
            className="text-xl font-semibold text-[#231a15] sm:text-2xl"
            style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
          >
            Analyzing Your Event
          </h2>
          <p className="text-xs text-[#68584e] sm:text-sm">
            Please wait while FoodWise prepares your tailored forecast (~15s).
          </p>
        </div>
      </div>

      <ol className="relative space-y-0">
        {STAGES.map((stage, idx) => {
          const isDone = idx < activeIndex
          const isActive = idx === activeIndex
          const isLast = idx === STAGES.length - 1

          return (
            <li key={stage.title} className="relative flex gap-4 pb-6 last:pb-0">
              {!isLast && (
                <span
                  aria-hidden="true"
                  style={{
                    backgroundColor: isDone ? '#2d5a3f' : 'rgba(35,26,21,0.14)',
                  }}
                  className="absolute left-[15px] top-8 bottom-0 w-0.5 transition-colors duration-500"
                />
              )}

              <div
                style={{
                  backgroundColor: isDone ? '#2d5a3f' : isActive ? '#c84b31' : '#ffffff',
                  color: isDone || isActive ? '#ffffff' : '#9a8b82',
                  borderColor: isDone ? '#2d5a3f' : isActive ? '#c84b31' : 'rgba(35,26,21,0.18)',
                }}
                className={`relative z-10 flex h-8 w-8 shrink-0 items-center justify-center rounded-full border-2 transition-all duration-300 ${
                  isActive ? 'scale-110 shadow-[0_0_0_5px_rgba(200,75,49,0.16)]' : ''
                }`}
              >
                {isDone ? (
                  <Check className="h-4 w-4" />
                ) : isActive ? (
                  <Loader2 className="h-4 w-4 animate-spin" />
                ) : (
                  <span className="text-xs font-bold">{idx + 1}</span>
                )}
              </div>

              <div className={`min-w-0 pt-0.5 transition-opacity duration-300 ${isDone || isActive ? 'opacity-100' : 'opacity-50'}`}>
                <p className={`text-sm font-semibold sm:text-base ${isActive ? 'text-[#c84b31]' : 'text-[#231a15]'}`}>
                  {stage.title}
                </p>
                <p className="mt-0.5 text-xs leading-relaxed text-[#53463e] sm:text-sm">
                  {stage.description}
                </p>
              </div>
            </li>
          )
        })}
      </ol>
    </div>
  )
}
