import { apiRequest } from '@/lib/api/client'
import type {
  AddEventDishesRequest,
  AddEventDishesResponse,
  EventDetailResponse,
  EventPageResponse,
  EventUpsertRequest,
  RemoveEventDishResponse,
} from '@/lib/types/api'

export interface EventListQueryParams {
  page?: number
  size?: number
}

export async function listEvents(
  token: string,
  params: EventListQueryParams = {},
  onUnauthorized?: () => void,
): Promise<EventPageResponse> {
  const search = new URLSearchParams()
  search.set('page', String(params.page ?? 0))
  search.set('size', String(params.size ?? 20))

  return apiRequest<EventPageResponse>(`/api/events?${search.toString()}`, {
    method: 'GET',
    token,
    onUnauthorized,
  })
}

export async function createEvent(
  token: string,
  payload: EventUpsertRequest,
  onUnauthorized?: () => void,
): Promise<EventDetailResponse> {
  return apiRequest<EventDetailResponse>('/api/events', {
    method: 'POST',
    token,
    body: payload,
    onUnauthorized,
  })
}

export async function getEvent(
  token: string,
  id: number,
  onUnauthorized?: () => void,
): Promise<EventDetailResponse> {
  return apiRequest<EventDetailResponse>(`/api/events/${id}`, {
    method: 'GET',
    token,
    onUnauthorized,
  })
}

export async function updateEvent(
  token: string,
  id: number,
  payload: EventUpsertRequest,
  onUnauthorized?: () => void,
): Promise<EventDetailResponse> {
  return apiRequest<EventDetailResponse>(`/api/events/${id}`, {
    method: 'PUT',
    token,
    body: payload,
    onUnauthorized,
  })
}

export async function cancelEvent(
  token: string,
  id: number,
  onUnauthorized?: () => void,
): Promise<EventDetailResponse> {
  return apiRequest<EventDetailResponse>(`/api/events/${id}/cancel`, {
    method: 'POST',
    token,
    onUnauthorized,
  })
}

export async function addEventDishes(
  token: string,
  eventId: number,
  payload: AddEventDishesRequest,
  onUnauthorized?: () => void,
): Promise<AddEventDishesResponse> {
  return apiRequest<AddEventDishesResponse>(`/api/events/${eventId}/dishes`, {
    method: 'POST',
    token,
    body: payload,
    onUnauthorized,
  })
}

export async function removeEventDish(
  token: string,
  eventId: number,
  eventDishId: number,
  onUnauthorized?: () => void,
): Promise<RemoveEventDishResponse> {
  return apiRequest<RemoveEventDishResponse>(`/api/events/${eventId}/dishes/${eventDishId}`, {
    method: 'DELETE',
    token,
    onUnauthorized,
  })
}
