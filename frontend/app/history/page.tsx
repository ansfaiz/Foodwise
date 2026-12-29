'use client'

import { useCallback, useEffect, useState } from 'react'
import { AlertCircle, ChevronLeft, ChevronRight, Loader2 } from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import { useAuth } from '@/components/auth-context'
import { listDishes } from '@/lib/api/dishes'
import { listEvents } from '@/lib/api/events'
import { listHistoricalRecords } from '@/lib/api/history'
import { ApiClientError } from '@/lib/api/client'
import type { HistoricalRecordPageResponse } from '@/lib/types/api'

export default function HistoryPage() {
  const { accessToken, signOut } = useAuth()
  const [data, setData] = useState<HistoricalRecordPageResponse | null>(null)
  const [dishNames, setDishNames] = useState<Record<number, string>>({})
  const [eventNames, setEventNames] = useState<Record<number, string>>({})
  const [page, setPage] = useState(0)
  const [mlEligibleOnly, setMlEligibleOnly] = useState(false)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const size = 20

  const loadHistory = useCallback(async () => {
    if (!accessToken) return
    setLoading(true)
    setError(null)
    try {
      const [dishes, eventsPage, res] = await Promise.all([
        listDishes(accessToken, { onUnauthorized: signOut }).catch(() => []),
        listEvents(accessToken, { page: 0, size: 100 }, signOut).catch(() => null),
        listHistoricalRecords(accessToken, { page, size, mlEligibleOnly }, signOut),
      ])
      const evMap: Record<number, string> = {}
      if (eventsPage) {
        for (const ev of eventsPage.content) evMap[ev.id] = ev.name
      }
      setEventNames(evMap)
      const dMap: Record<number, string> = {}
      for (const d of dishes) dMap[d.id] = d.name
      setDishNames(dMap)
      setData(res)
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load historical records.')
    } finally {
      setLoading(false)
    }
  }, [accessToken, page, mlEligibleOnly, signOut])

  useEffect(() => {
    loadHistory()
  }, [loadHistory])

  const totalPages = data ? Math.max(1, Math.ceil(data.totalElements / data.size)) : 1

  return (
    <DashboardShell
      title="Historical Records"
      subtitle="Organization-scoped consumption records accumulated from post-event feedback."
    >
      {error && (
        <div role="alert" className="mb-5 flex items-start gap-2.5 rounded-2xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      <div className="rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          <label className="flex items-center gap-2 text-sm font-medium text-[#231a15]">
            <input
              type="checkbox"
              checked={mlEligibleOnly}
              onChange={(e) => {
                setPage(0)
                setMlEligibleOnly(e.target.checked)
              }}
              className="h-4 w-4 rounded accent-[#2d5a3f]"
            />
            ML-eligible records only
          </label>
          <p className="text-xs text-[#68584e]">
            Total records: <strong className="font-mono text-[#231a15]">{data?.totalElements ?? 0}</strong>
          </p>
        </div>

        {loading ? (
          <div className="flex items-center justify-center py-12 text-sm text-[#68584e]">
            <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Loading historical records…
          </div>
        ) : !data || data.content.length === 0 ? (
          <div className="rounded-xl border border-dashed border-[#231a15]/20 bg-[#fdf8f2] px-6 py-10 text-center text-sm text-[#68584e]">
            No historical consumption records yet. Submit post-event feedback to start building your dataset.
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-[#231a15]/10 text-xs uppercase tracking-wider text-[#68584e]">
                  <th className="py-2.5 pr-3">Event</th>
                  <th className="py-2.5 pr-3">Date</th>
                  <th className="py-2.5 pr-3">Dish</th>
                  <th className="py-2.5 pr-3">Guests</th>
                  <th className="py-2.5 pr-3">Prepared</th>
                  <th className="py-2.5 pr-3">Consumed</th>
                  <th className="py-2.5 pr-3">Leftover</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#231a15]/8">
                {data.content.map((row) => (
                  <tr key={row.id}>
                    <td className="py-3 pr-3 text-xs font-medium text-[#231a15]">
                      {eventNames[row.eventId] ?? `Event #${row.eventId}`}
                    </td>
                    <td className="py-3 pr-3 text-xs text-[#68584e]">{row.eventDate}</td>
                    <td className="py-3 pr-3 text-xs font-semibold text-[#231a15]">
                      {row.dishName ?? dishNames[row.dishId] ?? `Dish #${row.dishId}`}
                    </td>
                    <td className="py-3 pr-3 tabular-nums text-xs">{row.actualGuestCount ?? '—'}</td>
                    <td className="py-3 pr-3 tabular-nums text-xs">{row.preparedQuantity ?? '—'} {row.unit}</td>
                    <td className="py-3 pr-3 tabular-nums text-xs font-semibold text-[#2d5a3f]">{row.actualConsumedQuantity ?? '—'} {row.unit}</td>
                    <td className="py-3 pr-3 tabular-nums text-xs text-[#c84b31]">{row.leftoverQuantity ?? '—'} {row.unit}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="mt-5 flex items-center justify-between border-t border-[#231a15]/10 pt-4">
          <button
            type="button"
            disabled={page <= 0}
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
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
            className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#231a15]/15 px-3 py-1.5 text-xs font-semibold text-[#231a15] disabled:opacity-40"
          >
            Next <ChevronRight className="h-3.5 w-3.5" />
          </button>
        </div>
      </div>
    </DashboardShell>
  )
}
