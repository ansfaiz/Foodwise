'use client'

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { AuthUser } from '@/lib/types/api'

export type { AuthUser }

export interface AuthSession {
  accessToken: string
  expiresIn: number
  user: AuthUser
  expiresAt?: number
}

interface AuthContextValue {
  accessToken: string | null
  expiresIn: number | null
  user: AuthUser | null
  isAuthenticated: boolean
  isHydrated: boolean
  setSession: (session: AuthSession) => void
  signOut: () => void
}

const STORAGE_KEY = 'foodwise_session'
const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [session, setSessionState] = useState<AuthSession | null>(null)
  const [isHydrated, setIsHydrated] = useState(false)

  useEffect(() => {
    try {
      const raw = window.sessionStorage.getItem(STORAGE_KEY)
      if (raw) {
        const parsed = JSON.parse(raw) as AuthSession
        if (parsed?.accessToken && parsed?.user) {
          const expired = typeof parsed.expiresAt === 'number' && Date.now() >= parsed.expiresAt
          if (expired) {
            window.sessionStorage.removeItem(STORAGE_KEY)
          } else {
            setSessionState(parsed)
          }
        }
      }
    } catch {
      // Ignore storage errors
    } finally {
      setIsHydrated(true)
    }
  }, [])

  const setSession = useCallback((next: AuthSession) => {
    const withExpiry: AuthSession = {
      ...next,
      expiresAt: next.expiresAt ?? Date.now() + next.expiresIn * 1000,
    }
    setSessionState(withExpiry)
    try {
      window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(withExpiry))
    } catch {
      // Ignore storage errors
    }
  }, [])

  const signOut = useCallback(() => {
    setSessionState(null)
    try {
      window.sessionStorage.removeItem(STORAGE_KEY)
    } catch {
      // Ignore storage errors
    }
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      accessToken: session?.accessToken ?? null,
      expiresIn: session?.expiresIn ?? null,
      user: session?.user ?? null,
      isAuthenticated: Boolean(session?.accessToken && session?.user),
      isHydrated,
      setSession,
      signOut,
    }),
    [session, isHydrated, setSession, signOut],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) {
    throw new Error('useAuth must be used within an AuthProvider')
  }
  return ctx
}
