import { attemptRepo, mistakeRepo, subjectRepo } from '../storage/repos'
import { calculateStats } from '../services/stats'
import { escapeHtml } from './html'

export async function renderStats(root: HTMLElement) {
  const [attempts, mistakes, subjects] = await Promise.all([
    attemptRepo.list(), mistakeRepo.list(), subjectRepo.list(),
  ])
  const stats = calculateStats(attempts, mistakes)
  const names = new Map(subjects.map((subject) => [subject.id, subject.name]))
  root.innerHTML = `<h2>Stats</h2>
    <p>${stats.totalAttempts} attempts</p>
    <p>Best streak: ${stats.bestStreak}</p>
    <p>${stats.outstandingMistakes} mistakes outstanding</p>
    ${Object.entries(stats.bySubject).map(([subjectId, subject]) =>
      `<article><h3>${escapeHtml(names.get(subjectId) ?? subjectId)}</h3><p>${subject.accuracy}% (${subject.correct}/${subject.total})</p></article>`).join('')}`
}
