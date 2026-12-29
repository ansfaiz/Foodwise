'use client'

import { createContext, useCallback, useContext, useMemo, useState } from 'react'

export interface AuthUser {
  id: string
  fullName: string
  email: string
  organizationId: string
}

export interface AuthSession {
  accessToken: string
  expiresIn: number
  user: AuthUser
}

interface AuthContextValue {
  accessToken: string | null
  expiresIn: number | null
  user: AuthUser | null
  isAuthenticated: boolean
  setSession: (session: AuthSession) => void
  signOut: () => void
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [session, setSessionState] = useState<AuthSession | null>(null)

  const setSession = useCallback((next: AuthSession) => {
    setSessionState(next)
  }, [])

  const signOut = useCallback(() => {
    setSessionState(null)
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      accessToken: session?.accessToken ?? null,
      expiresIn: session?.expiresIn ?? null,
      user: session?.user ?? null,
      isAuthenticated: Boolean(session?.accessToken && session?.user),
      setSession,
      signOut,
    }),
    [session, setSession, signOut],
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

