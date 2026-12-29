'use client'

import { useState, type FormEvent } from 'react'
import Image from 'next/image'
import Link from 'next/link'
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Building2,
  CheckCircle2,
  Eye,
  EyeOff,
  Globe,
  Leaf,
  Loader2,
  Lock,
  LogOut,
  Mail,
  MapPin,
  ShieldCheck,
  Sparkles,
  User,
} from 'lucide-react'
import { useAuth } from '@/components/auth-context'

type AuthMode = 'login' | 'register'

const ORGANIZATION_TYPES = [
  { value: 'RESTAURANT', label: 'Restaurant' },
  { value: 'CATERING', label: 'Catering' },
  { value: 'BANQUET_HALL', label: 'Banquet Hall' },
  { value: 'EVENT_ORGANIZER', label: 'Event Organizer' },
  { value: 'Hotel', label: 'Hotel' },
  { value: 'OTHER', label: 'Other' },
] as const

const COUNTRIES = [
  { code: 'IN', label: 'India (IN)' },
  { code: 'US', label: 'United States (US)' },
  { code: 'GB', label: 'United Kingdom (GB)' },
  { code: 'AE', label: 'United Arab Emirates (AE)' },
  { code: 'SG', label: 'Singapore (SG)' },
  { code: 'CA', label: 'Canada (CA)' },
  { code: 'AU', label: 'Australia (AU)' },
] as const

function utf8ByteLength(value: string): number {
  return new TextEncoder().encode(value).length
}

function isValidEmail(email: string): boolean {
  return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)
}

interface RegisterFormState {
  fullName: string
  email: string
  password: string
  organizationName: string
  organizationType: string
  addressLine: string
  city: string
  state: string
  postalCode: string
  country: string
}

const INITIAL_REGISTER_STATE: RegisterFormState = {
  fullName: '',
  email: '',
  password: '',
  organizationName: '',
  organizationType: 'CATERING',
  addressLine: '',
  city: '',
  state: '',
  postalCode: '',
  country: 'IN',
}

export default function AuthView({ initialMode = 'login' }: { initialMode?: AuthMode }) {
  const { user, accessToken, expiresIn, isAuthenticated, setSession, signOut } = useAuth()
  const [mode, setMode] = useState<AuthMode>(initialMode)

  // Login state
  const [loginEmail, setLoginEmail] = useState('')
  const [loginPassword, setLoginPassword] = useState('')
  const [showLoginPassword, setShowLoginPassword] = useState(false)
  const [loginError, setLoginError] = useState<string | null>(null)
  const [loginFieldErrors, setLoginFieldErrors] = useState<Record<string, string>>({})
  const [loginLoading, setLoginLoading] = useState(false)

  // Register state
  const [reg, setReg] = useState<RegisterFormState>(INITIAL_REGISTER_STATE)
  const [regStep, setRegStep] = useState<1 | 2>(1)
  const [showRegPassword, setShowRegPassword] = useState(false)
  const [regErrors, setRegErrors] = useState<Record<string, string>>({})
  const [regBannerError, setRegBannerError] = useState<string | null>(null)
  const [regSuccessBanner, setRegSuccessBanner] = useState<string | null>(null)
  const [regLoading, setRegLoading] = useState(false)

  const switchMode = (nextMode: AuthMode) => {
    setMode(nextMode)
    setLoginError(null)
    setLoginFieldErrors({})
    setRegBannerError(null)
    setRegErrors({})
    if (nextMode === 'register') {
      setRegSuccessBanner(null)
      setRegStep(1)
    }
  }

  const handleNextRegStep = () => {
    setRegBannerError(null)
    const fullName = reg.fullName.trim()
    const email = reg.email.trim().toLowerCase()
    const password = reg.password
    const stepOneErrors: Record<string, string> = {}

    if (fullName.length < 2 || fullName.length > 100) {
      stepOneErrors.fullName = 'Full name must be between 2 and 100 characters.'
    }
    if (!email || email.length > 254 || !isValidEmail(email)) {
      stepOneErrors.email = 'Please enter a valid email address (max 254 characters).'
    }
    const pwBytes = utf8ByteLength(password)
    if (pwBytes < 8 || pwBytes > 72) {
      stepOneErrors.password = 'Password must be 8–72 UTF-8 bytes.'
    }

    if (Object.keys(stepOneErrors).length > 0) {
      setRegErrors(stepOneErrors)
      return
    }
    setRegErrors({})
    setRegStep(2)
  }

  const updateRegField = (field: keyof RegisterFormState, value: string) => {
    setReg((prev) => ({ ...prev, [field]: value }))
    setRegErrors((prev) => {
      if (!prev[field] && !prev[`organization.${field}`]) return prev
      const next = { ...prev }
      delete next[field]
      delete next[`organization.${field}`]
      return next
    })
  }

  const handleRegisterSubmit = async (e: FormEvent) => {
    e.preventDefault()
    setRegBannerError(null)
    setRegSuccessBanner(null)

    const fullName = reg.fullName.trim()
    const email = reg.email.trim().toLowerCase()
    const password = reg.password
    const organizationName = reg.organizationName.trim()
    const addressLine = reg.addressLine.trim()
    const city = reg.city.trim()
    const state = reg.state.trim()
    const postalCode = reg.postalCode.trim()
    const country = reg.country.trim().toUpperCase() || 'IN'

    const clientErrors: Record<string, string> = {}

    if (fullName.length < 2 || fullName.length > 100) {
      clientErrors.fullName = 'Full name must be between 2 and 100 characters.'
    }
    if (!email || email.length > 254 || !isValidEmail(email)) {
      clientErrors.email = 'Please enter a valid email address (max 254 characters).'
    }
    const pwBytes = utf8ByteLength(password)
    if (pwBytes < 8 || pwBytes > 72) {
      clientErrors.password = 'Password must be 8–72 UTF-8 bytes.'
    }
    if (organizationName.length < 2 || organizationName.length > 150) {
      clientErrors['organization.organizationName'] = 'Organization name must be between 2 and 150 characters.'
    }
    if (!ORGANIZATION_TYPES.some((t) => t.value === reg.organizationType)) {
      clientErrors['organization.organizationType'] = 'Please select a valid organization type.'
    }
    if (addressLine.length < 3 || addressLine.length > 200) {
      clientErrors['organization.addressLine'] = 'Address line must be between 3 and 200 characters.'
    }
    if (city.length < 2 || city.length > 100) {
      clientErrors['organization.city'] = 'City must be between 2 and 100 characters.'
    }
    if (state.length > 100) {
      clientErrors['organization.state'] = 'State must be 100 characters or fewer.'
    }
    if (postalCode.length > 20) {
      clientErrors['organization.postalCode'] = 'Postal code must be 20 characters or fewer.'
    }
    if (!/^[A-Z]{2}$/.test(country)) {
      clientErrors['organization.country'] = 'Country must be a 2-letter ISO code (e.g., IN, US, GB).'
    }

    if (Object.keys(clientErrors).length > 0) {
      setRegErrors(clientErrors)
      return
    }

    setRegErrors({})
    setRegLoading(true)

    const payload = {
      fullName,
      email,
      password,
      organization: {
        organizationName,
        organizationType: reg.organizationType,
        addressLine,
        city,
        state: state || undefined,
        postalCode: postalCode || undefined,
        country,
      },
    }

    try {
      const response = await fetch('/api/auth/register', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      })

      if (response.status === 201) {
        setReg(INITIAL_REGISTER_STATE)
        setLoginEmail(email)
        setLoginPassword('')
        setRegSuccessBanner('Account created successfully! Please sign in with your credentials.')
        setMode('login')
        return
      }

      const data = await response.json().catch(() => null)

      if (response.status === 400 && data) {
        const mapped: Record<string, string> = {}
        const rawErrors = data.errors ?? data.fieldErrors ?? data.details
        if (rawErrors && typeof rawErrors === 'object' && !Array.isArray(rawErrors)) {
          for (const [key, value] of Object.entries(rawErrors)) {
            if (typeof value === 'string') mapped[key] = value
            else if (Array.isArray(value) && typeof value[0] === 'string') mapped[key] = value[0]
          }
        }
        setRegErrors(mapped)
        setRegBannerError(data.message || 'Please review the highlighted fields and try again.')
        return
      }

      if (response.status === 409) {
        setRegBannerError(data?.message || 'An account with this email already exists.')
        return
      }

      setRegBannerError(data?.message || 'Unable to create your account right now. Please try again.')
    } catch {
      setRegBannerError('Unable to reach the authentication server (/api/auth/register). Please ensure the backend API is running.')
    } finally {
      setRegLoading(false)
    }
  }

  const handleLoginSubmit = async (e: FormEvent) => {
    e.preventDefault()
    setLoginError(null)
    setRegSuccessBanner(null)

    const email = loginEmail.trim().toLowerCase()
    const password = loginPassword
    const errs: Record<string, string> = {}

    if (!email || !isValidEmail(email)) {
      errs.email = 'Please enter a valid email address.'
    }
    const pwBytes = utf8ByteLength(password)
    if (pwBytes < 1 || pwBytes > 72) {
      errs.password = 'Password must be 1–72 UTF-8 bytes.'
    }

    if (Object.keys(errs).length > 0) {
      setLoginFieldErrors(errs)
      return
    }

    setLoginFieldErrors({})
    setLoginLoading(true)

    try {
      const response = await fetch('/api/auth/login', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ email, password }),
      })

      if (response.status === 401) {
        setLoginError('Invalid email or password')
        return
      }

      const data = await response.json().catch(() => null)

      if (!response.ok || !data?.accessToken || !data?.user) {
        setLoginError('Invalid email or password')
        return
      }

      setSession({
        accessToken: data.accessToken,
        expiresIn: typeof data.expiresIn === 'number' ? data.expiresIn : 3600,
        user: {
          id: data.user.id,
          fullName: data.user.fullName,
          email: data.user.email,
          organizationId: data.user.organizationId,
        },
      })
      setLoginPassword('')
    } catch {
      setLoginError('Unable to reach the authentication server (/api/auth/login). Please ensure the backend API is running.')
    } finally {
      setLoginLoading(false)
    }
  }

  const getRegError = (key: string) => regErrors[key] || regErrors[key.replace('organization.', '')]

  return (
    <div
      className="min-h-screen w-full bg-[#fdf8f2] text-[#231a15] lg:grid lg:grid-cols-[minmax(380px,43%)_1fr]"
      style={{ fontFamily: 'var(--font-inter), Inter, system-ui, sans-serif' }}
    >
      {/* Left Editorial Panel (Matching Warm Cream & Terracotta App Theme) */}
      <aside className="relative overflow-hidden border-b border-[#231a15]/10 bg-gradient-to-br from-[#fdf8f2] via-[#faefe2] to-[#f4dfca] px-6 py-9 text-[#231a15] sm:px-10 lg:flex lg:min-h-screen lg:flex-col lg:justify-between lg:border-b-0 lg:border-r lg:px-12 lg:py-11">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -right-20 -top-20 h-72 w-72 rounded-full bg-[#e59838]/20 blur-3xl"
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute -bottom-24 -left-20 h-80 w-80 rounded-full bg-[#c84b31]/14 blur-3xl"
        />

        <div className="relative z-10 flex flex-col items-start gap-7">
          <Link
            href="/"
            className="inline-flex items-center gap-2 rounded-full border border-[#231a15]/12 bg-white/80 px-3.5 py-1.5 text-xs font-semibold text-[#68584e] shadow-sm transition hover:border-[#c84b31]/35 hover:text-[#c84b31]"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            Back to FoodWise
          </Link>

          <Link href="/" aria-label="FoodWise home" className="block">
            <Image
              src="/foodwise-logo.svg"
              alt="FoodWise"
              width={186}
              height={42}
              className="h-9 w-auto"
              priority
            />
          </Link>

          <div>
            <p className="mb-3 border-l-[3px] border-[#c84b31] pl-3 text-[11px] font-bold uppercase tracking-[1.6px] text-[#231a15]">
              AI Food Demand Platform
            </p>
            <h1
              className="text-3xl font-semibold leading-[1.08] tracking-tight text-[#231a15] sm:text-4xl lg:text-[44px]"
              style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
            >
              Predict Smart.
              <br />
              Prepare Right.
              <br />
              <span className="italic text-[#c84b31]">Waste Less.</span>
            </h1>

            <p className="mt-4 max-w-md text-sm leading-relaxed text-[#68584e] sm:text-[15px]">
              AI-powered food demand forecasting built for restaurants, caterers, banquet halls, and event organizers. Plan accurate quantities before prep begins.
            </p>
          </div>
        </div>

        <div className="relative z-10 mt-8 hidden space-y-4 lg:block">
          <div className="overflow-hidden rounded-3xl border border-[#231a15]/10 bg-white p-2 shadow-[0_18px_40px_rgba(35,26,21,0.1)]">
            <div className="relative h-48 w-full overflow-hidden rounded-2xl">
              <Image
                src="/foodwise-table.png"
                alt="Prepared dishes for a gathering"
                fill
                sizes="40vw"
                className="object-cover"
              />
              <div className="absolute inset-0 bg-gradient-to-t from-[#231a15]/68 via-transparent to-transparent" />
              <div className="absolute bottom-3 left-3.5 flex items-center gap-2 text-xs font-medium text-[#fdf8f2]">
                <Sparkles className="h-3.5 w-3.5 text-[#f4b860]" />
                Smarter prep plans built around your menu & guest count
              </div>
            </div>
          </div>

          <p className="flex items-center gap-2 text-xs font-medium text-[#3f6b4b]">
            <Leaf className="h-3.5 w-3.5 text-[#3f6b4b]" />
            Trusted by kitchens planning with foresight.
          </p>
        </div>
      </aside>

      {/* Right Clean Minimalist Panel (Inspired by Screenshot Layout) */}
      <main className="flex items-center justify-center px-5 py-12 sm:px-10 lg:px-14">
        <div className="w-full max-w-[460px]">
          {isAuthenticated && user ? (
            <div className="space-y-6 rounded-2xl border border-[#3f6b4b]/25 bg-white p-6 shadow-sm">
              <div className="flex items-start gap-3">
                <ShieldCheck className="mt-0.5 h-6 w-6 shrink-0 text-[#2d5a3f]" />
                <div className="min-w-0 flex-1">
                  <h2
                    className="text-3xl font-semibold text-[#231a15]"
                    style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
                  >
                    Welcome back, {user.fullName}
                  </h2>
                  <p className="mt-1 text-sm font-medium text-[#2d5a3f]">
                    Authenticated via in-memory Bearer JWT session
                  </p>
                  <dl className="mt-4 grid gap-2.5 rounded-xl bg-[#fdf8f2] p-3.5 text-xs text-[#4e4038] sm:grid-cols-2">
                    <div>
                      <dt className="text-[#68584e]">Email</dt>
                      <dd className="truncate font-semibold text-[#231a15]">{user.email}</dd>
                    </div>
                    <div>
                      <dt className="text-[#68584e]">Organization ID</dt>
                      <dd className="truncate font-mono font-semibold text-[#231a15]">{user.organizationId}</dd>
                    </div>
                    <div>
                      <dt className="text-[#68584e]">User ID</dt>
                      <dd className="truncate font-mono font-semibold text-[#231a15]">{user.id}</dd>
                    </div>
                    <div>
                      <dt className="text-[#68584e]">Expires In</dt>
                      <dd className="font-semibold text-[#231a15]">{expiresIn ?? 3600}s</dd>
                    </div>
                  </dl>
                  {accessToken && (
                    <p className="mt-3 text-[11px] text-[#68584e]">
                      Token stored strictly in React state (never localStorage).
                    </p>
                  )}
                </div>
              </div>

              <div className="flex flex-wrap gap-3">
                <Link
                  href="/#estimator"
                  className="inline-flex flex-1 items-center justify-center gap-2 rounded-xl bg-[#c84b31] px-4 py-3 text-sm font-semibold text-white transition hover:bg-[#a63a24]"
                >
                  Open Event Estimator <ArrowRight className="h-4 w-4" />
                </Link>
                <button
                  type="button"
                  onClick={signOut}
                  className="inline-flex items-center justify-center gap-2 rounded-xl border border-[#231a15]/15 bg-white px-5 py-3 text-sm font-semibold text-[#231a15] transition hover:bg-[#f6ece0]"
                >
                  <LogOut className="h-4 w-4" /> Sign Out
                </button>
              </div>
            </div>
          ) : mode === 'login' ? (
            /* VIEW 2: LOGIN FORM (Clean Screenshot Layout) */
            <form onSubmit={handleLoginSubmit} noValidate className="space-y-6">
              <div>
                <h2
                  className="text-[40px] font-semibold leading-tight tracking-tight text-[#231a15]"
                  style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
                >
                  Welcome back
                </h2>
                <p className="mt-2 text-[15px] text-[#68584e]">
                  Sign in to your FoodWise account.
                </p>
              </div>

              {/* Google One-Click Login UI */}
              <div className="space-y-4">
                <button
                  type="button"
                  onClick={() =>
                    setLoginError('Google one-click sign-in UI is ready. Connect your OAuth backend endpoint to enable it.')
                  }
                  className="inline-flex w-full cursor-pointer items-center justify-center gap-3 rounded-xl border border-[#231a15]/15 bg-white px-4 py-3 text-sm font-semibold text-[#231a15] shadow-sm transition hover:border-[#231a15]/30 hover:bg-[#fdf8f2]"
                >
                  <svg className="h-5 w-5" viewBox="0 0 24 24" aria-hidden="true">
                    <path
                      fill="#4285F4"
                      d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.27-4.74 3.27-8.1Z"
                    />
                    <path
                      fill="#34A853"
                      d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23Z"
                    />
                    <path
                      fill="#FBBC05"
                      d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18A11 11 0 0 0 1 12c0 1.77.43 3.45 1.18 4.93l3.66-2.84Z"
                    />
                    <path
                      fill="#EA4335"
                      d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53Z"
                    />
                  </svg>
                  Continue with Google
                </button>
                <div className="flex items-center gap-3 text-xs text-[#68584e]">
                  <span className="h-px flex-1 bg-[#231a15]/12" />
                  <span>or continue with email</span>
                  <span className="h-px flex-1 bg-[#231a15]/12" />
                </div>
              </div>

              {regSuccessBanner && (
                <div
                  role="status"
                  className="flex items-start gap-2.5 rounded-xl border border-[#3f6b4b]/30 bg-[#eef7f0] px-4 py-3 text-sm text-[#244c2e]"
                >
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#3f6b4b]" />
                  <span>{regSuccessBanner}</span>
                </div>
              )}

              {loginError && (
                <div
                  role="alert"
                  className="flex items-start gap-2.5 rounded-xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]"
                >
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{loginError}</span>
                </div>
              )}

              <div className="space-y-4">
                <div>
                  <label htmlFor="login-email" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Email address
                  </label>
                  <div className="relative flex items-center">
                    <Mail className="pointer-events-none absolute left-3.5 h-4 w-4 text-[#68584e]" />
                    <input
                      id="login-email"
                      type="email"
                      autoComplete="email"
                      required
                      maxLength={254}
                      value={loginEmail}
                      onChange={(e) => {
                        setLoginEmail(e.target.value)
                        setLoginFieldErrors((prev) => ({ ...prev, email: '' }))
                      }}
                      placeholder="you@organization.com"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white py-3 pl-10 pr-4 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                    />
                  </div>
                  {loginFieldErrors.email && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">{loginFieldErrors.email}</p>
                  )}
                </div>

                <div>
                  <label htmlFor="login-password" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Password
                  </label>
                  <div className="relative flex items-center">
                    <Lock className="pointer-events-none absolute left-3.5 h-4 w-4 text-[#68584e]" />
                    <input
                      id="login-password"
                      type={showLoginPassword ? 'text' : 'password'}
                      autoComplete="current-password"
                      required
                      value={loginPassword}
                      onChange={(e) => {
                        setLoginPassword(e.target.value)
                        setLoginFieldErrors((prev) => ({ ...prev, password: '' }))
                      }}
                      placeholder="Enter your password"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white py-3 pl-10 pr-11 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                    />
                    <button
                      type="button"
                      onClick={() => setShowLoginPassword((prev) => !prev)}
                      aria-label={showLoginPassword ? 'Hide password' : 'Show password'}
                      className="absolute right-0 flex h-full items-center px-3.5 text-[#68584e] hover:text-[#231a15]"
                    >
                      {showLoginPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                    </button>
                  </div>
                  {loginFieldErrors.password && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">{loginFieldErrors.password}</p>
                  )}
                </div>
              </div>

              <button
                type="submit"
                disabled={loginLoading}
                style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
                className="inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl px-4 py-3.5 text-sm font-semibold shadow-sm transition hover:opacity-92 disabled:cursor-not-allowed disabled:opacity-65"
              >
                {loginLoading ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" /> Signing in…
                  </>
                ) : (
                  <>
                    Sign In <ArrowRight className="h-4 w-4" />
                  </>
                )}
              </button>

              <p className="text-center text-sm text-[#68584e]">
                Don&apos;t have an account?{' '}
                <button
                  type="button"
                  onClick={() => switchMode('register')}
                  style={{ color: '#c84b31' }}
                  className="cursor-pointer font-semibold hover:underline"
                >
                  Sign up
                </button>
              </p>
            </form>
          ) : (
            /* VIEW 1: COMBINED REGISTRATION FORM (Clean Screenshot Layout) */
            <form onSubmit={handleRegisterSubmit} noValidate className="space-y-6">
              <div>
                <h2
                  className="text-[38px] font-semibold leading-tight tracking-tight text-[#231a15]"
                  style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
                >
                  Create an account
                </h2>
                <p className="mt-1.5 text-sm text-[#68584e]">
                  {regStep === 1
                    ? 'Step 1 of 2 · User Account Details'
                    : 'Step 2 of 2 · Organization Details'}
                </p>
                {/* Step progress indicator matching screenshot */}
                <div className="mt-4 grid grid-cols-2 gap-2">
                  <div className="h-0.5 rounded-full bg-[#c84b31]" />
                  <div
                    className={`h-0.5 rounded-full transition-colors ${
                      regStep === 2 ? 'bg-[#2d5a3f]' : 'bg-[#231a15]/15'
                    }`}
                  />
                </div>
              </div>

              {regStep === 1 && (
                /* Google One-Click Sign-Up UI (Step 1 only) */
                <div className="space-y-4">
                  <button
                    type="button"
                    onClick={() =>
                      setRegBannerError('Google one-click sign-up UI is ready. Connect your OAuth backend endpoint to enable it.')
                    }
                    className="inline-flex w-full cursor-pointer items-center justify-center gap-3 rounded-xl border border-[#231a15]/15 bg-white px-4 py-3 text-sm font-semibold text-[#231a15] shadow-sm transition hover:border-[#231a15]/30 hover:bg-[#fdf8f2]"
                  >
                    <svg className="h-5 w-5" viewBox="0 0 24 24" aria-hidden="true">
                      <path
                        fill="#4285F4"
                        d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.27-4.74 3.27-8.1Z"
                      />
                      <path
                        fill="#34A853"
                        d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23Z"
                      />
                      <path
                        fill="#FBBC05"
                        d="M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18A11 11 0 0 0 1 12c0 1.77.43 3.45 1.18 4.93l3.66-2.84Z"
                      />
                      <path
                        fill="#EA4335"
                        d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53Z"
                      />
                    </svg>
                    Continue with Google
                  </button>
                  <div className="flex items-center gap-3 text-xs text-[#68584e]">
                    <span className="h-px flex-1 bg-[#231a15]/12" />
                    <span>or continue with email</span>
                    <span className="h-px flex-1 bg-[#231a15]/12" />
                  </div>
                </div>
              )}

              {regBannerError && (
                <div
                  role="alert"
                  className="flex items-start gap-2.5 rounded-xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]"
                >
                  <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                  <span>{regBannerError}</span>
                </div>
              )}

              {/* Section A — User Account Details (Step 1) */}
              <div className={regStep === 1 ? 'space-y-3.5' : 'hidden'}>
                <p className="text-xs font-bold uppercase tracking-wider text-[#c84b31]">
                  Section A — User Account Details
                </p>

                <div>
                  <label htmlFor="reg-fullName" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Full name
                  </label>
                  <div className="relative flex items-center">
                    <User className="pointer-events-none absolute left-3.5 h-4 w-4 text-[#68584e]" />
                    <input
                      id="reg-fullName"
                      type="text"
                      required
                      maxLength={100}
                      value={reg.fullName}
                      onChange={(e) => updateRegField('fullName', e.target.value)}
                      placeholder="Your full name"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white py-2.5 pl-10 pr-4 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
                    />
                  </div>
                  {getRegError('fullName') && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">{getRegError('fullName')}</p>
                  )}
                </div>

                <div>
                  <label htmlFor="reg-email" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Email address
                  </label>
                  <div className="relative flex items-center">
                    <Mail className="pointer-events-none absolute left-3.5 h-4 w-4 text-[#68584e]" />
                    <input
                      id="reg-email"
                      type="email"
                      autoComplete="email"
                      required
                      maxLength={254}
                      value={reg.email}
                      onChange={(e) => updateRegField('email', e.target.value)}
                      placeholder="you@example.com"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white py-2.5 pl-10 pr-4 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
                    />
                  </div>
                  {getRegError('email') && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">{getRegError('email')}</p>
                  )}
                </div>

                <div>
                  <label htmlFor="reg-password" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Password
                  </label>
                  <div className="relative flex items-center">
                    <Lock className="pointer-events-none absolute left-3.5 h-4 w-4 text-[#68584e]" />
                    <input
                      id="reg-password"
                      type={showRegPassword ? 'text' : 'password'}
                      autoComplete="new-password"
                      required
                      value={reg.password}
                      onChange={(e) => updateRegField('password', e.target.value)}
                      placeholder="Create a password"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white py-2.5 pl-10 pr-11 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
                    />
                    <button
                      type="button"
                      onClick={() => setShowRegPassword((prev) => !prev)}
                      aria-label={showRegPassword ? 'Hide password' : 'Show password'}
                      className="absolute right-0 flex h-full items-center px-3.5 text-[#68584e] hover:text-[#231a15]"
                    >
                      {showRegPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
                    </button>
                  </div>
                  <p className="mt-1 text-xs text-[#68584e]">8–72 characters</p>
                  {getRegError('password') && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">{getRegError('password')}</p>
                  )}
                </div>
              </div>

              {/* Section B — Organization Details (Step 2) */}
              <div className={regStep === 2 ? 'space-y-3.5' : 'hidden'}>
                <p className="text-xs font-bold uppercase tracking-wider text-[#2d5a3f]">
                  Section B — Organization Details
                </p>

                <div>
                  <label htmlFor="reg-orgName" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Organization name
                  </label>
                  <div className="relative flex items-center">
                    <Building2 className="pointer-events-none absolute left-3.5 h-4 w-4 text-[#68584e]" />
                    <input
                      id="reg-orgName"
                      type="text"
                      required
                      maxLength={150}
                      value={reg.organizationName}
                      onChange={(e) => updateRegField('organizationName', e.target.value)}
                      placeholder="Rahul Catering Services"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white py-2.5 pl-10 pr-4 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                    />
                  </div>
                  {getRegError('organization.organizationName') && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">
                      {getRegError('organization.organizationName')}
                    </p>
                  )}
                </div>

                <div>
                  <label htmlFor="reg-orgType" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Organization type
                  </label>
                  <select
                    id="reg-orgType"
                    required
                    value={reg.organizationType}
                    onChange={(e) => updateRegField('organizationType', e.target.value)}
                    className="w-full rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2.5 text-sm text-[#231a15] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                  >
                    {ORGANIZATION_TYPES.map((type) => (
                      <option key={type.value} value={type.value}>
                        {type.label}
                      </option>
                    ))}
                  </select>
                  {getRegError('organization.organizationType') && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">
                      {getRegError('organization.organizationType')}
                    </p>
                  )}
                </div>

                <div>
                  <label htmlFor="reg-addressLine" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                    Address line
                  </label>
                  <div className="relative flex items-center">
                    <MapPin className="pointer-events-none absolute left-3.5 h-4 w-4 text-[#68584e]" />
                    <input
                      id="reg-addressLine"
                      type="text"
                      required
                      maxLength={200}
                      value={reg.addressLine}
                      onChange={(e) => updateRegField('addressLine', e.target.value)}
                      placeholder="Street address, building, landmark"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white py-2.5 pl-10 pr-4 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                    />
                  </div>
                  {getRegError('organization.addressLine') && (
                    <p className="mt-1 text-xs font-medium text-[#c84b31]">
                      {getRegError('organization.addressLine')}
                    </p>
                  )}
                </div>

                <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
                  <div>
                    <label htmlFor="reg-city" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                      City
                    </label>
                    <input
                      id="reg-city"
                      type="text"
                      required
                      maxLength={100}
                      value={reg.city}
                      onChange={(e) => updateRegField('city', e.target.value)}
                      placeholder="Bengaluru"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2.5 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                    />
                    {getRegError('organization.city') && (
                      <p className="mt-1 text-xs font-medium text-[#c84b31]">
                        {getRegError('organization.city')}
                      </p>
                    )}
                  </div>

                  <div>
                    <label htmlFor="reg-state" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                      State <span className="text-xs font-normal text-[#68584e]">(Optional)</span>
                    </label>
                    <input
                      id="reg-state"
                      type="text"
                      maxLength={100}
                      value={reg.state}
                      onChange={(e) => updateRegField('state', e.target.value)}
                      placeholder="Karnataka"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2.5 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                    />
                    {getRegError('organization.state') && (
                      <p className="mt-1 text-xs font-medium text-[#c84b31]">
                        {getRegError('organization.state')}
                      </p>
                    )}
                  </div>
                </div>

                <div className="grid grid-cols-1 gap-3.5 sm:grid-cols-2">
                  <div>
                    <label htmlFor="reg-postalCode" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                      Postal code <span className="text-xs font-normal text-[#68584e]">(Optional)</span>
                    </label>
                    <input
                      id="reg-postalCode"
                      type="text"
                      maxLength={20}
                      value={reg.postalCode}
                      onChange={(e) => updateRegField('postalCode', e.target.value)}
                      placeholder="560001"
                      className="w-full rounded-xl border border-[#231a15]/15 bg-white px-3.5 py-2.5 text-sm text-[#231a15] placeholder:text-[#9a8b82] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                    />
                    {getRegError('organization.postalCode') && (
                      <p className="mt-1 text-xs font-medium text-[#c84b31]">
                        {getRegError('organization.postalCode')}
                      </p>
                    )}
                  </div>

                  <div>
                    <label htmlFor="reg-country" className="mb-1.5 block text-sm font-semibold text-[#231a15]">
                      Country
                    </label>
                    <div className="relative flex items-center">
                      <Globe className="pointer-events-none absolute left-3 h-4 w-4 text-[#68584e]" />
                      <select
                        id="reg-country"
                        required
                        value={reg.country}
                        onChange={(e) => updateRegField('country', e.target.value)}
                        className="w-full rounded-xl border border-[#231a15]/15 bg-white py-2.5 pl-9 pr-3 text-sm text-[#231a15] focus:border-[#2d5a3f] focus:outline-none focus:ring-2 focus:ring-[#2d5a3f]/15"
                      >
                        {COUNTRIES.map((country) => (
                          <option key={country.code} value={country.code}>
                            {country.label}
                          </option>
                        ))}
                      </select>
                    </div>
                    {getRegError('organization.country') && (
                      <p className="mt-1 text-xs font-medium text-[#c84b31]">
                        {getRegError('organization.country')}
                      </p>
                    )}
                  </div>
                </div>
              </div>

              {regStep === 1 ? (
                <button
                  type="button"
                  onClick={handleNextRegStep}
                  style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
                  className="inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl px-4 py-3.5 text-sm font-semibold shadow-sm transition hover:opacity-92"
                >
                  Continue to Organization <ArrowRight className="h-4 w-4" />
                </button>
              ) : (
                <div className="flex gap-3">
                  <button
                    type="button"
                    onClick={() => setRegStep(1)}
                    className="inline-flex cursor-pointer items-center justify-center gap-1.5 rounded-xl border border-[#231a15]/15 bg-white px-4 py-3.5 text-sm font-semibold text-[#231a15] transition hover:bg-[#f6ece0]"
                  >
                    <ArrowLeft className="h-4 w-4" /> Back
                  </button>
                  <button
                    type="submit"
                    disabled={regLoading}
                    style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
                    className="inline-flex flex-1 cursor-pointer items-center justify-center gap-2 rounded-xl px-4 py-3.5 text-sm font-semibold shadow-sm transition hover:opacity-92 disabled:cursor-not-allowed disabled:opacity-65"
                  >
                    {regLoading ? (
                      <>
                        <Loader2 className="h-4 w-4 animate-spin" /> Creating account…
                      </>
                    ) : (
                      <>
                        Create Account <ArrowRight className="h-4 w-4" />
                      </>
                    )}
                  </button>
                </div>
              )}

              <p className="text-center text-sm text-[#68584e]">
                Already have an account?{' '}
                <button
                  type="button"
                  onClick={() => switchMode('login')}
                  style={{ color: '#2d5a3f' }}
                  className="cursor-pointer font-semibold hover:underline"
                >
                  Sign in
                </button>
              </p>
            </form>
          )}
        </div>
      </main>
    </div>
  )
}
