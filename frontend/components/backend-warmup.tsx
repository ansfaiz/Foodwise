'use client'

import { useEffect, useRef } from 'react'
import { getApiBaseUrl } from '@/lib/api/client'

/**
 * Fires a single silent background health check when the app loads so a sleeping
 * Render backend starts waking up immediately while the user browses or signs in.
 */
export default function BackendWarmup() {
  const triggeredRef = useRef(false)

  useEffect(() => {
    if (triggeredRef.current) return
    const baseUrl = getApiBaseUrl()
    if (!baseUrl) return

    triggeredRef.current = true
    const controller = new AbortController()
    const timer = setTimeout(() => controller.abort(), 65_000)

    fetch(`${baseUrl}/actuator/health`, {
      method: 'GET',
      cache: 'no-store',
      signal: controller.signal,
    })
      .catch(() => {
        // Silent best-effort warmup; ignore network or abort errors.
      })
      .finally(() => {
        clearTimeout(timer)
      })
  }, [])

  return null
}
