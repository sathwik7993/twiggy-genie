import { useEffect, useRef, useState } from 'react'
import { ApiError, apiFetch } from '../api'
import { applyEvent, assistantMessage, userMessage } from '../lib/messages'
import { readSse } from '../lib/sse'

const DROPPED = 'The connection dropped before the reply finished.'

// enough for React keys; crypto.randomUUID is missing on plain http
let lastId = 0

export function useChat({ onCart, onOrder, onFailure }) {
  const [messages, setMessages] = useState([])
  const [busy, setBusy] = useState(false)
  // refs, because changing these should not re-render anything
  const conversationId = useRef(null)
  const request = useRef(null)

  // stop reading if the screen goes away (logout)
  useEffect(() => () => request.current?.abort(), [])

  async function send(text) {
    const controller = new AbortController()
    request.current = controller
    let reply = assistantMessage(++lastId)
    setMessages((list) => [...list, userMessage(++lastId, text), reply])
    setBusy(true)

    function update(event, data) {
      const next = applyEvent(reply, event, data)
      reply = next
      setMessages((list) => list.map((m) => (m.id === next.id ? next : m)))
    }

    function handle(event, data) {
      if (controller.signal.aborted) return
      if (event === 'conversation') conversationId.current = data.conversation_id
      else if (event === 'cart') onCart(data)
      else if (event === 'order') onOrder(data)
      else {
        update(event, data)
        if (event === 'error') onFailure()
      }
    }

    try {
      const body = { message: text, conversation_id: conversationId.current ?? undefined }
      const response = await apiFetch('/api/chat', { method: 'POST', body, signal: controller.signal })
      await readSse(response, handle)
      if (!reply.finished) throw new Error(DROPPED)
    } catch (err) {
      if (controller.signal.aborted) return
      update('error', { code: err.code, message: err instanceof ApiError ? err.message : DROPPED })
      onFailure() // we may have missed a cart or order event
    }
    if (request.current === controller) setBusy(false)
  }

  function reset() {
    request.current?.abort()
    conversationId.current = null
    setMessages([])
    setBusy(false)
  }

  return { messages, busy, send, reset }
}
