'use client'

import { useEffect, useState } from 'react'
import Image from 'next/image'
import { motion, MotionConfig } from 'framer-motion'
import {
  AlertTriangle,
  ArrowDown,
  ArrowRight,
  ArrowUpRight,
  Check,
  ChefHat,
  Flame,
  Leaf,
  Menu,
  SlidersHorizontal,
  Sparkles,
  Sprout,
  Utensils,
  X,
} from 'lucide-react'
import FoodWiseEstimator from '@/components/foodwise-estimator'

const problems = [
  {
    tag: 'SURPLUS',
    title: 'Food prepared, left behind',
    description: 'Over-preparation ties up budget, kitchen hours, and fresh ingredients that could have been saved.',
    icon: Flame,
    tone: '',
  },
  {
    tag: 'SHORTAGES',
    title: 'A favorite runs short',
    description: 'When a signature dish runs out early, even a thoughtful menu can leave guests disappointed.',
    icon: AlertTriangle,
    tone: 'is-accent',
  },
  {
    tag: 'COMPLEXITY',
    title: 'The details keep changing',
    description: 'Guest mix, service time, menu, and season each shift what people actually choose to eat.',
    icon: SlidersHorizontal,
    tone: 'is-fresh',
  },
]

const steps = [
  { number: '01', title: 'Set the event', description: 'Add the date, venue, and the number of guests you expect.' },
  { number: '02', title: 'Shape the menu', description: 'Choose dishes, service style, and the kind of gathering.' },
  { number: '03', title: 'Read the forecast', description: 'See suggested quantities alongside the factors behind them.' },
  { number: '04', title: 'Adjust before prep', description: 'Refine the plan while there is still time to make changes.' },
  { number: '05', title: 'Learn from service', description: 'Record what was served and carry those lessons forward.' },
]

const audiences = [
  {
    label: 'Restaurants',
    title: 'A steadier service.',
    description: 'Plan shift-by-shift quantities around the day, the season, and what your regulars love most.',
    icon: Utensils,
  },
  {
    label: 'Event caterers',
    title: 'Just enough, prepared well.',
    description: 'Build a reliable prep plan tailored to each menu, venue, and guest list.',
    icon: ChefHat,
  },
  {
    label: 'Event planners',
    title: 'Fewer unknowns on the day.',
    description: 'Give hosts and catering teams a shared, confident starting point before service begins.',
    icon: Check,
  },
]

const heroEase = [0.22, 1, 0.36, 1] as const

const heroCopyVariants = {
  hidden: { opacity: 0 },
  visible: {
    opacity: 1,
    transition: {
      staggerChildren: 0.08,
      delayChildren: 0.05,
    },
  },
}

const heroItemVariants = {
  hidden: { opacity: 0, y: 18 },
  visible: {
    opacity: 1,
    y: 0,
    transition: {
      duration: 0.55,
      ease: heroEase,
    },
  },
}

const forecastRowVariants = {
  hidden: { opacity: 0, x: -10 },
  visible: (index: number) => ({
    opacity: 1,
    x: 0,
    transition: {
      duration: 0.4,
      delay: 0.45 + index * 0.09,
      ease: heroEase,
    },
  }),
}

export default function FoodWiseLanding() {
  const [menuOpen, setMenuOpen] = useState(false)
  const [scrolled, setScrolled] = useState(false)
  const [parallaxY, setParallaxY] = useState(0)

  useEffect(() => {
    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches

    const onScroll = () => {
      const y = window.scrollY
      setScrolled(y > 24)
      if (!reducedMotion && y < 900) {
        setParallaxY(y * 0.08)
      }
    }

    onScroll()
    window.addEventListener('scroll', onScroll, { passive: true })
    return () => window.removeEventListener('scroll', onScroll)
  }, [])

  useEffect(() => {
    const targets = document.querySelectorAll<HTMLElement>('[data-reveal]')
    const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches
    if (reducedMotion || !('IntersectionObserver' in window)) return

    document.documentElement.classList.add('motion-ready')
    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return
          entry.target.classList.add('is-visible')
          observer.unobserve(entry.target)
        })
      },
      { threshold: 0.12, rootMargin: '0px 0px -44px 0px' },
    )

    targets.forEach((target, index) => {
      target.style.setProperty('--reveal-delay', `${Math.min(index % 4, 3) * 85}ms`)
      observer.observe(target)
    })

    return () => {
      observer.disconnect()
      document.documentElement.classList.remove('motion-ready')
    }
  }, [])

  const closeMenu = () => setMenuOpen(false)

  return (
    <main>
      <header className={`site-header${scrolled ? ' scrolled' : ''}`}>
        <a className="wordmark" href="#home" aria-label="FoodWise home">
          <Image src="/foodwise-logo.svg" width={220} height={52} alt="FoodWise" priority />
        </a>
        <nav id="mobile-navigation" className={`nav-links${menuOpen ? ' nav-open' : ''}`} aria-label="Main navigation">
          <a href="#how-it-works" onClick={closeMenu}>How it works</a>
          <a href="#features" onClick={closeMenu}>Why FoodWise</a>
          <a href="#who-its-for" onClick={closeMenu}>Who it&apos;s for</a>
          <a href="/dashboard" onClick={closeMenu}>Dashboard</a>
        </nav>
        <div className="nav-actions">
          <a className="nav-text-link" href="#estimator">
            Try the estimate <ArrowUpRight aria-hidden="true" />
          </a>
          <a className="button button-small" href="/auth">
            Plan an event <ArrowRight aria-hidden="true" />
          </a>
        </div>
        <button
          className="mobile-menu"
          type="button"
          aria-label={menuOpen ? 'Close menu' : 'Open menu'}
          aria-expanded={menuOpen}
          aria-controls="mobile-navigation"
          onClick={() => setMenuOpen(!menuOpen)}
        >
          {menuOpen ? <X aria-hidden="true" /> : <Menu aria-hidden="true" />}
        </button>
      </header>

      <MotionConfig reducedMotion="user">
      <div className="hero-shell">
        <section className="hero section-wrap" id="home">
          <motion.div
            className="hero-copy"
            variants={heroCopyVariants}
            initial="hidden"
            animate="visible"
          >
            <motion.div className="eyebrow-pill" variants={heroItemVariants}>
              <span className="eyebrow-dot" />
              FOOD PLANNING, WITH FORESIGHT
            </motion.div>
            <motion.h1 variants={heroItemVariants}>
              Feed the room.
              <br />
              Not the <em>leftovers.</em>
            </motion.h1>
            <motion.p className="hero-description" variants={heroItemVariants}>
              Know how much to prepare before service begins. FoodWise helps kitchens and catering teams plan portions around the people, menu, and moment.
            </motion.p>
            <motion.div className="hero-actions" variants={heroItemVariants}>
              <motion.a
                href="#estimator"
                className="button"
                whileHover={{ scale: 1.02 }}
                whileTap={{ scale: 0.98 }}
              >
                Try an event estimate <ArrowRight aria-hidden="true" />
              </motion.a>
              <motion.a
                href="#how-it-works"
                className="button button-outline"
                whileHover={{ scale: 1.02 }}
                whileTap={{ scale: 0.98 }}
              >
                <ArrowDown aria-hidden="true" />
                How it works
              </motion.a>
            </motion.div>
            <motion.div className="trust-note" variants={heroItemVariants}>
              <Leaf aria-hidden="true" />
              <span>Less guesswork at prep. More good food on the table.</span>
            </motion.div>
            <motion.div className="hero-metrics" variants={heroItemVariants}>
              <div className="hero-metric">
                <strong>50–800</strong>
                <span>Guest scale supported</span>
              </div>
              <span className="hero-metric-divider" aria-hidden="true" />
              <div className="hero-metric">
                <strong>5 steps</strong>
                <span>From menu to prep plan</span>
              </div>
              <span className="hero-metric-divider" aria-hidden="true" />
              <div className="hero-metric">
                <strong>Real-time</strong>
                <span>Quantity adjustments</span>
              </div>
            </motion.div>
          </motion.div>

          <div className="hero-visual">
            <motion.div
              className="floating-badge"
              initial={{ opacity: 0, y: -12, scale: 0.9 }}
              animate={{ opacity: 1, y: [0, -6, 0], scale: 1 }}
              transition={{
                opacity: { duration: 0.45, delay: 0.4, ease: heroEase },
                scale: { duration: 0.45, delay: 0.4, ease: heroEase },
                y: {
                  duration: 4,
                  delay: 0.85,
                  repeat: Infinity,
                  ease: 'easeInOut',
                },
              }}
              whileHover={{ scale: 1.04 }}
            >
              <Sparkles aria-hidden="true" />
              Smart portion forecast
            </motion.div>
            <motion.div
              className="photo-frame"
              initial={{ opacity: 0, y: 44 }}
              animate={{ opacity: 1, y: parallaxY }}
              transition={{ duration: 0.7, delay: 0.1, ease: heroEase }}
            >
              <Image
                src="/foodwise-table.png"
                alt="A table of carefully prepared Indian dishes for a gathering"
                fill
                priority
                sizes="(max-width: 780px) 100vw, 48vw"
                className="hero-photo"
              />
              <div className="photo-caption">A FULL TABLE, PLANNED WITH CARE</div>
            </motion.div>
            <motion.div
              className="forecast-sheet"
              initial={{ opacity: 0, x: 90 }}
              animate={{ opacity: 1, x: 0 }}
              transition={{ duration: 0.8, delay: 0.28, ease: heroEase }}
              whileHover={{ y: -4 }}
            >
              <div className="forecast-header">
                <div>
                  <span className="eyebrow-label">SAMPLE FORECAST</span>
                  <h2>Saturday reception</h2>
                  <p>
                    <span>250 guests</span>
                    <span>7:00 pm service</span>
                  </p>
                </div>
                <motion.span
                  className="forecast-check"
                  aria-label="Example forecast"
                  initial={{ scale: 0 }}
                  animate={{ scale: 1 }}
                  transition={{ type: 'spring', stiffness: 320, damping: 18, delay: 0.6 }}
                >
                  <Check aria-hidden="true" />
                </motion.span>
              </div>
              <div className="forecast-columns">
                <span>MENU ITEM</span>
                <span>STARTING QUANTITY</span>
              </div>
              <motion.div
                className="forecast-line"
                custom={0}
                variants={forecastRowVariants}
                initial="hidden"
                animate="visible"
                whileHover={{ x: 4 }}
              >
                <span>
                  <i className="dish-mark mark-one" />
                  Paneer tikka
                  <small>Starter · vegetarian</small>
                </span>
                <strong>
                  28 <small>kg</small>
                </strong>
              </motion.div>
              <motion.div
                className="forecast-line"
                custom={1}
                variants={forecastRowVariants}
                initial="hidden"
                animate="visible"
                whileHover={{ x: 4 }}
              >
                <span>
                  <i className="dish-mark mark-two" />
                  Dal makhani
                  <small>Main · vegetarian</small>
                </span>
                <strong>
                  42 <small>litres</small>
                </strong>
              </motion.div>
              <motion.div
                className="forecast-line"
                custom={2}
                variants={forecastRowVariants}
                initial="hidden"
                animate="visible"
                whileHover={{ x: 4 }}
              >
                <span>
                  <i className="dish-mark mark-three" />
                  Jeera rice
                  <small>Main · grains</small>
                </span>
                <strong>
                  36 <small>kg</small>
                </strong>
              </motion.div>
              <div className="forecast-foot">
                <Sprout aria-hidden="true" />
                Illustrative quantities, tuned for the event.
              </div>
            </motion.div>
          </div>
        </section>
      </div>
      </MotionConfig>

      <section className="principle-band" aria-label="FoodWise principle">
        <div className="principle-inner">
          <p>Good food takes care.</p>
          <span className="principle-mark">
            <Sprout aria-hidden="true" />
          </span>
          <p>Good planning should, too.</p>
          <a href="#features">
            Why planning matters <ArrowRight aria-hidden="true" />
          </a>
        </div>
      </section>

      <section className="problem-section section-wrap" id="features">
        <div className="section-heading" data-reveal>
          <div>
            <span className="eyebrow-label">THE COST OF GUESSWORK</span>
            <h2>
              Every event is different.
              <br />
              <em>Planning can account for that.</em>
            </h2>
          </div>
          <p>Surplus, shortages, and last-minute changes all start with the same thing: too many unknowns.</p>
        </div>
        <div className="problem-grid">
          {problems.map(({ tag, title, description, icon: Icon, tone }) => (
            <article className="problem-card" key={tag} data-reveal="scale">
              <div className="problem-card-top">
                <span className={`problem-icon-wrap${tone ? ` ${tone}` : ''}`}>
                  <Icon aria-hidden="true" />
                </span>
                <span className="problem-tag">{tag}</span>
              </div>
              <h3>{title}</h3>
              <p>{description}</p>
            </article>
          ))}
        </div>
      </section>

      <section className="workflow-section" id="how-it-works">
        <div className="section-wrap workflow-inner">
          <div className="workflow-heading" data-reveal="left">
            <span className="eyebrow-label">FROM PLAN TO PLATE</span>
            <h2>
              A forecast that starts
              <br />
              with the <em>real event.</em>
            </h2>
            <p>Five practical steps, from first guest count to what the kitchen learns after service.</p>
          </div>
          <div className="steps-list">
            {steps.map((step) => (
              <article className="step-row" key={step.number} data-reveal="right">
                <span className="step-number">{step.number}</span>
                <h3>{step.title}</h3>
                <p>{step.description}</p>
                <ArrowRight className="step-arrow" aria-hidden="true" />
              </article>
            ))}
          </div>
        </div>
      </section>

      <section className="estimator-section section-wrap" id="estimator">
        <div className="estimator-copy" data-reveal="left">
          <span className="eyebrow-label">A TASTE OF THE FORECAST</span>
          <h2>
            Start with a plan.
            <br />
            <em>Adjust as you go.</em>
          </h2>
          <p>
            Change the event type and guest count to see how a starting estimate shifts. A full forecast uses more details about the event and menu.
          </p>
          <div className="estimator-note">
            <Sparkles aria-hidden="true" />
            <span>These figures are illustrative, not a final kitchen order.</span>
          </div>
        </div>
        <div data-reveal="scale">
          <FoodWiseEstimator />
        </div>
      </section>

      <section className="audience-section section-wrap" id="who-its-for">
        <div className="section-heading" data-reveal>
          <div>
            <span className="eyebrow-label">MADE FOR THE PEOPLE BEHIND THE PLATES</span>
            <h2>
              Good planning travels
              <br />
              from kitchen to <em>table.</em>
            </h2>
          </div>
          <p>For the people who make service happen, at a neighborhood restaurant or a 500-person wedding.</p>
        </div>
        <div className="audience-grid">
          {audiences.map(({ label, title, description, icon: Icon }, index) => (
            <article className="audience-card" key={label} data-reveal="scale">
              <div className="audience-card-head">
                <span className="audience-icon">
                  <Icon aria-hidden="true" />
                </span>
                <span className="audience-index">0{index + 1}</span>
              </div>
              <span className="audience-label">{label}</span>
              <h3>{title}</h3>
              <p>{description}</p>
              <a className="audience-link" href="#estimator" aria-label={`Try an estimate for ${label}`}>
                Try an estimate <ArrowUpRight aria-hidden="true" />
              </a>
            </article>
          ))}
        </div>
      </section>

      <section className="closing-cta">
        <div className="cta-waves" aria-hidden="true">
          <svg className="cta-wave cta-wave-back" viewBox="0 0 1440 120" preserveAspectRatio="none">
            <path d="M0,48 C240,108 480,0 720,48 C960,96 1200,12 1440,56 L1440,120 L0,120 Z" />
          </svg>
          <svg className="cta-wave cta-wave-front" viewBox="0 0 1440 120" preserveAspectRatio="none">
            <path d="M0,68 C220,18 460,112 720,64 C980,16 1220,104 1440,52 L1440,120 L0,120 Z" />
          </svg>
        </div>
        <div className="cta-inner" data-reveal="scale">
          <span className="cta-mark">
            <Sprout aria-hidden="true" />
          </span>
          <span className="eyebrow-label">A BETTER WAY TO FEED A CROWD</span>
          <h2>
            Make the meal
            <br />
            <em>count.</em>
          </h2>
          <p>Bring a more thoughtful starting point to your next event.</p>
          <a href="#estimator" className="button button-light">
            Estimate your event <ArrowRight aria-hidden="true" />
          </a>
        </div>
      </section>

      <footer className="site-footer">
        <a className="wordmark footer-wordmark" href="#home" aria-label="FoodWise home">
          <Image src="/foodwise-logo.svg" width={220} height={52} alt="FoodWise" />
        </a>
        <p>Thoughtful food planning for a fuller table.</p>
        <nav aria-label="Footer navigation">
          <a href="#how-it-works">How it works</a>
          <a href="#features">Why FoodWise</a>
          <a href="#who-its-for">Who it&apos;s for</a>
        </nav>
        <span className="copyright">© 2026 FoodWise</span>
      </footer>
    </main>
  )
}
