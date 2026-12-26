import assert from 'node:assert/strict'
import test from 'node:test'
import { applyEvent, assistantMessage, matchesCart, previewOf, textOf } from '../src/lib/messages.js'
import { readSse } from '../src/lib/sse.js'

const preview = {
  delivery_address: 'Bengaluru',
  items: [{ dish_id: 'D0001', quantity: 1 }],
  total: 343,
}

function tool(message, id, name, result, is_error = false) {
  const start = applyEvent(message, 'tool_call', { id, name, arguments: {} })
  return applyEvent(start, 'tool_result', { id, name, result, is_error })
}

test('chunk boundaries can split CRLF, JSON and the rupee symbol', async () => {
  const bytes = new TextEncoder().encode(':ping\r\n\r\nevent:delta\r\ndata:{"text":\r\ndata:"₹343"}\r\n\r\nevent:done\ndata:{}\n\n')
  const stream = new ReadableStream({
    start(controller) {
      for (const byte of bytes) controller.enqueue(Uint8Array.of(byte))
      controller.close()
    },
  })
  let message = assistantMessage(1)
  await readSse(new Response(stream), (event, data) => { message = applyEvent(message, event, data) })
  assert.equal(textOf(message), '₹343')
  assert.equal(message.finished, true)
})

test('only the latest successful preview before an edit or placement is actionable', () => {
  const first = tool(assistantMessage(1), 'a', 'preview_order', preview)
  const failed = tool(first, 'b', 'add_to_cart', {}, true)
  assert.deepEqual(previewOf(failed), preview)
  for (const name of ['add_to_cart', 'update_cart_item', 'place_order', 'clear_cart']) {
    assert.equal(previewOf(tool(first, 'c', name, {})), undefined)
  }
  const next = { ...preview, total: 686 }
  assert.deepEqual(previewOf(tool(first, 'd', 'preview_order', next)), next)
})

test('an external cart edit or a new address disables the chat shortcut', () => {
  assert.equal(matchesCart(preview, preview, 'Bengaluru'), true)
  assert.equal(matchesCart(preview, null, 'Bengaluru'), false)
  assert.equal(matchesCart(preview, preview, 'Another street'), false)
  const other = { total: 343, items: [{ dish_id: 'D0003', quantity: 1 }] }
  assert.equal(matchesCart(preview, other, 'Bengaluru'), false)
})

test('tool calls from different rounds can reuse the same provider id', () => {
  const first = tool(assistantMessage(1), 'same', 'preview_order', preview)
  const next = tool(first, 'same', 'view_cart', { item_count: 1 })
  assert.deepEqual(previewOf(next), preview)
})
