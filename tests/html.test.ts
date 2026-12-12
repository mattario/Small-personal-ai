import { describe, expect, it } from 'vitest'
import { escapeHtml } from '../src/ui/html'

describe('HTML escaping', () => {
  it('escapes text and quoted attributes', () => {
    expect(escapeHtml(`<img src="x" onerror='run()'>&`))
      .toBe('&lt;img src=&quot;x&quot; onerror=&#39;run()&#39;&gt;&amp;')
  })
})
