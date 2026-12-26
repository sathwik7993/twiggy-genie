import { replyStats } from '../lib/format'
import { previewOf, matchesCart } from '../lib/messages'
import PreviewCard from './PreviewCard'
import ToolCallChip from './ToolCallChip'

// only **bold** is handled; everything else stays plain text, so no HTML is ever injected
function withBold(text) {
  return text.split(/\*\*(.+?)\*\*/g).map((piece, i) => (i % 2 ? <strong key={i}>{piece}</strong> : piece))
}

export default function MessageBubble({ message, onQuickReply, cart, address }) {
  if (message.role === 'user') {
    return (
      <li className="message from-user">
        <span className="sr-only">You: </span>
        {message.text}
      </li>
    )
  }

  const preview = previewOf(message)

  return (
    <li className="message from-genie">
      <span className="sr-only">Genie: </span>
      {/* parts are only ever appended, so the index is a stable key */}
      {message.parts.map((part, i) =>
        part.type === 'text' ? (
          <p key={i} className="bubble">{withBold(part.text)}</p>
        ) : (
          <ToolCallChip key={i} call={part} replyFinished={message.finished} />
        ),
      )}
      {!message.finished && (
        <div className="typing" aria-hidden="true">
          <span /><span /><span />
        </div>
      )}
      {preview && <PreviewCard preview={preview}
        onReply={matchesCart(preview, cart, address) ? onQuickReply : undefined} />}
      {message.error && <p className="error">{message.error.message}</p>}
      {message.stats && <p className="stats">{replyStats(message.stats)}</p>}
    </li>
  )
}
