import Dexie, { type EntityTable } from 'dexie'
import type { Attempt, Mistake, Note, Question, Subject } from '../schema/entities'

export class StudyDb extends Dexie {
  subjects!: EntityTable<Subject, 'id'>
  notes!: EntityTable<Note, 'id'>
  questions!: EntityTable<Question, 'id'>
  attempts!: EntityTable<Attempt, 'id'>
  mistakes!: EntityTable<Mistake, 'id'>

  constructor() {
    super('study-assistant')
    this.version(1).stores({
      subjects: 'id, name, updatedAt',
      notes: 'id, subjectId, title, *tags, updatedAt',
      questions: 'id, subjectId, noteId, updatedAt',
      attempts: 'id, questionId, subjectId, correct, createdAt',
      mistakes: 'id, questionId, subjectId, mastered, updatedAt',
    })
  }
}

export const db = new StudyDb()
