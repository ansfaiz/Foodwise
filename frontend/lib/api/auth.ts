import { apiRequest, ApiClientError } from '@/lib/api/client'
import type {
  ApiResponse,
  AuthResponse,
  LoginRequest,
  RegisterRequest,
  RegisterResponse,
} from '@/lib/types/api'

export async function registerAccount(payload: RegisterRequest): Promise<ApiResponse<RegisterResponse>> {
  return apiRequest<ApiResponse<RegisterResponse>>('/api/auth/register', {
    method: 'POST',
    body: payload,
  })
}

export async function loginAccount(payload: LoginRequest): Promise<AuthResponse> {
  const response = await apiRequest<ApiResponse<AuthResponse>>('/api/auth/login', {
    method: 'POST',
    body: payload,
  })

  if (!response?.success || !response?.data?.accessToken || !response?.data?.user) {
    throw new ApiClientError({
      status: 401,
      code: 'INVALID_CREDENTIALS',
      message: response?.message || 'Invalid email or password',
    })
  }

  return response.data
}
