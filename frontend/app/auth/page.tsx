import type { Metadata } from 'next'
import AuthView from '@/components/auth-view'

export const metadata: Metadata = {
  title: 'Sign In — FoodWise',
  description: 'Sign in or create an organization account on FoodWise.',
}

export default async function AuthPage({
  searchParams,
}: {
  searchParams: Promise<{ mode?: string }>
}) {
  const params = await searchParams
  const initialMode = params.mode === 'register' ? 'register' : 'login'
  return <AuthView initialMode={initialMode} />
}

