import type { Mistake } from '../schema/entities'
import { mistakeRepo } from '../storage/repos'
import { id, now } from './id'

export const REQUIRED_CORRECT_RETURNS = 3

export function applyAnswerToMistake(
  mistake: Mistake | undefined,
  questionId: string,
  subjectId: string,
  correct: boolean,
): Mistake {
  const streak = correct
    ? (mistake?.consecutiveCorrect ?? 0) + 1
    : 0
  const timestamp = now()
  return {
    id: mistake?.id ?? id(),
    questionId,
    subjectId,
    consecutiveCorrect: streak,
    mastered: streak >= REQUIRED_CORRECT_RETURNS,
    createdAt: mistake?.createdAt ?? timestamp,
    updatedAt: timestamp,
  }
}

export async function recordMistakeAnswer(
  questionId: string,
  subjectId: string,
  correct: boolean,
): Promise<Mistake | undefined> {
  const current = (await mistakeRepo.list()).find(
    (item) => item.questionId === questionId && !item.mastered,
  )
  if (!current && correct) return undefined
  const next = applyAnswerToMistake(current, questionId, subjectId, correct)
  if (current) await mistakeRepo.update(next)
  else await mistakeRepo.add(next)
  return next
}
