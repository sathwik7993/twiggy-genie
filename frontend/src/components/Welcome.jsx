import { useState } from 'react'
import { greetingFor, suggestionsFor } from '../lib/suggestions'

export default function Welcome({ user, onPick }) {
  // read the clock once per mount, so "New chat" picks up the current meal time
  const [hour] = useState(() => new Date().getHours())

  return (
    <div className="welcome">
      <p className="greeting">
        {greetingFor(hour)}, {user.name.split(' ')[0]}. What are you craving?
      </p>
      <div className="suggestions">
        {suggestionsFor(hour, user.diet).map((prompt) => (
          <button key={prompt} type="button" onClick={() => onPick(prompt)}>
            {prompt}
          </button>
        ))}
      </div>
    </div>
  )
}
