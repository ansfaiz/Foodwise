'use client'

import { useRef, useState } from 'react'
import { useRouter } from 'next/navigation'
import { ArrowRight, Sparkles } from 'lucide-react'

export default function SwipeForecastButton({
  href,
  label = 'Swipe to AI Forecast',
}: {
  href: string
  label?: string
}) {
  const router = useRouter()
  const trackRef = useRef<HTMLDivElement>(null)
  const [dragging, setDragging] = useState(false)
  const [offsetX, setOffsetX] = useState(0)
  const [triggered, setTriggered] = useState(false)
  const startXRef = useRef(0)
  const maxTravelRef = useRef(0)
  const movedRef = useRef(false)

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (triggered || !trackRef.current) return
    e.currentTarget.setPointerCapture(e.pointerId)
    startXRef.current = e.clientX
    movedRef.current = false
    maxTravelRef.current = Math.max(0, trackRef.current.clientWidth - 52)
    setDragging(true)
  }

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!dragging || triggered) return
    const delta = e.clientX - startXRef.current
    if (Math.abs(delta) > 4) movedRef.current = true
    const clamped = Math.max(0, Math.min(maxTravelRef.current, delta))
    setOffsetX(clamped)
  }

  const completeSwipe = () => {
    setDragging(false)
    if (maxTravelRef.current > 0 && offsetX >= maxTravelRef.current * 0.65) {
      setOffsetX(maxTravelRef.current)
      setTriggered(true)
      setTimeout(() => router.push(href), 180)
    } else {
      setOffsetX(0)
    }
  }

  const handlePointerUp = () => {
    if (!dragging || triggered) return
    if (!movedRef.current) {
      // Allow a simple click on the track/knob to animate and navigate
      const max = trackRef.current ? Math.max(0, trackRef.current.clientWidth - 52) : 0
      setDragging(false)
      setOffsetX(max)
      setTriggered(true)
      setTimeout(() => router.push(href), 240)
      return
    }
    completeSwipe()
  }

  return (
    <div
      ref={trackRef}
      role="button"
      tabIndex={0}
      aria-label={label}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault()
          router.push(href)
        }
      }}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerUp}
      onPointerCancel={() => {
        setDragging(false)
        setOffsetX(0)
      }}
      style={{
        color: '#ffffff',
        background: 'linear-gradient(135deg, #c84b31 0%, #a83822 100%)',
        touchAction: 'none',
      }}
      className="relative flex h-13 w-full max-w-md cursor-grab select-none items-center justify-center rounded-full px-14 text-sm font-semibold tracking-wide shadow-md transition hover:brightness-110 hover:shadow-lg active:cursor-grabbing"
    >
      <div
        style={{
          backgroundColor: '#ffffff',
          color: '#c84b31',
          transform: `translateX(${offsetX}px)`,
          transition: dragging ? 'none' : 'transform 260ms cubic-bezier(0.22, 1, 0.36, 1)',
        }}
        className="absolute left-1.5 flex h-10 w-10 items-center justify-center rounded-full shadow-sm"
      >
        <Sparkles className="h-4 w-4" />
      </div>

      <span className="pointer-events-none transition-opacity duration-200" style={{ opacity: triggered ? 0.6 : 1 }}>
        {triggered ? 'Opening Forecast…' : label}
      </span>

      <ArrowRight className="pointer-events-none absolute right-4 h-4 w-4 opacity-80" />
    </div>
  )
}
