import type { Attempt, Mistake } from '../schema/entities'

export function calculateStats(attempts: Attempt[], mistakes: Mistake[]) {
  const bySubject: Record<string, { total: number; correct: number; accuracy: number }> = {}
  let streak = 0
  let bestStreak = 0

  for (const attempt of [...attempts].sort((a, b) =>
    a.createdAt.localeCompare(b.createdAt),
  )) {
    const subject = bySubject[attempt.subjectId] ?? { total: 0, correct: 0, accuracy: 0 }
    subject.total += 1
    if (attempt.correct) subject.correct += 1
    subject.accuracy = subject.total ? Math.round(subject.correct / subject.total * 100) : 0
    bySubject[attempt.subjectId] = subject
    streak = attempt.correct ? streak + 1 : 0
    bestStreak = Math.max(bestStreak, streak)
  }

  return {
    bySubject,
    bestStreak,
    totalAttempts: attempts.length,
    outstandingMistakes: mistakes.filter((mistake) => !mistake.mastered).length,
  }
}
