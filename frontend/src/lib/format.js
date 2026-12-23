export function rupees(amount) {
  return `₹${Number(amount ?? 0).toLocaleString('en-IN')}`
}

export function clockTime(iso) {
  return new Date(iso).toLocaleTimeString('en-IN', { hour: 'numeric', minute: '2-digit' })
}

export function statusLabel(status) {
  const words = status.toLowerCase().replaceAll('_', ' ')
  return words.charAt(0).toUpperCase() + words.slice(1)
}

export function countdown(ms) {
  const seconds = Math.max(0, Math.round(ms / 1000))
  const rest = String(seconds % 60).padStart(2, '0')
  return `${Math.floor(seconds / 60)}:${rest}`
}

export function replyStats({ tool_calls: tools, latency_ms: latency }) {
  return `${tools} ${tools === 1 ? 'tool' : 'tools'} · ${(latency / 1000).toFixed(1)} s`
}
