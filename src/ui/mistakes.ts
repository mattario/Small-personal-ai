import { mistakeRepo, questionRepo } from '../storage/repos'
import { escapeHtml } from './html'

export async function renderMistakes(root: HTMLElement) {
  const [mistakes, questions] = await Promise.all([mistakeRepo.listOutstanding(), questionRepo.list()])
  const prompts = new Map(questions.map((question) => [question.id, question.prompt]))
  root.innerHTML = `<h2>Mistakes</h2>${mistakes.length
    ? mistakes.map((mistake) => `<article>
        <p>${escapeHtml(prompts.get(mistake.questionId) ?? 'Unknown question')}</p>
        <p>${mistake.consecutiveCorrect}/3 correct retests</p>
      </article>`).join('')
    : '<p>No outstanding mistakes.</p>'}`
}
