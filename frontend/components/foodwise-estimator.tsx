'use client'

import { useMemo, useState } from 'react'
import Image from 'next/image'
import { ArrowRight, Minus, Plus } from 'lucide-react'

const eventTypes = ['Wedding', 'Corporate', 'Party'] as const
const menu = [
  { name: 'Paneer tikka', category: 'Starter · vegetarian', base: 28, unit: 'kg', maxAt800: 90, image: '/dishes/paneer-tikka.jpg' },
  { name: 'Dal makhani', category: 'Main · vegetarian', base: 42, unit: 'litres', maxAt800: 135, image: '/dishes/dal-makhani.jpg' },
  { name: 'Jeera rice', category: 'Main · grains', base: 36, unit: 'kg', maxAt800: 116, image: '/dishes/jeera-rice.jpg' },
]

type EventType = (typeof eventTypes)[number]

export default function FoodWiseEstimator() {
  const [guests, setGuests] = useState(250)
  const [eventType, setEventType] = useState<EventType>('Wedding')
  const factor = eventType === 'Corporate' ? 0.86 : eventType === 'Party' ? 0.74 : 1
  const estimates = useMemo(
    () =>
      menu.map((dish) => {
        const amount = Math.round((dish.base * guests * factor) / 250)
        const pct = Math.min(100, Math.max(8, Math.round((amount / dish.maxAt800) * 100)))
        return { ...dish, amount, pct }
      }),
    [guests, factor],
  )

  return (
    <div className="estimator-panel">
      <div className="estimator-head">
        <div>
          <span className="eyebrow-label">QUICK ESTIMATE</span>
          <h3>Plan for your event</h3>
        </div>
        <span className="live-status">
          <i />
          Updates live
        </span>
      </div>
      <div className="estimate-controls">
        <div className="field-heading">
          <span>Event type</span>
          <span>Choose the closest fit</span>
        </div>
        <div className="event-options" role="group" aria-label="Event type">
          {eventTypes.map((type) => (
            <button
              key={type}
              type="button"
              onClick={() => setEventType(type)}
              aria-pressed={eventType === type}
              className={eventType === type ? 'event-option selected' : 'event-option'}
            >
              {type}
            </button>
          ))}
        </div>
        <div className="field-heading guest-label">
          <label htmlFor="guest-count">Expected guests</label>
          <span>From 50 to 800</span>
        </div>
        <div className="guest-stepper">
          <button
            type="button"
            aria-label="Decrease guest count by 25"
            onClick={() => setGuests((count) => Math.max(50, count - 25))}
            disabled={guests <= 50}
          >
            <Minus aria-hidden="true" />
          </button>
          <output htmlFor="guest-count" className="guest-total">
            {guests}
            <small> people</small>
          </output>
          <button
            type="button"
            aria-label="Increase guest count by 25"
            onClick={() => setGuests((count) => Math.min(800, count + 25))}
            disabled={guests >= 800}
          >
            <Plus aria-hidden="true" />
          </button>
        </div>
        <input
          id="guest-count"
          className="guest-range"
          type="range"
          min="50"
          max="800"
          step="25"
          value={guests}
          onChange={(event) => setGuests(Number(event.target.value))}
        />
        <div className="range-scale">
          <span>50 guests</span>
          <span>800 guests</span>
        </div>
      </div>
      <div className="estimate-table" aria-live="polite" aria-atomic="false">
        <div className="table-heading">
          <span>DISH</span>
          <span>STARTING QUANTITY</span>
        </div>
        {estimates.map((dish, index) => (
          <div className="estimate-row" key={dish.name}>
            <div className="estimate-row-main">
              <div className="dish-info">
                <span className="dish-thumb">
                  <Image
                    src={dish.image}
                    alt={dish.name}
                    width={48}
                    height={48}
                    className="dish-thumb-img"
                  />
                </span>
                <div className="dish-meta">
                  <span className="dish-title">{dish.name}</span>
                  <span className="dish-category">{dish.category}</span>
                </div>
              </div>
              <strong className="tabular-nums">
                {dish.amount} <small>{dish.unit}</small>
              </strong>
            </div>
            <div className="estimate-bar-track" aria-hidden="true">
              <div
                className={`estimate-bar-fill bar-${index}`}
                style={{ width: `${dish.pct}%` }}
              />
            </div>
          </div>
        ))}
      </div>
      <p className="estimate-disclaimer">
        Illustrative planning figures. A full forecast accounts for menu, service style, timing, and guest mix.
      </p>
      <a className="text-link" href="mailto:hello@foodwise.ai?subject=FoodWise%20event%20planning">
        Talk through an event <ArrowRight aria-hidden="true" />
      </a>
    </div>
  )
}
