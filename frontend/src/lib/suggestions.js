const DIET_WORD = { veg: 'veg ', jain: 'Jain ' }

export function mealFor(hour) {
  if (hour >= 5 && hour < 11) return 'breakfast'
  if (hour >= 11 && hour < 16) return 'lunch'
  if (hour >= 16 && hour < 19) return 'snacks'
  if (hour >= 19 && hour < 23) return 'dinner'
  return 'late night'
}

export function suggestionsFor(hour, diet) {
  const word = DIET_WORD[diet] ?? ''
  const byMeal = {
    breakfast: [`A quick ${word}breakfast under ₹150`, 'South Indian breakfast in 30 min'],
    lunch: [`Light ${word}lunch`, 'A filling thali under ₹250'],
    snacks: ['Chai-time snacks under ₹200', 'Something spicy under ₹300 in 30 min'],
    dinner: ['Something spicy under ₹300 in 30 min', `A ${word || 'comfort '}dinner for two under ₹600`],
    'late night': ['What is still open right now?', `A late night ${word}bite under ₹250`],
  }
  return [...byMeal[mealFor(hour)], 'Track my order']
}

export function greetingFor(hour) {
  if (hour >= 5 && hour < 12) return 'Good morning'
  if (hour >= 12 && hour < 17) return 'Good afternoon'
  return 'Good evening'
}
