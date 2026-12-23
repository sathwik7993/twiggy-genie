import { WrenchIcon } from './Icons'

const MAX_JSON = 4000

const MARKS = {
  ok: { symbol: '✓', label: 'succeeded' },
  failed: { symbol: '✗', label: 'failed' },
  running: { symbol: '…', label: 'running' },
  lost: { symbol: '?', label: 'no result' },
}

function pretty(value) {
  const text = typeof value === 'string' ? value : (JSON.stringify(value, null, 2) ?? '')
  if (text.length <= MAX_JSON) return text
  return `${text.slice(0, MAX_JSON)}\n… ${text.length - MAX_JSON} more characters`
}

function stateOf(call, replyFinished) {
  if (!call.done) return replyFinished ? 'lost' : 'running'
  return call.isError ? 'failed' : 'ok'
}

export default function ToolCallChip({ call, replyFinished }) {
  const state = stateOf(call, replyFinished)
  const errorCode = call.isError && call.result?.error?.code

  return (
    <details className={`tool tool-${state}`}>
      <summary>
        <WrenchIcon />
        <span className="tool-name">{call.name}</span>
        {call.durationMs != null && <span>· {call.durationMs} ms</span>}
        <span className="tool-mark" aria-hidden="true">{MARKS[state].symbol}</span>
        <span className="sr-only">{MARKS[state].label}</span>
        {errorCode && <span className="tool-code">{errorCode}</span>}
      </summary>
      <div className="tool-body">
        <h4>Arguments</h4>
        <pre tabIndex="0">{pretty(call.arguments)}</pre>
        {call.done && (
          <>
            <h4>Result</h4>
            <pre tabIndex="0">{pretty(call.result)}</pre>
          </>
        )}
      </div>
    </details>
  )
}
