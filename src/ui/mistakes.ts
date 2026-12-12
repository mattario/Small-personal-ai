import { mistakeRepo, questionRepo } from '../storage/repos'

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

function escapeHtml(value: string) {
  const element = document.createElement('span')
  element.textContent = value
  return element.innerHTML
}
