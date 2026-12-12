import type { Subject } from '../schema/entities'
import { noteRepo, questionRepo, subjectRepo } from '../storage/repos'
import { id, now } from '../services/id'

export async function renderNotes(root: HTMLElement, refreshApp: () => void) {
  const [subjects, notes, questions] = await Promise.all([
    subjectRepo.list(), noteRepo.list(), questionRepo.list(),
  ])
  root.innerHTML = `
    <section><h2>Subjects</h2>
      <form id="subject-form"><input name="name" placeholder="Subject name" required>
      <button>Add subject</button></form>
      ${subjects.map((subject) => `<p>${escapeHtml(subject.name)}</p>`).join('')}
    </section>
    <section><h2>Notes</h2>
      <form id="note-form">
        ${subjectSelect(subjects)}<input name="title" placeholder="Note title" required>
        <textarea name="body" placeholder="Note"></textarea><input name="tags" placeholder="tags, comma-separated">
        <button>Add note</button>
      </form>
      ${notes.map((note) => `<article><h3>${escapeHtml(note.title)}</h3><p>${escapeHtml(note.body)}</p></article>`).join('')}
    </section>
    <section><h2>Questions</h2>
      <form id="question-form">${subjectSelect(subjects)}
        <input name="prompt" placeholder="Question" required><input name="answer" placeholder="Answer" required>
        <button>Add question</button>
      </form>
      ${questions.map((question) => `<p>${escapeHtml(question.prompt)} — ${escapeHtml(question.answer)}</p>`).join('')}
    </section>`

  bindSubjectForm(root)
  bindNoteForm(root, refreshApp)
  bindQuestionForm(root, refreshApp)
}

function subjectSelect(subjects: Subject[]) {
  return `<select name="subjectId" required>${subjects.map((subject) =>
    `<option value="${subject.id}">${escapeHtml(subject.name)}</option>`).join('')}</select>`
}

function bindSubjectForm(root: HTMLElement) {
  root.querySelector('#subject-form')?.addEventListener('submit', async (event) => {
    event.preventDefault()
    const form = event.currentTarget as HTMLFormElement
    const name = new FormData(form).get('name') as string
    const timestamp = now()
    await subjectRepo.add({ id: id(), name: name.trim(), createdAt: timestamp, updatedAt: timestamp })
    form.reset()
    await renderNotes(root, () => {})
  })
}

function bindNoteForm(root: HTMLElement, refreshApp: () => void) {
  root.querySelector('#note-form')?.addEventListener('submit', async (event) => {
    event.preventDefault()
    const form = event.currentTarget as HTMLFormElement
    const data = new FormData(form)
    const timestamp = now()
    await noteRepo.add({
      id: id(),
      subjectId: data.get('subjectId') as string,
      title: data.get('title') as string,
      body: data.get('body') as string,
      tags: (data.get('tags') as string).split(',').map((tag) => tag.trim()).filter(Boolean),
      createdAt: timestamp,
      updatedAt: timestamp,
    })
    refreshApp()
  })
}

function bindQuestionForm(root: HTMLElement, refreshApp: () => void) {
  root.querySelector('#question-form')?.addEventListener('submit', async (event) => {
    event.preventDefault()
    const form = event.currentTarget as HTMLFormElement
    const data = new FormData(form)
    const timestamp = now()
    await questionRepo.add({
      id: id(),
      subjectId: data.get('subjectId') as string,
      prompt: data.get('prompt') as string,
      answer: data.get('answer') as string,
      createdAt: timestamp,
      updatedAt: timestamp,
    })
    refreshApp()
  })
}

function escapeHtml(value: string) {
  const element = document.createElement('span')
  element.textContent = value
  return element.innerHTML
}
