import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { useChat } from '../hooks/useChat'
import { useVoice } from '../hooks/useVoice'
import { textOf } from '../lib/messages'
import Composer from './Composer'
import MessageBubble from './MessageBubble'
import VoiceControls from './VoiceControls'
import Welcome from './Welcome'

export default function ChatPanel({ user, onCart, onOrder, onFailure }) {
  const chat = useChat({ onCart, onOrder, onFailure })
  const [draft, setDraft] = useState('')
  const inputRef = useRef(null)
  const listRef = useRef(null)
  const stickToBottom = useRef(true)
  const voice = useVoice({ onTranscript: setDraft, onHeard: () => inputRef.current?.focus() })

  const last = chat.messages.at(-1)
  const reply = last?.role === 'assistant' && last.finished ? last : null

  // follow the streaming text, unless the user has scrolled up to read something
  useEffect(() => {
    const list = listRef.current
    if (stickToBottom.current) list.scrollTop = list.scrollHeight
  }, [chat.messages])

  // read the reply aloud once, when it finishes
  const speakReply = useEffectEvent((message) => voice.speak(textOf(message)))
  useEffect(() => {
    if (reply && !reply.error) speakReply(reply)
  }, [reply])

  function handleScroll() {
    const list = listRef.current
    stickToBottom.current = list.scrollHeight - list.scrollTop - list.clientHeight < 80
  }

  function send(text) {
    voice.stopSpeaking()
    stickToBottom.current = true
    chat.send(text.trim())
    inputRef.current.focus()
  }

  // screen readers hear the finished reply once, not every streamed chunk
  let announcement = ''
  if (chat.busy) announcement = 'Genie is replying'
  else if (reply) announcement = reply.error?.message ?? textOf(reply)

  return (
    <section className="chat card" aria-labelledby="chat-title">
      <div className="card-head">
        <h2 id="chat-title">Ask Genie</h2>
        <button type="button" onClick={chat.reset} disabled={chat.messages.length === 0}>
          New chat
        </button>
      </div>

      <div className="messages" ref={listRef} onScroll={handleScroll} tabIndex="0" aria-label="Conversation">
        {chat.messages.length === 0 ? (
          <Welcome user={user} onPick={send} />
        ) : (
          <ul>
            {chat.messages.map((message) => (
              <MessageBubble
                key={message.id}
                message={message}
                // only the newest preview can be answered, older ones are stale
                onQuickReply={message === last && !chat.busy ? send : undefined}
              />
            ))}
          </ul>
        )}
      </div>

      <p className="sr-only" aria-live="polite">{announcement}</p>

      <VoiceControls voice={voice} />
      {voice.error && <p className="error" role="alert">{voice.error}</p>}
      <Composer
        inputRef={inputRef}
        draft={draft}
        onDraftChange={setDraft}
        busy={chat.busy}
        onSend={send}
      />
    </section>
  )
}
