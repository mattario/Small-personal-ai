import { db } from './db'
import type { Attempt, Mistake, Note, Question, Subject } from '../schema/entities'

export const subjectRepo = {
  list: () => db.subjects.toArray(),
  add: (value: Subject) => db.subjects.add(value),
  get: (id: string) => db.subjects.get(id),
  update: (value: Subject) => db.subjects.put(value),
  delete: (id: string) => db.subjects.delete(id),
}

export const noteRepo = {
  list: () => db.notes.toArray(),
  listBySubject: (subjectId: string) => db.notes.where('subjectId').equals(subjectId).toArray(),
  add: (value: Note) => db.notes.add(value),
  get: (id: string) => db.notes.get(id),
  update: (value: Note) => db.notes.put(value),
  delete: (id: string) => db.notes.delete(id),
}

export const questionRepo = {
  list: () => db.questions.toArray(),
  listBySubject: (subjectId: string) => db.questions.where('subjectId').equals(subjectId).toArray(),
  add: (value: Question) => db.questions.add(value),
  update: (value: Question) => db.questions.put(value),
  delete: (id: string) => db.questions.delete(id),
}

export const attemptRepo = {
  list: () => db.attempts.toArray(),
  add: (value: Attempt) => db.attempts.add(value),
}

export const mistakeRepo = {
  list: () => db.mistakes.toArray(),
  listOutstanding: () => db.mistakes.filter((item) => !item.mastered).toArray(),
  add: (value: Mistake) => db.mistakes.add(value),
  update: (value: Mistake) => db.mistakes.put(value),
  clear: () => db.mistakes.clear(),
}
