'use client'

import { useEffect, useState, type FormEvent } from 'react'
import Link from 'next/link'
import { useRouter } from 'next/navigation'
import {
  AlertCircle,
  ArrowRight,
  CalendarPlus,
  ChevronLeft,
  ChevronRight,
  History,
  Loader2,
  Search,
  Sparkles,
  UtensilsCrossed,
} from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import { useAuth } from '@/components/auth-context'
import { listDishes } from '@/lib/api/dishes'
import { listEvents } from '@/lib/api/events'
import { listHistoricalRecords } from '@/lib/api/history'
import { ApiClientError } from '@/lib/api/client'
import type { EventPageResponse } from '@/lib/types/api'

const EVENTS_PAGE_SIZE = 20

export default function DashboardPage() {
  const router = useRouter()
  const { accessToken, user, signOut } = useAuth()
  const [dishCount, setDishCount] = useState<number | null>(null)
  const [historyCount, setHistoryCount] = useState<number | null>(null)
  const [eventsPage, setEventsPage] = useState<EventPageResponse | null>(null)
  const [page, setPage] = useState(0)
  const [lookupId, setLookupId] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [statsLoading, setStatsLoading] = useState(true)
  const [eventsLoading, setEventsLoading] = useState(true)

  useEffect(() => {
    if (!accessToken || !user) return

    let active = true
    const loadStats = async () => {
      setStatsLoading(true)
      setError(null)
      try {
        const [dishes, history] = await Promise.all([
          listDishes(accessToken, { active: true, onUnauthorized: signOut }),
          listHistoricalRecords(accessToken, { page: 0, size: 1 }, signOut),
        ])
        if (!active) return
        setDishCount(dishes.length)
        setHistoryCount(history.totalElements)
      } catch (err) {
        if (!active) return
        if (err instanceof ApiClientError) {
          setError(err.message)
        } else {
          setError('Unable to load workspace summary from backend.')
        }
      } finally {
        if (active) setStatsLoading(false)
      }
    }

    loadStats()
    return () => {
      active = false
    }
  }, [accessToken, user, signOut])

  useEffect(() => {
    if (!accessToken || !user) return

    let active = true
    const loadEvents = async () => {
      setEventsLoading(true)
      try {
        const res = await listEvents(accessToken, { page, size: EVENTS_PAGE_SIZE }, signOut)
        if (!active) return
        setEventsPage(res)
      } catch (err) {
        if (!active) return
        if (err instanceof ApiClientError) {
          setError(err.message)
        } else {
          setError('Unable to load events from backend.')
        }
      } finally {
        if (active) setEventsLoading(false)
      }
    }

    loadEvents()
    return () => {
      active = false
    }
  }, [accessToken, user, page, signOut])

  const events = eventsPage?.content ?? []
  const totalPages = Math.max(1, eventsPage?.totalPages ?? 1)

  const handleLookup = (e: FormEvent) => {
    e.preventDefault()
    const id = Number(lookupId.trim())
    if (!Number.isInteger(id) || id <= 0) return
    router.push(`/events/${id}`)
  }

  return (
    <DashboardShell
      title="Event Dashboard"
      subtitle="Create events, manage your Main Course catalog, run AI demand forecasts, and log post-event feedback."
      actions={
        <Link
          href="/events/new"
          style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
          className="inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold shadow-sm transition hover:opacity-92"
        >
          <CalendarPlus className="h-4 w-4" /> Create Event
        </Link>
      }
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

      {/* KPI Summary Cards */}
      <section className="grid gap-5 sm:grid-cols-3">
        {/* Active Dishes */}
        <Link
          href="/dishes"
          style={{
            background: 'linear-gradient(135deg, #ffa79c 0%, #ea6352 100%)',
            color: '#ffffff',
          }}
          className="group relative flex min-h-[158px] flex-col justify-between overflow-hidden rounded-3xl p-6 shadow-[0_14px_30px_rgba(234,99,82,0.22)] transition-all duration-300 hover:-translate-y-1 hover:brightness-105 hover:shadow-[0_18px_36px_rgba(234,99,82,0.3)]"
        >
          {/* Concentric rings */}
          <span aria-hidden="true" className="pointer-events-none absolute -bottom-14 -right-12 h-44 w-44 rounded-full bg-white/15" />
          <span aria-hidden="true" className="pointer-events-none absolute -bottom-24 -right-22 h-64 w-64 rounded-full bg-white/10" />

          {/* Custom 3D-style cloche SVG */}
          <svg
            aria-hidden="true"
            viewBox="0 0 80 80"
            className="pointer-events-none absolute bottom-3 right-4 h-20 w-20 drop-shadow-[0_8px_12px_rgba(120,25,15,0.22)] transition-transform duration-300 group-hover:-rotate-6 group-hover:scale-105"
          >
            <circle cx="40" cy="21" r="5" fill="#FFE082" />
            <path d="M16 48C16 33.6 26.7 23 40 23C53.3 23 64 33.6 64 48H16Z" fill="#FFF8F5" />
            <path d="M24 44C25.5 34.5 31.5 29 38.5 28.5" stroke="#FFCDD2" strokeWidth="3.5" strokeLinecap="round" fill="none" />
            <rect x="11" y="48" width="58" height="7" rx="3.5" fill="#FDE2DC" />
            <rect x="20" y="57" width="40" height="4.5" rx="2.25" fill="#FFE082" />
          </svg>

          <div className="relative z-10">
            <p className="text-sm font-semibold tracking-wide text-white/95">Active Dishes</p>
            <p className="mt-1 text-4xl font-extrabold leading-none tabular-nums text-white">
              {loading ? '—' : (dishCount ?? 0)}
            </p>
          </div>
          <span className="relative z-10 inline-flex items-center gap-1 text-xs font-semibold text-white/90 group-hover:text-white">
            Manage catalog <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
          </span>
        </Link>

        {/* Historical Records */}
        <Link
          href="/history"
          style={{
            background: 'linear-gradient(135deg, #86e3a4 0%, #3ca668 100%)',
            color: '#ffffff',
          }}
          className="group relative flex min-h-[158px] flex-col justify-between overflow-hidden rounded-3xl p-6 shadow-[0_14px_30px_rgba(60,166,104,0.22)] transition-all duration-300 hover:-translate-y-1 hover:brightness-105 hover:shadow-[0_18px_36px_rgba(60,166,104,0.3)]"
        >
          {/* Concentric rings */}
          <span aria-hidden="true" className="pointer-events-none absolute -bottom-14 -right-12 h-44 w-44 rounded-full bg-white/15" />
          <span aria-hidden="true" className="pointer-events-none absolute -bottom-24 -right-22 h-64 w-64 rounded-full bg-white/10" />

          {/* Custom 3D-style chart clipboard SVG */}
          <svg
            aria-hidden="true"
            viewBox="0 0 80 80"
            className="pointer-events-none absolute bottom-3 right-4 h-20 w-20 drop-shadow-[0_8px_12px_rgba(18,82,45,0.22)] transition-transform duration-300 group-hover:rotate-6 group-hover:scale-105"
          >
            <rect x="18" y="16" width="44" height="50" rx="10" fill="#F4FFF7" transform="rotate(-6 40 41)" />
            <rect x="30" y="11" width="20" height="8" rx="4" fill="#FFE082" transform="rotate(-6 40 15)" />
            <rect x="27" y="42" width="6" height="14" rx="3" fill="#48B878" transform="rotate(-6 30 49)" />
            <rect x="37" y="34" width="6" height="22" rx="3" fill="#2D8A55" transform="rotate(-6 40 45)" />
            <rect x="47" y="28" width="6" height="28" rx="3" fill="#F5A623" transform="rotate(-6 50 42)" />
          </svg>

          <div className="relative z-10">
            <p className="text-sm font-semibold tracking-wide text-white/95">Historical Records</p>
            <p className="mt-1 text-4xl font-extrabold leading-none tabular-nums text-white">
              {loading ? '—' : (historyCount ?? 0)}
            </p>
          </div>
          <span className="relative z-10 inline-flex items-center gap-1 text-xs font-semibold text-white/90 group-hover:text-white">
            View records <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
          </span>
        </Link>

        {/* Tracked Events */}
        <Link
          href="/events/new"
          style={{
            background: 'linear-gradient(135deg, #98c7ff 0%, #558df0 100%)',
            color: '#ffffff',
          }}
          className="group relative flex min-h-[158px] flex-col justify-between overflow-hidden rounded-3xl p-6 shadow-[0_14px_30px_rgba(85,141,240,0.22)] transition-all duration-300 hover:-translate-y-1 hover:brightness-105 hover:shadow-[0_18px_36px_rgba(85,141,240,0.3)]"
        >
          {/* Concentric rings */}
          <span aria-hidden="true" className="pointer-events-none absolute -bottom-14 -right-12 h-44 w-44 rounded-full bg-white/15" />
          <span aria-hidden="true" className="pointer-events-none absolute -bottom-24 -right-22 h-64 w-64 rounded-full bg-white/10" />

          {/* Custom 3D-style calendar SVG */}
          <svg
            aria-hidden="true"
            viewBox="0 0 80 80"
            className="pointer-events-none absolute bottom-3 right-4 h-20 w-20 drop-shadow-[0_8px_12px_rgba(24,58,125,0.24)] transition-transform duration-300 group-hover:-rotate-6 group-hover:scale-105"
          >
            <g transform="rotate(8 40 42)">
              <rect x="16" y="20" width="48" height="44" rx="10" fill="#F5F9FF" />
              <path d="M16 30C16 24.5 20.5 20 26 20H54C59.5 20 64 24.5 64 30V35H16V30Z" fill="#FF7B72" />
              <rect x="27" y="13" width="6" height="12" rx="3" fill="#4A5568" />
              <rect x="47" y="13" width="6" height="12" rx="3" fill="#4A5568" />
              <rect x="25" y="42" width="12" height="6" rx="3" fill="#8DB8FF" />
              <rect x="42" y="42" width="13" height="6" rx="3" fill="#C9DEFF" />
              <rect x="25" y="52" width="20" height="5" rx="2.5" fill="#C9DEFF" />
            </g>
          </svg>

          <div className="relative z-10">
            <p className="text-sm font-semibold tracking-wide text-white/95">Tracked Events</p>
            <p className="mt-1 text-4xl font-extrabold leading-none tabular-nums text-white">
              {recentEvents.length}
            </p>
          </div>
          <span className="relative z-10 inline-flex items-center gap-1 text-xs font-semibold text-white/90 group-hover:text-white">
            Create event <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
          </span>
        </Link>
      </section>

      {/* Recent Events */}
      <section className="mt-8 rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm">
        <div className="flex items-center justify-between">
          <h2 className="text-lg font-semibold text-[#231a15]">Recent Events</h2>
          <Link href="/events/new" style={{ color: '#c84b31' }} className="text-xs font-semibold hover:underline">
            + New Event
          </Link>
        </div>

        {eventsLoading ? (
          <div className="mt-6 flex items-center justify-center py-10 text-sm text-[#68584e]">
            <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Loading events…
          </div>
        ) : events.length === 0 ? (
          <div className="mt-6 rounded-xl border border-dashed border-[#231a15]/20 bg-[#fdf8f2] px-6 py-10 text-center">
            <p className="text-sm font-medium text-[#231a15]">No events created yet.</p>
            <p className="mt-1 text-xs text-[#68584e]">Create your first event to start attaching dishes and generating forecasts.</p>
            <Link
              href="/events/new"
              style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
              className="mt-4 inline-flex items-center gap-2 rounded-xl px-4 py-2 text-xs font-semibold hover:opacity-92"
            >
              <CalendarPlus className="h-3.5 w-3.5" /> Create Event
            </Link>
          </div>
        ) : (
          <div className="mt-4 overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-[#231a15]/10 text-xs uppercase tracking-wider text-[#68584e]">
                  <th className="py-2.5 pr-4">ID</th>
                  <th className="py-2.5 pr-4">Event</th>
                  <th className="py-2.5 pr-4">Date</th>
                  <th className="py-2.5 pr-4">Guests</th>
                  <th className="py-2.5 pr-4">Status</th>
                  <th className="py-2.5 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#231a15]/8">
                {recentEvents.map((ev) => (
                  <tr key={ev.id}>
                    <td className="py-3 pr-4 font-mono text-xs text-[#68584e]">#{ev.id}</td>
                    <td className="py-3 pr-4 font-semibold text-[#231a15]">{ev.name}</td>
                    <td className="py-3 pr-4 text-[#68584e]">{ev.eventDate}</td>
                    <td className="py-3 pr-4 tabular-nums text-[#68584e]">{ev.expectedGuestCount}</td>
                    <td className="py-3 pr-4">
                      <span className="rounded-full bg-[#fdf8f2] px-2.5 py-1 text-xs font-semibold text-[#231a15]">
                        {ev.status}
                      </span>
                    </td>
                    <td className="py-3 text-right">
                      <div className="inline-flex flex-wrap items-center justify-end gap-2">
                        {(ev.status === 'PREDICTED' || ev.status === 'COMPLETED') && (
                          <Link
                            href={`/events/${ev.id}/predictions/result`}
                            className="inline-flex items-center gap-1 rounded-lg border border-[#2d5a3f]/30 bg-[#eef7f0] px-3 py-1.5 text-xs font-semibold text-[#2d5a3f] transition hover:bg-[#ddf0e2]"
                          >
                            View Result
                          </Link>
                        )}
                        <Link
                          href={`/events/${ev.id}/feedback`}
                          className="inline-flex items-center gap-1 rounded-lg border border-[#231a15]/15 bg-white px-3 py-1.5 text-xs font-semibold text-[#231a15] transition hover:bg-[#fdf8f2]"
                        >
                          Feedback
                        </Link>
                        <Link
                          href={`/events/${ev.id}`}
                          style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
                          className="inline-flex items-center gap-1.5 rounded-lg px-3.5 py-1.5 text-xs font-semibold shadow-sm transition hover:opacity-90"
                        >
                          Manage <ArrowRight className="h-3.5 w-3.5" />
                        </Link>
                      </div>
                    </td>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#231a15]/8">
                  {events.map((ev) => (
                    <tr key={ev.id}>
                      <td className="py-3 pr-4 font-mono text-xs text-[#68584e]">#{ev.id}</td>
                      <td className="py-3 pr-4 font-semibold text-[#231a15]">{ev.name}</td>
                      <td className="py-3 pr-4 text-[#68584e]">{ev.eventDate}</td>
                      <td className="py-3 pr-4 tabular-nums text-[#68584e]">{ev.expectedGuestCount}</td>
                      <td className="py-3 pr-4">
                        <span className="rounded-full bg-[#fdf8f2] px-2.5 py-1 text-xs font-semibold text-[#231a15]">
                          {ev.status}
                        </span>
                      </td>
                      <td className="py-3 text-right">
                        <Link
                          href={`/events/${ev.id}`}
                          style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
                          className="inline-flex items-center gap-1.5 rounded-lg px-3.5 py-1.5 text-xs font-semibold shadow-sm transition hover:opacity-90"
                        >
                          Manage <ArrowRight className="h-3.5 w-3.5" />
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mt-5 flex items-center justify-between border-t border-[#231a15]/10 pt-4">
              <button
                type="button"
                disabled={page <= 0 || eventsLoading}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#231a15]/15 px-3 py-1.5 text-xs font-semibold text-[#231a15] disabled:opacity-40"
              >
                <ChevronLeft className="h-3.5 w-3.5" /> Previous
              </button>
              <span className="text-xs text-[#68584e]">
                Page {page + 1} of {totalPages}
              </span>
              <button
                type="button"
                disabled={page + 1 >= totalPages || eventsLoading}
                onClick={() => setPage((p) => p + 1)}
                className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#231a15]/15 px-3 py-1.5 text-xs font-semibold text-[#231a15] disabled:opacity-40"
              >
                Next <ChevronRight className="h-3.5 w-3.5" />
              </button>
            </div>
          </>
        )}
      </section>

      {/* Open Event by ID */}
      <section className="mt-8 rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm">
        <h2 className="text-lg font-semibold text-[#231a15]">Open Event by ID</h2>
        <p className="mt-1 text-sm text-[#68584e]">
          Quickly jump to an existing event by entering its ID.
        </p>
        <form onSubmit={handleLookup} className="mt-4 flex flex-col gap-3 sm:flex-row">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#68584e]" />
            <input
              type="number"
              min={1}
              value={lookupId}
              onChange={(e) => setLookupId(e.target.value)}
              placeholder="Enter Event ID (e.g. 12)"
              className="w-full rounded-xl border border-[#231a15]/15 bg-white py-2.5 pl-10 pr-4 text-sm text-[#231a15] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
            />
          </div>
          <button
            type="submit"
            style={{ color: '#ffffff', backgroundColor: '#231a15' }}
            className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl px-5 py-2.5 text-sm font-semibold transition hover:opacity-90"
          >
            Open Event <ArrowRight className="h-4 w-4" />
          </button>
        </form>
      </section>
    </DashboardShell>
  )
}
