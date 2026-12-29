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
      <section className="grid gap-4 sm:grid-cols-3">
        <div
          style={{
            background: 'linear-gradient(135deg, #fff5f2 0%, #fde5dc 100%)',
            borderColor: '#f0c4b6',
            borderLeftColor: '#c84b31',
          }}
          className="rounded-2xl border border-l-4 p-5 shadow-sm transition-all duration-200 hover:-translate-y-0.5 hover:brightness-105 hover:saturate-150 hover:shadow-md"
        >
          <div className="flex items-center justify-between text-xs font-semibold uppercase tracking-wider text-[#7c4d42]">
            <span>Active Dishes</span>
            <UtensilsCrossed className="h-5 w-5 text-[#c84b31]" />
          </div>
          <p className="mt-3 text-4xl font-bold text-[#231a15] tabular-nums">
            {statsLoading ? '—' : (dishCount ?? 0)}
          </p>
          <Link href="/dishes" style={{ color: '#c84b31' }} className="mt-2 inline-flex items-center gap-1 text-xs font-semibold hover:underline">
            Manage catalog <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>

        <div
          style={{
            background: 'linear-gradient(135deg, #f2faf5 0%, #dcf0e4 100%)',
            borderColor: '#b7dac5',
            borderLeftColor: '#2d5a3f',
          }}
          className="rounded-2xl border border-l-4 p-5 shadow-sm transition-all duration-200 hover:-translate-y-0.5 hover:brightness-105 hover:saturate-150 hover:shadow-md"
        >
          <div className="flex items-center justify-between text-xs font-semibold uppercase tracking-wider text-[#3f644d]">
            <span>Historical Records</span>
            <History className="h-5 w-5 text-[#2d5a3f]" />
          </div>
          <p className="mt-3 text-4xl font-bold text-[#231a15] tabular-nums">
            {statsLoading ? '—' : (historyCount ?? 0)}
          </p>
          <Link href="/history" style={{ color: '#2d5a3f' }} className="mt-2 inline-flex items-center gap-1 text-xs font-semibold hover:underline">
            View records <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>

        <div
          style={{
            background: 'linear-gradient(135deg, #fffaf0 0%, #f9ebd0 100%)',
            borderColor: '#ebd09b',
            borderLeftColor: '#c98a22',
          }}
          className="rounded-2xl border border-l-4 p-5 shadow-sm transition-all duration-200 hover:-translate-y-0.5 hover:brightness-105 hover:saturate-150 hover:shadow-md"
        >
          <div className="flex items-center justify-between text-xs font-semibold uppercase tracking-wider text-[#7a5d29]">
            <span>Total Events</span>
            <Sparkles className="h-5 w-5 text-[#c98a22]" />
          </div>
          <p className="mt-3 text-4xl font-bold text-[#231a15] tabular-nums">
            {eventsLoading && !eventsPage ? '—' : (eventsPage?.totalElements ?? 0)}
          </p>
          <p className="mt-2 text-xs font-medium text-[#7a5d29]">Organization events</p>
        </div>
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
          <>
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
