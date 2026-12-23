// EventSource can't send an Authorization header, so we read the fetch body ourselves.

export function createSseParser(onEvent) {
  let buffer = ''
  let event = 'message'
  let data = []

  return function push(chunk) {
    buffer += chunk
    const lines = buffer.split('\n')
    buffer = lines.pop() // the last piece may be half a line, keep it for the next chunk

    for (const raw of lines) {
      const line = raw.endsWith('\r') ? raw.slice(0, -1) : raw
      if (line === '') {
        // a blank line ends one event
        if (data.length > 0) onEvent(event, data.join('\n'))
        event = 'message'
        data = []
      } else if (line.startsWith('event:')) {
        event = line.slice('event:'.length).trim()
      } else if (line.startsWith('data:')) {
        data.push(line.slice('data:'.length).replace(/^ /, ''))
      }
    }
  }
}

export async function readSse(response, onEvent) {
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  const push = createSseParser((event, data) => onEvent(event, JSON.parse(data)))

  while (true) {
    const { value, done } = await reader.read()
    if (done) return
    // stream: true holds back a multi-byte character (like ₹) that is split across chunks
    push(decoder.decode(value, { stream: true }))
  }
}
