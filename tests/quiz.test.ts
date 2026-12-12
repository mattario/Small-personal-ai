import { describe, expect, it } from 'vitest'
import { isAnswerCorrect, pickQuestion } from '../src/services/quiz'

const question = {
  id: 'q1', subjectId: 's1', prompt: 'Capital of France?', answer: 'Paris',
  createdAt: '2026-01-01T00:00:00.000Z', updatedAt: '2026-01-01T00:00:00.000Z',
}

describe('quiz', () => {
  it('normalizes answers', () => {
    expect(isAnswerCorrect(question, '  paris ')).toBe(true)
  })

  it('avoids repeating the previous question', () => {
    const other = { ...question, id: 'q2' }
    expect(pickQuestion([question, other], 'q1')?.id).toBe('q2')
  })
})
