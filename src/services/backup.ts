import { z } from 'zod'
import { db } from '../storage/db'
import {
  attemptSchema,
  mistakeSchema,
  noteSchema,
  questionSchema,
  subjectSchema,
} from '../schema/entities'

export const SCHEMA_VERSION = 1

const backupSchema = z.object({
  schemaVersion: z.literal(SCHEMA_VERSION),
  exportedAt: z.string().datetime(),
  subjects: z.array(subjectSchema),
  notes: z.array(noteSchema),
  questions: z.array(questionSchema),
  attempts: z.array(attemptSchema),
  mistakes: z.array(mistakeSchema),
})

export async function exportBackup() {
  return {
    schemaVersion: SCHEMA_VERSION,
    exportedAt: new Date().toISOString(),
    subjects: await db.subjects.toArray(),
    notes: await db.notes.toArray(),
    questions: await db.questions.toArray(),
    attempts: await db.attempts.toArray(),
    mistakes: await db.mistakes.toArray(),
  }
}

export async function importBackup(input: unknown) {
  const backup = backupSchema.parse(input)
  await db.transaction(
    'rw',
    db.subjects,
    db.notes,
    db.questions,
    db.attempts,
    db.mistakes,
    async () => {
      await db.subjects.clear()
      await db.notes.clear()
      await db.questions.clear()
      await db.attempts.clear()
      await db.mistakes.clear()
      await db.subjects.bulkAdd(backup.subjects)
      await db.notes.bulkAdd(backup.notes)
      await db.questions.bulkAdd(backup.questions)
      await db.attempts.bulkAdd(backup.attempts)
      await db.mistakes.bulkAdd(backup.mistakes)
    },
  )
}
