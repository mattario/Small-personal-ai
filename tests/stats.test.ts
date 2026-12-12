import { describe, expect, it } from 'vitest'
import { calculateStats } from '../src/services/stats'

describe('stats', () => {
  it('calculates accuracy and outstanding mistakes', () => {
    const attempts = [
      { id: 'a1', subjectId: 's1', questionId: 'q1', answer: 'x', correct: true, createdAt: '2026-01-01', updatedAt: '2026-01-01' },
      { id: 'a2', subjectId: 's1', questionId: 'q2', answer: 'y', correct: false, createdAt: '2026-01-02', updatedAt: '2026-01-02' },
    ]
    const mistakes = [
      { id: 'm1', subjectId: 's1', questionId: 'q2', consecutiveCorrect: 0, mastered: false, createdAt: '2026-01-02', updatedAt: '2026-01-02' },
    ]
    const stats = calculateStats(attempts, mistakes)
    expect(stats.bySubject.s1.accuracy).toBe(50)
    expect(stats.bestStreak).toBe(1)
    expect(stats.outstandingMistakes).toBe(1)
  })
})
