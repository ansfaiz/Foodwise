import { apiRequest } from '@/lib/api/client'
import type { PredictionResponse } from '@/lib/types/api'

export async function generatePrediction(
  token: string,
  eventId: number,
  onUnauthorized?: () => void,
): Promise<PredictionResponse> {
  return apiRequest<PredictionResponse>(`/api/events/${eventId}/predictions`, {
    method: 'POST',
    token,
    timeoutMs: 25_000, // Gemini backend timeout is 15s
    onUnauthorized,
  })
}

export async function getLatestPrediction(
  token: string,
  eventId: number,
  onUnauthorized?: () => void,
): Promise<PredictionResponse> {
  return apiRequest<PredictionResponse>(`/api/events/${eventId}/predictions/latest`, {
    method: 'GET',
    token,
    onUnauthorized,
  })
}
