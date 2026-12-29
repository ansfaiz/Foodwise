import { apiRequest } from '@/lib/api/client'
import type { CreateDishRequest, DishResponse, UpdateDishRequest } from '@/lib/types/api'

export async function listDishes(
  token: string,
  options?: { active?: boolean; onUnauthorized?: () => void },
): Promise<DishResponse[]> {
  const query = options?.active === undefined ? '' : `?active=${options.active}`
  return apiRequest<DishResponse[]>(`/api/dishes${query}`, {
    method: 'GET',
    token,
    onUnauthorized: options?.onUnauthorized,
  })
}

export async function createDish(
  token: string,
  payload: CreateDishRequest,
  onUnauthorized?: () => void,
): Promise<DishResponse> {
  return apiRequest<DishResponse>('/api/dishes', {
    method: 'POST',
    token,
    body: payload,
    onUnauthorized,
  })
}

export async function updateDish(
  token: string,
  id: number,
  payload: UpdateDishRequest,
  onUnauthorized?: () => void,
): Promise<DishResponse> {
  return apiRequest<DishResponse>(`/api/dishes/${id}`, {
    method: 'PUT',
    token,
    body: payload,
    onUnauthorized,
  })
}
