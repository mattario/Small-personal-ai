import { z } from 'zod'

const base = z.object({
  id: z.string().min(1),
  createdAt: z.string().datetime(),
  updatedAt: z.string().datetime(),
})

export const subjectSchema = base.extend({ name: z.string().trim().min(1) })
export const noteSchema = base.extend({
  subjectId: z.string().min(1),
  title: z.string().trim().min(1),
  body: z.string(),
  tags: z.array(z.string()).default([]),
})
export const questionSchema = base.extend({
  subjectId: z.string().min(1),
  prompt: z.string().trim().min(1),
  answer: z.string().trim().min(1),
  noteId: z.string().optional(),
})
export const attemptSchema = base.extend({
  questionId: z.string().min(1),
  subjectId: z.string().min(1),
  correct: z.boolean(),
  answer: z.string(),
})
export const mistakeSchema = base.extend({
  questionId: z.string().min(1),
  subjectId: z.string().min(1),
  consecutiveCorrect: z.number().int().nonnegative(),
  mastered: z.boolean(),
})

export type Subject = z.infer<typeof subjectSchema>
export type Note = z.infer<typeof noteSchema>
export type Question = z.infer<typeof questionSchema>
export type Attempt = z.infer<typeof attemptSchema>
export type Mistake = z.infer<typeof mistakeSchema>
