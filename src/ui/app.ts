import { renderNotes } from './notes'
import { renderTest } from './test'
import { renderMistakes } from './mistakes'
import { renderStats } from './stats'
import { renderAssistant } from './assistant'
import { exportBackup, importBackup } from '../services/backup'
import { isAndroidApp, pocketAcademic } from '../services/pocket-academic'

type Screen = 'assistant' | 'notes' | 'test' | 'mistakes' | 'stats'

export function renderApp(root: HTMLDivElement) {
  let screen: Screen = 'assistant'
  const render = () => {
    root.innerHTML = `
      <header><h1>Pocket Academic</h1></header>
      <nav>${(['assistant', 'notes', 'test', 'mistakes', 'stats'] as Screen[])
        .map((name) => `<button data-screen="${name}" class="${screen === name ? 'active' : ''}">${name}</button>`).join('')}
        <button id="export">Export backup</button>
        <button id="import">Import study material</button>
        <button id="restore-backup">Restore backup</button>
        <input id="import-file" type="file" accept=".json,application/json" hidden>
      </nav><main id="screen"></main>`
    root.querySelectorAll<HTMLButtonElement>('[data-screen]').forEach((button) =>
      button.onclick = () => { screen = button.dataset.screen as Screen; render() })
    root.querySelector('#export')!.addEventListener('click', exportJson)
    root.querySelector('#import')!.addEventListener('click', () => { void importStudyMaterial() })
    root.querySelector('#restore-backup')!.addEventListener('click', () =>
      (root.querySelector('#import-file') as HTMLInputElement).click())
    root.querySelector('#import-file')!.addEventListener('change', importJson)
    const screenRoot = root.querySelector('#screen') as HTMLElement
    if (screen === 'assistant') renderAssistant(screenRoot)
    if (screen === 'notes') renderNotes(screenRoot, render)
    if (screen === 'test') renderTest(screenRoot)
    if (screen === 'mistakes') renderMistakes(screenRoot)
    if (screen === 'stats') renderStats(screenRoot)
  }
  render()
}

async function exportJson() {
  const data = await exportBackup()
  const url = URL.createObjectURL(new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' }))
  const link = document.createElement('a')
  link.href = url
  link.download = `study-backup-${new Date().toISOString().slice(0, 10)}.json`
  link.click()
  URL.revokeObjectURL(url)
}

async function importStudyMaterial() {
  if (!isAndroidApp || !pocketAcademic) {
    window.alert('Study document importing is available in the installed Android app.')
    return
  }

  try {
    const document = await pocketAcademic.importDocument()
    window.alert(`Imported and indexed: ${document.name}`)
    window.location.reload()
  } catch (error) {
    const message = error instanceof Error
      ? error.message
      : 'The document could not be imported.'
    window.alert(`Import failed: ${message}`)
  }
}

async function importJson(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  await importBackup(JSON.parse(await file.text()))
  window.location.reload()
}
