import { apiRequest } from '@/lib/api/client'
import type { HistoricalRecordPageResponse } from '@/lib/types/api'

export interface HistoryQueryParams {
  mlEligibleOnly?: boolean
  requirePredictionLineage?: boolean
  dishId?: number
  fromDate?: string
  toDate?: string
  page?: number
  size?: number
}

export async function listHistoricalRecords(
  token: string,
  params: HistoryQueryParams = {},
  onUnauthorized?: () => void,
): Promise<HistoricalRecordPageResponse> {
  const search = new URLSearchParams()
  if (params.mlEligibleOnly !== undefined) search.set('mlEligibleOnly', String(params.mlEligibleOnly))
  if (params.requirePredictionLineage !== undefined) {
    search.set('requirePredictionLineage', String(params.requirePredictionLineage))
  }
  if (params.dishId !== undefined) search.set('dishId', String(params.dishId))
  if (params.fromDate) search.set('fromDate', params.fromDate)
  if (params.toDate) search.set('toDate', params.toDate)
  search.set('page', String(params.page ?? 0))
  search.set('size', String(params.size ?? 20))

  return apiRequest<HistoricalRecordPageResponse>(`/api/historical-records?${search.toString()}`, {
    method: 'GET',
    token,
    onUnauthorized,
  })
}
