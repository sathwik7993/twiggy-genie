import { ALLERGENS, CITIES, DIETS } from '../lib/profile'

export default function ProfileFields({ value, onChange }) {
  const set = (field, next) => onChange({ ...value, [field]: next })

  function toggleAllergen(allergen) {
    const next = value.allergens.includes(allergen)
      ? value.allergens.filter((a) => a !== allergen)
      : [...value.allergens, allergen]
    set('allergens', next)
  }

  return (
    <>
      <fieldset>
        <legend>Diet</legend>
        <div className="chip-row">
          {DIETS.map((diet) => (
            <label key={diet.value} className="choice">
              <input
                type="radio"
                name="diet"
                checked={value.diet === diet.value}
                onChange={() => set('diet', diet.value)}
              />
              <span>{diet.label}</span>
            </label>
          ))}
        </div>
      </fieldset>

      <fieldset>
        <legend>Allergies</legend>
        <div className="chip-row">
          {ALLERGENS.map((allergen) => (
            <label key={allergen} className="choice">
              <input
                type="checkbox"
                checked={value.allergens.includes(allergen)}
                onChange={() => toggleAllergen(allergen)}
              />
              <span>{allergen.replace('_', ' ')}</span>
            </label>
          ))}
        </div>
        <label className="field">
          Other allergies (comma separated)
          <input value={value.otherAllergens} onChange={(e) => set('otherAllergens', e.target.value)} />
        </label>
      </fieldset>

      <label className="field">
        City
        <select value={value.city} onChange={(e) => set('city', e.target.value)}>
          {CITIES.map((city) => (
            <option key={city}>{city}</option>
          ))}
        </select>
      </label>
      <label className="field">
        Delivery address
        <textarea
          rows="2"
          required
          maxLength="300"
          autoComplete="street-address"
          value={value.address}
          onChange={(e) => set('address', e.target.value)}
        />
      </label>
      <label className="field">
        Default budget in ₹ (optional)
        <input type="number" min="1" value={value.budget} onChange={(e) => set('budget', e.target.value)} />
      </label>
    </>
  )
}
