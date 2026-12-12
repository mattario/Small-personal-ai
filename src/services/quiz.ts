import type { Question } from '../schema/entities'

export function pickQuestion(
  questions: Question[],
  previousId?: string,
): Question | undefined {
  if (!questions.length) return undefined
  const choices = questions.length > 1
    ? questions.filter((question) => question.id !== previousId)
    : questions
  return choices[Math.floor(Math.random() * choices.length)]
}

export function isAnswerCorrect(question: Question, answer: string): boolean {
  const normalize = (value: string) => value.trim().toLowerCase().replace(/\s+/g, ' ')
  return normalize(question.answer) === normalize(answer)
}
