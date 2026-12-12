import { describe, expect, it } from 'vitest'
import { noteSchema, subjectSchema } from '../src/schema/entities'

describe('entity schemas', () => {
  it('accepts a valid subject', () => {
    expect(subjectSchema.parse({
      id: 'subject-1',
      name: 'Math',
      createdAt: '2026-01-01T00:00:00.000Z',
      updatedAt: '2026-01-01T00:00:00.000Z',
    }).name).toBe('Math')
  })

  it('rejects an empty note title', () => {
    expect(() => noteSchema.parse({
      id: 'note-1',
      subjectId: 'subject-1',
      title: ' ',
      body: '',
      tags: [],
      createdAt: '2026-01-01T00:00:00.000Z',
      updatedAt: '2026-01-01T00:00:00.000Z',
    })).toThrow()
  })
})
