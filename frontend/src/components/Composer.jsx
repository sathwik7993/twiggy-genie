import { SendIcon } from './Icons'

export default function Composer({ inputRef, draft, onDraftChange, busy, onSend }) {
  function submit(event) {
    event.preventDefault()
    if (busy || !draft.trim()) return
    onSend(draft)
    onDraftChange('')
  }

  function handleKeyDown(event) {
    // isComposing: Enter is still picking a word in a Hindi or other input method
    if (event.key === 'Enter' && !event.shiftKey && !event.nativeEvent.isComposing) submit(event)
  }

  return (
    <form className="composer" onSubmit={submit}>
      <label className="sr-only" htmlFor="message">
        Message to Genie
      </label>
      <textarea
        id="message"
        ref={inputRef}
        rows="2"
        maxLength="1000"
        placeholder="What do you feel like eating?"
        value={draft}
        onChange={(e) => onDraftChange(e.target.value)}
        onKeyDown={handleKeyDown}
      />
      <button type="submit" className="primary" aria-label="Send" disabled={busy || !draft.trim()}>
        <SendIcon />
      </button>
    </form>
  )
}
