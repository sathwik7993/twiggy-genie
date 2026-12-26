// An assistant message is a list of parts (text and tool calls) in the order they arrived.
// Every function here returns a new object, which is what React needs to re-render.

export function userMessage(id, text) {
  return { id, role: 'user', text }
}

export function assistantMessage(id) {
  return { id, role: 'assistant', parts: [], finished: false }
}

export function applyEvent(message, event, data) {
  switch (event) {
    case 'delta':
      return { ...message, parts: appendText(message.parts, data.text) }
    case 'tool_call': {
      const call = { type: 'tool', id: data.id, name: data.name, arguments: data.arguments }
      return { ...message, parts: [...message.parts, call] }
    }
    case 'tool_result':
      return { ...message, parts: message.parts.map((part) => withResult(part, data)) }
    case 'done':
      return { ...message, finished: true, stats: data }
    case 'error':
      return { ...message, finished: true, error: data }
    default:
      return message
  }
}

function appendText(parts, text) {
  const last = parts.at(-1)
  if (last?.type !== 'text') return [...parts, { type: 'text', text }]
  return [...parts.slice(0, -1), { ...last, text: last.text + text }]
}

function withResult(part, data) {
  if (part.type !== 'tool' || part.done || part.id !== data.id) return part
  return { ...part, done: true, result: data.result, isError: data.is_error, durationMs: data.duration_ms }
}

export function textOf(message) {
  return message.parts
    .filter((part) => part.type === 'text')
    .map((part) => part.text)
    .join('\n')
}

// A successful edit or placement after a preview invalidates it.
export function previewOf(message) {
  const changes = ['preview_order', 'place_order', 'add_to_cart', 'clear_cart', 'update_cart_item']
  const part = message.parts.findLast((p) => changes.includes(p.name) && p.done && !p.isError)
  return part?.name === 'preview_order' ? part.result : undefined
}

export function matchesCart(preview, cart, address) {
  return preview.delivery_address === address && preview.total === cart?.total &&
    preview.items.length === cart.items.length && preview.items.every((item) =>
      cart.items.some((line) => line.dish_id === item.dish_id && line.quantity === item.quantity))
}
