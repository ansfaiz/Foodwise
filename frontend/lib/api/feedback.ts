import { apiRequest } from '@/lib/api/client'
import type { FeedbackPatchRequest, FeedbackResponse } from '@/lib/types/api'

export async function getFeedback(
  token: string,
  eventId: number,
  onUnauthorized?: () => void,
): Promise<FeedbackResponse> {
  return apiRequest<FeedbackResponse>(`/api/events/${eventId}/feedback`, {
    method: 'GET',
    token,
    onUnauthorized,
  })
}

export async function submitFeedback(
  token: string,
  eventId: number,
  payload: FeedbackPatchRequest,
  onUnauthorized?: () => void,
): Promise<FeedbackResponse> {
  return apiRequest<FeedbackResponse>(`/api/events/${eventId}/feedback`, {
    method: 'PUT',
    token,
    body: payload,
    onUnauthorized,
  })
}
