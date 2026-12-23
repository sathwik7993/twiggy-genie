export const DIETS = [
  { value: 'veg', label: 'Vegetarian' },
  { value: 'eggetarian', label: 'Eggetarian' },
  { value: 'jain', label: 'Jain' },
  { value: 'nonveg', label: 'Non-veg' },
]

export const CITIES = ['Bengaluru', 'Mumbai', 'Delhi', 'Hyderabad', 'Chennai', 'Pune']

export const ALLERGENS = ['dairy', 'gluten', 'soy', 'peanut', 'tree_nut', 'egg', 'shellfish']

export const EMPTY_PROFILE = {
  diet: 'veg',
  allergens: [],
  otherAllergens: '',
  city: 'Bengaluru',
  address: '',
  budget: '',
}

export function toForm(user) {
  return {
    diet: user.diet,
    allergens: user.allergens.filter((a) => ALLERGENS.includes(a)),
    otherAllergens: user.allergens.filter((a) => !ALLERGENS.includes(a)).join(', '),
    city: user.city,
    address: user.address ?? '',
    budget: user.default_budget ?? '',
  }
}

export function toRequest(form) {
  const others = form.otherAllergens.split(',').map((a) => a.trim()).filter(Boolean)
  return {
    diet: form.diet,
    allergens: [...form.allergens, ...others],
    city: form.city,
    address: form.address.trim(),
    default_budget: form.budget === '' ? null : Number(form.budget),
  }
}

export function errorText(error) {
  const fields = error.code === 'VALIDATION_FAILED' ? Object.entries(error.details ?? {}) : []
  if (fields.length === 0) return error.message
  return fields.map(([field, problem]) => `${field.replaceAll('_', ' ')}: ${problem}`).join('. ')
}
