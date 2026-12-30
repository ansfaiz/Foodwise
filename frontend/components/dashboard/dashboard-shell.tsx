'use client'

import { useEffect, useState } from 'react'
import { usePathname, useRouter } from 'next/navigation'
import Image from 'next/image'
import Link from 'next/link'
import {
  CalendarPlus,
  History,
  Home,
  LayoutDashboard,
  Loader2,
  LogOut,
  Menu,
  UtensilsCrossed,
  X,
} from 'lucide-react'
import { useAuth } from '@/components/auth-context'

const NAV_ITEMS = [
  { href: '/', label: 'Home', icon: Home },
  { href: '/dashboard', label: 'Overview', icon: LayoutDashboard },
  { href: '/events/new', label: 'Create Event', icon: CalendarPlus },
  { href: '/dishes', label: 'Dishes Catalog', icon: UtensilsCrossed },
  { href: '/history', label: 'History', icon: History },
] as const

export default function DashboardShell({
  title,
  subtitle,
  actions,
  children,
}: {
  title: React.ReactNode
  subtitle?: string
  actions?: React.ReactNode
  children: React.ReactNode
}) {
  const router = useRouter()
  const pathname = usePathname()
  const { user, isAuthenticated, isHydrated, signOut } = useAuth()
  const [sidebarOpen, setSidebarOpen] = useState(false)

  useEffect(() => {
    if (isHydrated && !isAuthenticated) {
      router.replace('/auth?mode=login')
    }
  }, [isHydrated, isAuthenticated, router])

  if (!isHydrated || !isAuthenticated || !user) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#fdf8f2] text-[#231a15]">
        <div className="flex items-center gap-3 rounded-2xl border border-[#231a15]/10 bg-white px-6 py-4 shadow-sm">
          <Loader2 className="h-5 w-5 animate-spin text-[#c84b31]" />
          <span className="text-sm font-medium text-[#68584e]">Loading FoodWise workspace…</span>
        </div>
      </div>
    )
  }

  const orgName =
    user.organizationName ||
    (typeof window !== 'undefined' &&
      window.localStorage.getItem(`foodwise_org_name_${user.email.toLowerCase()}`)) ||
    `Organization #${user.organizationId}`

  const handleSignOut = () => {
    signOut()
    router.push('/auth?mode=login')
  }

  return (
    <div
      className="min-h-screen bg-[#fdf8f2] text-[#231a15]"
      style={{ fontFamily: 'var(--font-inter), Inter, system-ui, sans-serif' }}
    >
      {/* Mobile Header */}
      <header className="sticky top-0 z-30 flex items-center justify-between border-b border-[#231a15]/10 bg-[#fdf8f2]/95 px-4 py-3 backdrop-blur lg:hidden">
        <Link href="/" className="flex items-center">
          <Image src="/foodwise-logo.svg" alt="FoodWise" width={140} height={32} className="h-7 w-auto" />
        </Link>
        <button
          type="button"
          aria-label="Toggle navigation"
          onClick={() => setSidebarOpen((open) => !open)}
          className="rounded-xl border border-[#231a15]/12 bg-white p-2 text-[#231a15]"
        >
          {sidebarOpen ? <X className="h-5 w-5" /> : <Menu className="h-5 w-5" />}
        </button>
      </header>

      <div className="mx-auto flex min-h-screen max-w-[1440px]">
        {/* Sidebar */}
        <aside
          className={`fixed inset-y-0 left-0 z-40 flex w-72 flex-col border-r border-[#231a15]/10 bg-white px-6 py-7 transition-transform lg:sticky lg:top-0 lg:h-screen lg:translate-x-0 ${sidebarOpen ? 'translate-x-0' : '-translate-x-full'
            }`}
        >
          <Link href="/" className="mb-9 flex items-center">
            <Image src="/foodwise-logo.svg" alt="FoodWise" width={182} height={42} className="h-10 w-auto" />
          </Link>

          <nav className="flex-1 space-y-2" aria-label="Dashboard navigation">
            {NAV_ITEMS.map(({ href, label, icon: Icon }) => {
              const active =
                pathname === href ||
                (href !== '/' && href !== '/dashboard' && pathname.startsWith(href))
              return (
                <Link
                  key={href}
                  href={href}
                  onClick={() => setSidebarOpen(false)}
                  style={active ? { color: '#c84b31' } : undefined}
                  className={`flex items-center gap-3.5 rounded-xl px-4 py-3 text-[15px] font-semibold transition ${active
                    ? 'bg-[#fdf0ed] text-[#c84b31] shadow-sm'
                    : 'text-[#53463e] hover:bg-[#fdf8f2] hover:text-[#231a15]'
                    }`}
                >
                  <Icon className="h-5 w-5 shrink-0" />
                  {label}
                </Link>
              )
            })}
          </nav>

          <div className="mt-6 rounded-2xl border border-[#231a15]/12 bg-gradient-to-br from-[#fdf8f2] to-[#f8ede1] p-4 shadow-sm">
            <div className="flex items-center gap-3 border-b border-[#231a15]/10 pb-3">
              <div
                style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
                className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-sm font-bold uppercase shadow-sm"
              >
                {user.fullName.charAt(0)}
              </div>
              <div className="min-w-0">
                <p className="truncate text-[15px] font-semibold text-[#231a15]">{user.fullName}</p>
                <p className="text-xs font-medium text-[#68584e]">Account Profile</p>
              </div>
            </div>

            <dl className="mt-3 space-y-2 text-xs">
              <div>
                <dt className="font-medium uppercase tracking-wider text-[#8a796e]">Organization</dt>
                <dd className="mt-0.5 truncate text-sm font-semibold text-[#231a15]">
                  {user.organizationName || `Organization #${user.organizationId}`}
                </dd>
              </div>
              <div>
                <dt className="font-medium uppercase tracking-wider text-[#8a796e]">Email</dt>
                <dd className="mt-0.5 break-all text-xs font-medium text-[#53463e]">{user.email}</dd>
              </div>
            </dl>

            <button
              type="button"
              onClick={handleSignOut}
              className="mt-4 inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl border border-[#231a15]/15 bg-white px-4 py-2.5 text-sm font-semibold text-[#231a15] transition hover:bg-[#f6ece0]"
            >
              <LogOut className="h-4 w-4" /> Sign Out
            </button>
          </div>
        </aside>

        {/* Backdrop for mobile sidebar */}
        {sidebarOpen && (
          <button
            type="button"
            aria-label="Close navigation"
            onClick={() => setSidebarOpen(false)}
            className="fixed inset-0 z-30 bg-[#231a15]/30 lg:hidden"
          />
        )}

        {/* Main Content */}
        <main className="min-w-0 flex-1 px-4 py-6 sm:px-8 lg:px-10 lg:py-8">
          {/* Premium Restaurant-Inspired Organization Banner (Dashboard Only) */}
          {orgName && pathname === '/dashboard' && (
            <div className="mb-6 flex items-center justify-center gap-3 px-2 sm:mb-7 sm:gap-4">
              <span
                className="h-px min-w-[24px] flex-1 bg-gradient-to-r from-transparent to-[#C93624]/50"
                aria-hidden="true"
              />
              <span
                className="h-1.5 w-1.5 shrink-0 rotate-45 bg-[#C93624]/75 sm:h-2 sm:w-2"
                aria-hidden="true"
              />
              <p
                className="max-w-[75%] break-words text-center text-[26px] font-semibold leading-tight tracking-[1px] text-[#C93624] sm:text-[36px]"
                style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
              >
                {orgName}
              </p>
              <span
                className="h-1.5 w-1.5 shrink-0 rotate-45 bg-[#C93624]/75 sm:h-2 sm:w-2"
                aria-hidden="true"
              />
              <span
                className="h-px min-w-[24px] flex-1 bg-gradient-to-l from-transparent to-[#C93624]/50"
                aria-hidden="true"
              />
            </div>
          )}

          <div className="mb-7 flex flex-col gap-4 border-b border-[#231a15]/10 pb-5 sm:flex-row sm:items-end sm:justify-between">
            <div>
              <h1
                className="text-[32px] font-bold leading-tight tracking-tight text-[#231a15] sm:text-[48px]"
                style={{ fontFamily: 'var(--font-playfair), Georgia, serif' }}
              >
                {title}
              </h1>
              {subtitle && <p className="mt-1.5 text-sm text-[#68584e]">{subtitle}</p>}
            </div>
            {actions && <div className="flex flex-wrap items-center gap-2.5">{actions}</div>}
          </div>

          {children}
        </main>
      </div>
    </div>
  )
}
