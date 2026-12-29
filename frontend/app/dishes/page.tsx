'use client'

import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { AlertCircle, Archive, CheckCircle2, Loader2, Pencil, Plus, RotateCcw, Save, X } from 'lucide-react'
import DashboardShell from '@/components/dashboard/dashboard-shell'
import { useAuth } from '@/components/auth-context'
import { createDish, listDishes, updateDish } from '@/lib/api/dishes'
import { ApiClientError } from '@/lib/api/client'
import type { CanonicalUnit, DishResponse, FoodType } from '@/lib/types/api'

const FOOD_TYPES: FoodType[] = ['VEG', 'NON_VEG', 'VEGAN', 'EGGETARIAN', 'JAIN']
const UNITS: CanonicalUnit[] = ['KG', 'L', 'PIECE']

export default function DishesPage() {
  const { accessToken, signOut } = useAuth()
  const [dishes, setDishes] = useState<DishResponse[]>([])
  const [filterActive, setFilterActive] = useState<'all' | 'active' | 'archived'>('active')
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  const [name, setName] = useState('')
  const [foodType, setFoodType] = useState<FoodType>('VEG')
  const [defaultUnit, setDefaultUnit] = useState<CanonicalUnit>('KG')
  const [standardPortionQty, setStandardPortionQty] = useState('')
  const [tasteTagsInput, setTasteTagsInput] = useState('')
  const [description, setDescription] = useState('')
  const [editingDish, setEditingDish] = useState<DishResponse | null>(null)

  const resetForm = () => {
    setEditingDish(null)
    setName('')
    setFoodType('VEG')
    setDefaultUnit('KG')
    setStandardPortionQty('')
    setTasteTagsInput('')
    setDescription('')
  }

  const startEdit = (dish: DishResponse) => {
    setError(null)
    setSuccess(null)
    setEditingDish(dish)
    setName(dish.name)
    setFoodType(dish.foodType)
    setDefaultUnit(dish.defaultUnit)
    setStandardPortionQty(dish.standardPortionQty != null ? String(dish.standardPortionQty) : '')
    setTasteTagsInput(dish.tasteTags?.join(', ') ?? '')
    setDescription(dish.description ?? '')
  }

  const loadDishes = useCallback(async () => {
    if (!accessToken) return
    setLoading(true)
    setError(null)
    try {
      const activeParam = filterActive === 'all' ? undefined : filterActive === 'active'
      const data = await listDishes(accessToken, { active: activeParam, onUnauthorized: signOut })
      setDishes(data)
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load dishes.')
    } finally {
      setLoading(false)
    }
  }, [accessToken, filterActive, signOut])

  useEffect(() => {
    loadDishes()
  }, [loadDishes])

  const handleCreate = async (e: FormEvent) => {
    e.preventDefault()
    if (!accessToken) return
    setError(null)
    setSuccess(null)
    setSubmitting(true)
    try {
      const tasteTags = tasteTagsInput
        .split(',')
        .map((t) => t.trim())
        .filter(Boolean)
        .slice(0, 20)

      const parsedPayload = {
        name: name.trim(),
        category: 'MAIN_COURSE' as const,
        foodType,
        defaultUnit,
        standardPortionQty: standardPortionQty ? Number(standardPortionQty) : undefined,
        tasteTags: tasteTags.length > 0 ? tasteTags : undefined,
        description: description.trim() || undefined,
      }

      if (editingDish) {
        await updateDish(
          accessToken,
          editingDish.id,
          { ...parsedPayload, active: editingDish.active },
          signOut,
        )
        setSuccess(`Updated "${parsedPayload.name}".`)
      } else {
        await createDish(accessToken, parsedPayload, signOut)
        setSuccess('Dish added to catalog.')
      }
      resetForm()
      await loadDishes()
    } catch (err) {
      setError(
        err instanceof ApiClientError
          ? err.message
          : editingDish
            ? 'Failed to update dish.'
            : 'Failed to create dish.',
      )
    } finally {
      setSubmitting(false)
    }
  }

  const toggleActive = async (dish: DishResponse) => {
    if (!accessToken) return
    setError(null)
    setSuccess(null)
    try {
      await updateDish(
        accessToken,
        dish.id,
        {
          name: dish.name,
          category: 'MAIN_COURSE',
          foodType: dish.foodType,
          defaultUnit: dish.defaultUnit,
          tasteTags: dish.tasteTags,
          standardPortionQty: dish.standardPortionQty ?? undefined,
          description: dish.description ?? undefined,
          active: !dish.active,
        },
        signOut,
      )
      setSuccess(dish.active ? `Archived "${dish.name}".` : `Restored "${dish.name}".`)
      await loadDishes()
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Failed to update dish.')
    }
  }

  return (
    <DashboardShell
      title="Dishes Catalog"
      subtitle="Manage Main Course dishes for your organization. Non-main items are tracked as category counts on each event."
    >
      {error && (
        <div role="alert" className="mb-5 flex items-start gap-2.5 rounded-2xl border border-[#c84b31]/30 bg-[#fdf0ed] px-4 py-3 text-sm text-[#9f3520]">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}
      {success && (
        <div role="status" className="mb-5 flex items-start gap-2.5 rounded-2xl border border-[#3f6b4b]/30 bg-[#eef7f0] px-4 py-3 text-sm text-[#244c2e]">
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{success}</span>
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-[360px_1fr]">
        {/* Create / Edit Dish Form */}
        <form onSubmit={handleCreate} className="h-fit space-y-4 rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm">
          <div className="flex items-center justify-between gap-2">
            <h2 className="text-lg font-semibold text-[#231a15]">
              {editingDish ? `Edit "${editingDish.name}"` : 'Add Main Course Dish'}
            </h2>
            {editingDish && (
              <button
                type="button"
                onClick={resetForm}
                className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#231a15]/15 px-2.5 py-1 text-xs font-semibold text-[#68584e] hover:bg-[#fdf8f2]"
              >
                <X className="h-3.5 w-3.5" /> Cancel
              </button>
            )}
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#231a15]">Dish Name *</label>
            <input
              required
              maxLength={120}
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="e.g. Dal Makhani"
              className="w-full rounded-xl border border-[#231a15]/15 px-3.5 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none focus:ring-2 focus:ring-[#c84b31]/15"
            />
          </div>

          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#231a15]">Food Type *</label>
              <select
                value={foodType}
                onChange={(e) => setFoodType(e.target.value as FoodType)}
                className="w-full rounded-xl border border-[#231a15]/15 bg-white px-3 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none"
              >
                {FOOD_TYPES.map((t) => (
                  <option key={t} value={t}>{t}</option>
                ))}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs font-semibold text-[#231a15]">Default Unit *</label>
              <select
                value={defaultUnit}
                onChange={(e) => setDefaultUnit(e.target.value as CanonicalUnit)}
                className="w-full rounded-xl border border-[#231a15]/15 bg-white px-3 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none"
              >
                {UNITS.map((u) => (
                  <option key={u} value={u}>{u}</option>
                ))}
              </select>
            </div>
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#231a15]">Standard Portion Qty (optional)</label>
            <input
              type="number"
              min="0"
              step="0.01"
              value={standardPortionQty}
              onChange={(e) => setStandardPortionQty(e.target.value)}
              placeholder="e.g. 0.18"
              className="w-full rounded-xl border border-[#231a15]/15 px-3.5 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#231a15]">Taste Tags (comma-separated)</label>
            <input
              value={tasteTagsInput}
              onChange={(e) => setTasteTagsInput(e.target.value)}
              placeholder="rich, creamy, mildly spiced"
              className="w-full rounded-xl border border-[#231a15]/15 px-3.5 py-2.5 text-sm focus:border-[#c84b31] focus:outline-none"
            />
          </div>

          <div>
            <label className="mb-1 block text-xs font-semibold text-[#231a15]">Description</label>
            <textarea
              rows={2}
              maxLength={500}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder="Optional kitchen notes"
              className="w-full rounded-xl border border-[#231a15]/15 px-3.5 py-2 text-sm focus:border-[#c84b31] focus:outline-none"
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            style={{ color: '#ffffff', backgroundColor: '#c84b31' }}
            className="inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition hover:opacity-92 disabled:opacity-60"
          >
            {submitting ? (
              <Loader2 className="h-4 w-4 animate-spin" />
            ) : editingDish ? (
              <Save className="h-4 w-4" />
            ) : (
              <Plus className="h-4 w-4" />
            )}
            {editingDish ? 'Save Changes' : 'Add Dish'}
          </button>
        </form>

        {/* Dish List */}
        <section className="rounded-2xl border border-[#231a15]/10 bg-white p-6 shadow-sm">
          <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-lg font-semibold text-[#231a15]">Your Dishes</h2>
            <div className="flex gap-1.5 rounded-xl bg-[#fdf8f2] p-1">
              {(['active', 'archived', 'all'] as const).map((tab) => (
                <button
                  key={tab}
                  type="button"
                  onClick={() => setFilterActive(tab)}
                  className={`cursor-pointer rounded-lg px-3 py-1.5 text-xs font-semibold capitalize transition ${
                    filterActive === tab ? 'bg-white text-[#c84b31] shadow-sm' : 'text-[#68584e] hover:text-[#231a15]'
                  }`}
                >
                  {tab}
                </button>
              ))}
            </div>
          </div>

          {loading ? (
            <div className="flex items-center justify-center py-12 text-sm text-[#68584e]">
              <Loader2 className="mr-2 h-4 w-4 animate-spin" /> Loading dishes…
            </div>
          ) : dishes.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[#231a15]/20 bg-[#fdf8f2] px-6 py-10 text-center text-sm text-[#68584e]">
              No dishes found for this filter.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead>
                  <tr className="border-b border-[#231a15]/10 text-xs uppercase tracking-wider text-[#68584e]">
                    <th className="py-2.5 pr-3">Name</th>
                    <th className="py-2.5 pr-3">Type</th>
                    <th className="py-2.5 pr-3">Unit</th>
                    <th className="py-2.5 pr-3">Status</th>
                    <th className="py-2.5 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#231a15]/8">
                  {dishes.map((dish) => (
                    <tr key={dish.id}>
                      <td className="py-3 pr-3">
                        <p className="font-semibold text-[#231a15]">{dish.name}</p>
                        {dish.description && <p className="text-xs text-[#68584e]">{dish.description}</p>}
                      </td>
                      <td className="py-3 pr-3 text-xs text-[#68584e]">{dish.foodType}</td>
                      <td className="py-3 pr-3 font-mono text-xs text-[#231a15]">{dish.defaultUnit}</td>
                      <td className="py-3 pr-3">
                        <span
                          className={`rounded-full px-2.5 py-1 text-xs font-semibold ${
                            dish.active ? 'bg-[#eef7f0] text-[#244c2e]' : 'bg-[#f4f1ee] text-[#68584e]'
                          }`}
                        >
                          {dish.active ? 'Active' : 'Archived'}
                        </span>
                      </td>
                      <td className="py-3 text-right">
                        <div className="inline-flex items-center justify-end gap-2">
                          <button
                            type="button"
                            onClick={() => startEdit(dish)}
                            className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#231a15]/15 px-2.5 py-1.5 text-xs font-semibold text-[#231a15] hover:bg-[#fdf8f2]"
                          >
                            <Pencil className="h-3.5 w-3.5" /> Edit
                          </button>
                          <button
                            type="button"
                            onClick={() => toggleActive(dish)}
                            className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#231a15]/15 px-2.5 py-1.5 text-xs font-semibold text-[#231a15] hover:bg-[#fdf8f2]"
                          >
                            {dish.active ? (
                              <>
                                <Archive className="h-3.5 w-3.5" /> Archive
                              </>
                            ) : (
                              <>
                                <RotateCcw className="h-3.5 w-3.5" /> Restore
                              </>
                            )}
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </section>
      </div>
    </DashboardShell>
  )
}
