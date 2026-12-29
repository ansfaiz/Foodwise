import type { ApiResponse, CoreErrorResponse } from '@/lib/types/api'

const DEFAULT_TIMEOUT_MS = 12_000

export function getApiBaseUrl(): string {
  const configured = process.env.NEXT_PUBLIC_API_BASE_URL?.trim()
  if (configured) {
    return configured.replace(/\/+$/, '')
  }
  return ''
}

export class ApiClientError extends Error {
  status: number
  code: string
  fieldErrors: Record<string, string>
  retryAfterSeconds: number | null

  constructor(options: {
    message: string
    status: number
    code?: string
    fieldErrors?: Record<string, string>
    retryAfterSeconds?: number | null
  }) {
    super(options.message)
    this.name = 'ApiClientError'
    this.status = options.status
    this.code = options.code ?? 'API_ERROR'
    this.fieldErrors = options.fieldErrors ?? {}
    this.retryAfterSeconds = options.retryAfterSeconds ?? null
  }
}

export interface RequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown
  token?: string | null
  timeoutMs?: number
  onUnauthorized?: () => void
}

function parseRetryAfter(headerValue: string | null): number | null {
  if (!headerValue) return null
  const seconds = Number(headerValue)
  return Number.isFinite(seconds) && seconds > 0 ? Math.ceil(seconds) : null
}

function extractFieldErrors(raw: unknown): Record<string, string> {
  const mapped: Record<string, string> = {}
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return mapped

  for (const [key, value] of Object.entries(raw as Record<string, unknown>)) {
    if (typeof value === 'string') {
      mapped[key] = value
    } else if (Array.isArray(value) && typeof value[0] === 'string') {
      mapped[key] = value[0]
    }
  }
  return mapped
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const {
    body,
    token,
    timeoutMs = DEFAULT_TIMEOUT_MS,
    onUnauthorized,
    headers: customHeaders,
    ...rest
  } = options

  const baseUrl = getApiBaseUrl()
  const url = `${baseUrl}${path}`

  const headers = new Headers(customHeaders)
  headers.set('Accept', 'application/json')
  if (body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }

  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)

  let response: Response
  try {
    response = await fetch(url, {
      ...rest,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      signal: controller.signal,
    })
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') {
      throw new ApiClientError({
        status: 0,
        code: 'TIMEOUT',
        message: 'The request timed out. Please try again.',
      })
    }
    throw new ApiClientError({
      status: 0,
      code: 'NETWORK_ERROR',
      message: 'Unable to reach the FoodWise backend. Check NEXT_PUBLIC_API_BASE_URL and server status.',
    })
  } finally {
    clearTimeout(timer)
  }

  const retryAfterSeconds = parseRetryAfter(response.headers.get('Retry-After'))
  const contentType = response.headers.get('Content-Type') ?? ''
  const isJson = contentType.includes('application/json')
  const payload = isJson ? await response.json().catch(() => null) : null

  if (!response.ok) {
    if (response.status === 401 && onUnauthorized) {
      onUnauthorized()
    }

    const coreErr = payload as Partial<CoreErrorResponse> | null
    const authErr = payload as Partial<ApiResponse<unknown>> | null

    const fieldErrors =
      extractFieldErrors(coreErr?.details?.fields) ||
      extractFieldErrors(authErr?.errors)

    const mergedFieldErrors =
      Object.keys(fieldErrors).length > 0
        ? fieldErrors
        : extractFieldErrors(authErr?.errors ?? coreErr?.details)

    const fallbackMessage =
      response.status === 429
        ? `Too many requests. Please retry after ${retryAfterSeconds ?? 60} seconds.`
        : response.status === 401
          ? 'Your session has expired. Please sign in again.'
          : response.status === 404
            ? 'Requested resource was not found.'
            : 'Request failed. Please try again.'

    throw new ApiClientError({
      status: response.status,
      code: coreErr?.code ?? (response.status === 429 ? 'RATE_LIMIT_EXCEEDED' : 'HTTP_ERROR'),
      message: coreErr?.message || authErr?.message || fallbackMessage,
      fieldErrors: mergedFieldErrors,
      retryAfterSeconds,
    })
  }

  return payload as T
}
