import { describe, expect, it } from 'vitest'
import { applyAnswerToMistake } from '../src/services/mistakes'

describe('mistake mastery', () => {
  it('creates a mistake after a wrong answer', () => {
    const mistake = applyAnswerToMistake(undefined, 'q1', 's1', false)
    expect(mistake.consecutiveCorrect).toBe(0)
    expect(mistake.mastered).toBe(false)
  })

  it('masters after three consecutive correct retests', () => {
    let mistake = applyAnswerToMistake(undefined, 'q1', 's1', false)
    mistake = applyAnswerToMistake(mistake, 'q1', 's1', true)
    mistake = applyAnswerToMistake(mistake, 'q1', 's1', true)
    mistake = applyAnswerToMistake(mistake, 'q1', 's1', true)
    expect(mistake.consecutiveCorrect).toBe(3)
    expect(mistake.mastered).toBe(true)
  })

  it('resets the streak after another wrong answer', () => {
    let mistake = applyAnswerToMistake(undefined, 'q1', 's1', true)
    mistake = applyAnswerToMistake(mistake, 'q1', 's1', false)
    expect(mistake.consecutiveCorrect).toBe(0)
  })
})
