import type { Question } from '../schema/entities'
import { attemptRepo, mistakeRepo, questionRepo, subjectRepo } from '../storage/repos'
import { id, now } from '../services/id'
import { isAnswerCorrect, pickQuestion } from '../services/quiz'
import { recordMistakeAnswer } from '../services/mistakes'

export async function renderTest(root: HTMLElement) {
  const subjects = await subjectRepo.list()
  root.innerHTML = `
    <h2>Test</h2><form id="test-select">
    <select name="subjectId">${subjects.map((subject) =>
      `<option value="${subject.id}">${subject.name}</option>`).join('')}</select>
    <button>Start</button></form><div id="question"></div>`
  root.querySelector('#test-select')?.addEventListener('submit', async (event) => {
    event.preventDefault()
    const subjectId = new FormData(event.currentTarget as HTMLFormElement).get('subjectId') as string
    await runTest(root.querySelector('#question') as HTMLElement, subjectId)
  })
}

async function runTest(root: HTMLElement, subjectId: string) {
  const questions = await questionRepo.listBySubject(subjectId)
  let current = pickQuestion(questions)
  const mistakes = await mistakeRepo.listOutstanding()
  const mistakeQuestions = new Set(mistakes.map((mistake) => mistake.questionId))
  if (mistakeQuestions.size) {
    const due = questions.filter((question) => mistakeQuestions.has(question.id))
    if (due.length) current = pickQuestion(due)
  }
  renderQuestion(root, subjectId, current)
}

function renderQuestion(root: HTMLElement, subjectId: string, question?: Question) {
  if (!question) {
    root.innerHTML = '<p>No questions for this subject yet.</p>'
    return
  }
  root.innerHTML = `<article><h3>${escapeHtml(question.prompt)}</h3>
    <form id="answer-form"><input name="answer" placeholder="Your answer" required><button>Answer</button></form>
    <p id="result"></p></article>`
  root.querySelector('#answer-form')?.addEventListener('submit', async (event) => {
    event.preventDefault()
    const answer = new FormData(event.currentTarget as HTMLFormElement).get('answer') as string
    const correct = isAnswerCorrect(question, answer)
    const timestamp = now()
    await attemptRepo.add({
      id: id(), questionId: question.id, subjectId, correct, answer,
      createdAt: timestamp, updatedAt: timestamp,
    })
    await recordMistakeAnswer(question.id, subjectId, correct)
    const result = root.querySelector('#result') as HTMLElement
    result.textContent = correct ? 'Correct!' : `Not quite. Answer: ${question.answer}`
  })
}

function escapeHtml(value: string) {
  const element = document.createElement('span')
  element.textContent = value
  return element.innerHTML
}
