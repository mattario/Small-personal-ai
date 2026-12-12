import 'fake-indexeddb/auto'
import { beforeEach, describe, expect, it } from 'vitest'
import { db } from '../src/storage/db'
import { exportBackup, importBackup } from '../src/services/backup'

beforeEach(async () => {
  await Promise.all([
    db.subjects.clear(),
    db.notes.clear(),
    db.questions.clear(),
    db.attempts.clear(),
    db.mistakes.clear(),
  ])
})

describe('backup', () => {
  it('exports and imports a validated versioned backup', async () => {
    await db.subjects.add({
      id: 's1',
      name: 'Math',
      createdAt: '2026-01-01T00:00:00.000Z',
      updatedAt: '2026-01-01T00:00:00.000Z',
    })
    const backup = await exportBackup()
    expect(backup.schemaVersion).toBe(1)
    await db.subjects.clear()
    await importBackup(backup)
    expect(await db.subjects.count()).toBe(1)
  })

  it('rejects an unsupported backup version', async () => {
    await expect(importBackup({ schemaVersion: 999 })).rejects.toThrow()
  })
})
