'use client'

import { useState, type FormEvent } from 'react'
import { useRouter } from 'next/navigation'
import {
  AlertCircle,
  ArrowRight,
  CalendarDays,
  FileText,
  Layers,
  Loader2,
  Users,
} from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import { useAuth } from '@/components/auth-context'
import { createEvent } from '@/lib/api/events'
import { ApiClientError } from '@/lib/api/client'
import { saveTrackedEvent } from '@/lib/event-store'
import type { EventType, MealType, ServingStyle } from '@/lib/types/api'

const EVENT_TYPES: EventType[] = [
  'WEDDING',
  'RECEPTION',
  'CORPORATE',
  'BIRTHDAY',
  'FESTIVAL',
  'CONFERENCE',
  'COMMUNITY_FEAST',
  'OTHER',
]
const MEAL_TYPES: MealType[] = ['BREAKFAST', 'LUNCH', 'DINNER', 'SNACKS', 'HIGH_TEA', 'ALL_DAY']
const SERVING_STYLES: ServingStyle[] = ['BUFFET', 'PLATED', 'FAMILY_STYLE', 'LIVE_COUNTER', 'PACKED', 'MIXED']

const formatEnum = (value: string) =>
  value
    .toLowerCase()
    .split('_')
    .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
    .join(' ')

export default function NewEventPage() {
  const router = useRouter()
  const { accessToken, user, signOut } = useAuth()
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const [name, setName] = useState('')
  const [eventDate, setEventDate] = useState('')
  const [eventType, setEventType] = useState<EventType>('WEDDING')
  const [mealType, setMealType] = useState<MealType>('DINNER')
  const [servingStyle, setServingStyle] = useState<ServingStyle>('BUFFET')
  const [isFestivalOrHoliday, setIsFestivalOrHoliday] = useState(false)
  const [expectedGuestCount, setExpectedGuestCount] = useState('150')
  const [notes, setNotes] = useState('')

  const [starterCount, setStarterCount] = useState('2')
  const [dessertCount, setDessertCount] = useState('1')
  const [beverageCount, setBeverageCount] = useState('2')
  const [saladCount, setSaladCount] = useState('1')
  const [accompanimentCount, setAccompanimentCount] = useState('2')
  const [otherCount, setOtherCount] = useState('0')

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (!accessToken || !user) return
    setError(null)
    setSubmitting(true)
    try {
      const created = await createEvent(
        accessToken,
        {
          name: name.trim(),
          eventDate,
          eventType,
          mealType,
          servingStyle,
          isFestivalOrHoliday,
          expectedGuestCount: Number(expectedGuestCount),
          notes: notes.trim() || undefined,
          plannedOtherCategoryCounts: {
            starterCount: Number(starterCount) || 0,
            dessertCount: Number(dessertCount) || 0,
            beverageCount: Number(beverageCount) || 0,
            saladCount: Number(saladCount) || 0,
            accompanimentCount: Number(accompanimentCount) || 0,
            otherCount: Number(otherCount) || 0,
          },
        },
        signOut,
      )
      saveTrackedEvent(user.organizationId, {
        id: created.id,
        name: created.name,
        eventDate: created.eventDate,
        expectedGuestCount: created.expectedGuestCount,
        status: created.status,
      })
      router.push(`/events/${created.id}`)
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to create event.')
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <DashboardShell
      title="Create Event"
      subtitle="Define event details, expected guests, and category counts. You can attach Main Course dishes on the next screen."
    >
      {error && (
        <div
          role="alert"
          className="mb-6 flex items-start gap-2.5 rounded-2xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <form onSubmit={handleSubmit} className="max-w-4xl space-y-6">
        {/* Card 1: Event Details */}
        <section
          style={{
            background: 'linear-gradient(135deg, #fffaf6 0%, #fdeee6 100%)',
            borderColor: '#f0cfc0',
            borderLeftColor: '#c84b31',
          }}
          className="rounded-2xl border border-l-4 p-6 shadow-sm sm:p-7"
        >
          <div className="mb-5 flex items-center gap-3">
            <div
              style={{ color: '#c84b31', backgroundColor: '#fff5f2' }}
              className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#f0c4b6]"
            >
              <CalendarDays className="h-5 w-5" />
            </div>
            <div>
              <h2
                className="text-xl font-semibold text-[#231a15]"
                style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
              >
                Event Details
              </h2>
              <p className="text-xs text-[#68584e]">Basic schedule, guest count, and service format.</p>
            </div>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label className="mb-1.5 block text-sm font-semibold text-[#231a15]">Event Name *</label>
              <input
                required
                maxLength={160}
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="e.g. Saturday Evening Reception"
                className="w-full rounded-xl border border-[#231a15]/15 bg-white px-4 py-3 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-sm font-semibold text-[#231a15]">Event Date *</label>
              <input
                required
                type="date"
                value={eventDate}
                onChange={(e) => setEventDate(e.target.value)}
                className="w-full rounded-xl border border-[#231a15]/15 bg-white px-4 py-3 text-sm text-[#231a15] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
              />
            </div>

            <div>
              <label className="mb-1.5 block text-sm font-semibold text-[#231a15]">Expected Guests *</label>
              <div className="relative">
                <Users className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#68584e]" />
                <input
                  required
                  type="number"
                  min={1}
                  value={expectedGuestCount}
                  onChange={(e) => setExpectedGuestCount(e.target.value)}
                  className="w-full rounded-xl border border-[#231a15]/15 bg-white py-3 pl-10 pr-4 text-sm text-[#231a15] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
                />
              </div>
            </div>

            <div>
              <label className="mb-1.5 block text-sm font-semibold text-[#231a15]">Event Type *</label>
              <select
                value={eventType}
                onChange={(e) => setEventType(e.target.value as EventType)}
                className="w-full rounded-xl border border-[#231a15]/15 bg-white px-4 py-3 text-sm text-[#231a15] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
              >
                {EVENT_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {formatEnum(t)}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1.5 block text-sm font-semibold text-[#231a15]">Meal Type *</label>
              <select
                value={mealType}
                onChange={(e) => setMealType(e.target.value as MealType)}
                className="w-full rounded-xl border border-[#231a15]/15 bg-white px-4 py-3 text-sm text-[#231a15] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
              >
                {MEAL_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {formatEnum(t)}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="mb-1.5 block text-sm font-semibold text-[#231a15]">Serving Style *</label>
              <select
                value={servingStyle}
                onChange={(e) => setServingStyle(e.target.value as ServingStyle)}
                className="w-full rounded-xl border border-[#231a15]/15 bg-white px-4 py-3 text-sm text-[#231a15] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
              >
                {SERVING_STYLES.map((s) => (
                  <option key={s} value={s}>
                    {formatEnum(s)}
                  </option>
                ))}
              </select>
            </div>

            <label className="flex cursor-pointer items-center gap-3 self-end rounded-xl border border-[#231a15]/12 bg-white px-4 py-3 text-sm font-medium text-[#231a15] transition hover:border-[#c84b31]/40">
              <input
                type="checkbox"
                checked={isFestivalOrHoliday}
                onChange={(e) => setIsFestivalOrHoliday(e.target.checked)}
                className="h-4 w-4 rounded accent-[#c84b31]"
              />
              Festival or Holiday
            </label>
          </div>
        </section>

        {/* Card 2: Other Category Counts */}
        <section
          style={{
            background: 'linear-gradient(135deg, #f3faf6 0%, #e1f2e8 100%)',
            borderColor: '#b7dac5',
            borderLeftColor: '#2d5a3f',
          }}
          className="rounded-2xl border border-l-4 p-6 shadow-sm sm:p-7"
        >
          <div className="mb-5 flex items-center gap-3">
            <div
              style={{ color: '#2d5a3f', backgroundColor: '#f3faf6' }}
              className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#b7dac5]"
            >
              <Layers className="h-5 w-5" />
            </div>
            <div>
              <h2
                className="text-xl font-semibold text-[#231a15]"
                style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
              >
                Other Category Counts
              </h2>
              <p className="text-xs text-[#4f6457]">Non-main-course items counted as integer totals.</p>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3.5 sm:grid-cols-3">
            {[
              ['Starters', starterCount, setStarterCount],
              ['Desserts', dessertCount, setDessertCount],
              ['Beverages', beverageCount, setBeverageCount],
              ['Salads', saladCount, setSaladCount],
              ['Accompaniments', accompanimentCount, setAccompanimentCount],
              ['Other', otherCount, setOtherCount],
            ].map(([label, val, setter]) => (
              <div key={label as string}>
                <label className="mb-1.5 block text-xs font-semibold uppercase tracking-wider text-[#3f644d]">
                  {label as string}
                </label>
                <input
                  type="number"
                  min={0}
                  value={val as string}
                  onChange={(e) => (setter as (v: string) => void)(e.target.value)}
                  className="w-full rounded-xl border border-[#2d5a3f]/20 bg-white px-4 py-2.5 text-sm font-semibold text-[#231a15] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                />
              </div>
            ))}
          </div>
        </section>

        {/* Card 3: Notes */}
        <section
          style={{
            background: 'linear-gradient(135deg, #fffaf0 0%, #f9edd4 100%)',
            borderColor: '#ebd09b',
            borderLeftColor: '#c98a22',
          }}
          className="rounded-2xl border border-l-4 p-6 shadow-sm sm:p-7"
        >
          <div className="mb-4 flex items-center gap-3">
            <div
              style={{ color: '#9a6510', backgroundColor: '#fffaf0' }}
              className="flex h-10 w-10 items-center justify-center rounded-xl border border-[#ebd09b]"
            >
              <FileText className="h-5 w-5" />
            </div>
            <div>
              <h2
                className="text-xl font-semibold text-[#231a15]"
                style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
              >
                Notes
              </h2>
              <p className="text-xs text-[#7a5d29]">Optional service details, audience mix, or venue notes.</p>
            </div>
          </div>

          <textarea
            rows={3}
            maxLength={1000}
            value={notes}
            onChange={(e) => setNotes(e.target.value)}
            placeholder="Special service details, audience mix, venue notes…"
            className="w-full rounded-xl border border-[#c98a22]/25 bg-white px-4 py-3 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#c98a22] focus:outline-none focus:ring-2 focus:ring-[#c98a22]/15"
          />
        </section>

        <div className="flex justify-end">
          <button
            type="submit"
            disabled={submitting}
            style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
            className="inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl px-7 py-3.5 text-sm font-semibold shadow-sm transition hover:opacity-92 disabled:opacity-60 sm:w-auto"
          >
            {submitting ? <Loader2 className="h-4 w-4 animate-spin" /> : null}
            Create Event &amp; Manage Dishes <ArrowRight className="h-4 w-4" />
          </button>
        </div>
      </form>
    </DashboardShell>
  )
}
