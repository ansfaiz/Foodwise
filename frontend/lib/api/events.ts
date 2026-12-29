import { apiRequest } from '@/lib/api/client'
import type {
  AddEventDishesRequest,
  AddEventDishesResponse,
  EventDetailResponse,
  EventUpsertRequest,
  RemoveEventDishResponse,
} from '@/lib/types/api'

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
