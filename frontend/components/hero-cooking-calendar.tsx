'use client'

import { motion } from 'framer-motion'
import { CalendarDays, Users } from 'lucide-react'

const WEEKDAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
const CALENDAR_DAYS = [
  { label: '30', muted: true },
  { label: '1' },
  { label: '2' },
  { label: '3' },
  { label: '4' },
  { label: '5' },
  { label: '6' },
  { label: '7' },
  { label: '8' },
  { label: '9' },
  { label: '10' },
  { label: '11' },
  { label: '12' },
  { label: '13' },
  { label: '14' },
  { label: '15', highlight: true },
  { label: '16' },
  { label: '17' },
  { label: '18' },
  { label: '19' },
  { label: '20' },
  { label: '21' },
  { label: '22' },
  { label: '23' },
  { label: '24' },
  { label: '25' },
  { label: '26' },
  { label: '27' },
]

const STICKY_NOTES = [
  {
    event: 'Saturday Reception',
    guests: '250 guests',
    dishes: 'Paneer Tikka · Dal Makhani · Jeera Rice',
    bg: 'linear-gradient(145deg, #fff6f2 0%, #fde7df 100%)',
    border: '#f0c4b6',
    pin: '#c84b31',
    position: 'left-3 top-[16%] sm:left-4',
    rotate: -4,
    delay: 1.25,
  },
  {
    event: 'Corporate Lunch',
    guests: '120 guests',
    dishes: 'Butter Naan · Mix Veg · Gulab Jamun',
    bg: 'linear-gradient(145deg, #f3faf5 0%, #def0e4 100%)',
    border: '#b7dac5',
    pin: '#2d5a3f',
    position: 'right-3 top-[38%] sm:right-4',
    rotate: 3.5,
    delay: 1.5,
  },
  {
    event: 'Festival Dinner',
    guests: '320 guests',
    dishes: 'Shahi Paneer · Pulao · Gajar Halwa',
    bg: 'linear-gradient(145deg, #fffaf0 0%, #faebd0 100%)',
    border: '#ebd09b',
    pin: '#c98a22',
    position: 'left-6 bottom-5 sm:left-10',
    rotate: -2.5,
    delay: 1.75,
  },
] as const

export default function HeroCookingCalendar() {
  return (
    <div className="relative mx-auto w-full max-w-[560px] py-2 lg:-mt-15">
      {/* Main tilted calendar window (2D tilt keeps text razor-sharp) */}
      <motion.div
        initial={{ opacity: 0, x: -70, rotate: -10, scale: 0.94 }}
        animate={{ opacity: 1, x: 0, rotate: -1.8, scale: 1 }}
        whileHover={{ rotate: 0, y: -4 }}
        transition={{ duration: 1.35, ease: [0.22, 1, 0.36, 1] }}
        className="relative overflow-hidden rounded-3xl border border-[#231a15]/12 bg-[#fffdf9] shadow-[18px_28px_52px_rgba(35,26,21,0.14),0_4px_12px_rgba(35,26,21,0.06)]"
      >
        {/* Window top bar */}
        <div className="flex items-center justify-between border-b border-[#231a15]/10 bg-[#faf4ec] px-4 py-3">
          <div className="flex items-center gap-1.5">
            <span className="h-2.5 w-2.5 rounded-full bg-[#c84b31]" />
            <span className="h-2.5 w-2.5 rounded-full bg-[#e59838]" />
            <span className="h-2.5 w-2.5 rounded-full bg-[#3f6b4b]" />
          </div>

          <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#53463e]">
            <CalendarDays className="h-3.5 w-3.5 text-[#c84b31]" />
            Prep Calendar
          </div>

          <div className="flex items-center rounded-lg border border-[#231a15]/10 bg-white p-0.5 text-[10px] font-semibold">
            <span className="rounded-md px-2 py-0.5 text-[#68584e]">Day</span>
            <span
              style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
              className="rounded-md px-2 py-0.5"
            >
              Month
            </span>
          </div>
        </div>

        {/* Weekday headers */}
        <div className="grid grid-cols-7 border-b border-[#231a15]/8 bg-[#fdfaf5] text-center">
          {WEEKDAYS.map((day) => (
            <div key={day} className="py-2 text-[10px] font-bold uppercase tracking-wider text-[#8a796e]">
              {day}
            </div>
          ))}
        </div>

        {/* Calendar grid */}
        <div className="relative grid grid-cols-7 divide-x divide-y divide-[#231a15]/6 bg-white">
          {CALENDAR_DAYS.map((cell, idx) => (
            <div
              key={`${cell.label}-${idx}`}
              className="flex h-[82px] flex-col items-end p-2 sm:h-[96px]"
            >
              {cell.highlight ? (
                <span
                  style={{ color: '#ffffff', backgroundColor: '#231a15' }}
                  className="inline-flex h-6 w-6 items-center justify-center rounded-full text-[11px] font-bold ring-2 ring-[#c84b31]/55 ring-offset-2"
                >
                  {cell.label}
                </span>
              ) : (
                <span
                  className={`text-[11px] font-medium ${
                    cell.muted ? 'text-[#c2b5ab]' : 'text-[#53463e]'
                  }`}
                >
                  {cell.label}
                </span>
              )}
            </div>
          ))}

          {/* Pinned sticky notes */}
          {STICKY_NOTES.map((item) => (
            <motion.div
              key={item.event}
              initial={{ opacity: 0, scale: 0.72, y: -18, rotate: item.rotate * 1.6 }}
              animate={{ opacity: 1, scale: 1, y: 0, rotate: item.rotate }}
              whileHover={{ scale: 1.06, rotate: 0, zIndex: 40 }}
              transition={{
                type: 'spring',
                stiffness: 260,
                damping: 20,
                delay: item.delay,
              }}
              style={{
                background: item.bg,
                borderColor: item.border,
              }}
              className={`absolute z-20 w-[176px] cursor-pointer rounded-2xl border p-3 shadow-[0_14px_26px_rgba(35,26,21,0.16)] sm:w-[204px] sm:p-3.5 ${item.position}`}
            >
              <span
                aria-hidden="true"
                style={{ backgroundColor: item.pin }}
                className="absolute -top-2 left-1/2 h-4 w-4 -translate-x-1/2 rounded-full border-2 border-white shadow-sm"
              />

              <p className="pt-1 text-xs font-bold leading-snug text-[#231a15] sm:text-[13px]">
                {item.event}
              </p>

              <p
                style={{ color: item.pin }}
                className="mt-1 inline-flex items-center gap-1 text-[11px] font-bold"
              >
                <Users className="h-3 w-3 shrink-0" />
                {item.guests}
              </p>

              <p className="mt-1.5 border-t border-[#231a15]/8 pt-1.5 text-[11px] leading-snug text-[#53463e]">
                {item.dishes}
              </p>
            </motion.div>
          ))}
        </div>
      </motion.div>
    </div>
  )
}
