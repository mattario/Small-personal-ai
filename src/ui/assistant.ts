import {
  isAndroidApp,
  pocketAcademic,
  type AssistantState,
  type ChatMessage,
} from '../services/pocket-academic'
import { escapeHtml } from './html'

export async function renderAssistant(root: HTMLElement) {
  const plugin = pocketAcademic
  if (!isAndroidApp || !plugin) {
    root.innerHTML = `
      <section><h2>On-device assistant</h2>
      <p>Local GGUF inference is available in the Android app, not in this browser.</p></section>`
    return
  }

  let activeConversationId: string | undefined
  let notice = ''
  let selectedProvider: 'qwen' | 'gemini' = 'gemini'

  const render = async () => {
    const state = await plugin.getState()
    if (!activeConversationId || !state.conversations.some((item) => item.id === activeConversationId)) {
      activeConversationId = state.conversations[0]?.id
    }
    const messages = activeConversationId
      ? (await plugin.getMessages({ conversationId: activeConversationId })).messages
      : []
    root.innerHTML = `
      <section>
        <h2>Pocket Academic</h2>
        <p>Inference runs locally with llama.cpp. No AI model or study documents are bundled.</p>
        <div id="notice" role="status">${escapeHtml(notice)}</div>
        <button id="import-model">Import GGUF model</button>
        ${modelList(state)}
        ${state.loadedModelId
          ? '<p>Model loaded in memory. Loading uses CPU only and may be slow on older phones.</p><button id="unload-model">Unload model</button>'
          : '<p>Import a compatible GGUF model and load it before chatting. The app never downloads a model.</p>'}
      </section>


      <section>
        <h2>Conversations</h2>
        <button id="new-conversation">New conversation</button>
        <div>${state.conversations.map((conversation) =>
          `<button data-conversation="${escapeHtml(conversation.id)}" ${conversation.id === activeConversationId ? 'aria-current="true"' : ''}>
            ${escapeHtml(conversation.title)}
          </button>`).join('')}</div>
        <div id="messages">${messageList(messages)}</div>
        <form id="chat-form">
          <label>AI provider
            <select name="provider" id="chat-provider">
              <option value="gemini" ${selectedProvider === 'gemini' ? 'selected' : ''}>Gemini (online)</option>
              <option value="qwen" ${selectedProvider === 'qwen' ? 'selected' : ''}>Qwen (offline)</option>
            </select>
          </label>
          <p>Gemini requires internet. Qwen runs locally and requires a loaded GGUF model.</p>
          <textarea name="prompt" maxlength="8000" placeholder="Ask an academic question" required></textarea>
          <button id="send-message" ${selectedProvider === 'qwen' && !state.loadedModelId ? 'disabled' : ''}>Send</button>
        </form>
        <p>Indexed document excerpts are included when relevant. Review citations in the answer; retrieval is local and may be incomplete.</p>
      </section>
      <section>
        <h2>Local documents</h2>
        <button id="import-document">Import PDF, DOCX, or text</button>
        ${documentList(state)}
      </section>
      <section>
        <h2>Math verification</h2>
        <form id="calculate-form">
          <input name="expression" placeholder="(12 + 8) * 3 / 4" required>
          <button>Calculate</button>
        </form>
        <form id="verify-form">
          <input name="expression" placeholder="Expression, e.g. sqrt(81) + 2^3" required>
          <input name="claimedAnswer" placeholder="Proposed answer" required>
          <button>Verify independently</button>
        </form>
        ${verificationList(state)}
      </section>
      <section>
        <h2>Binomial probability</h2>
        <form id="probability-form">
          <label>Trials (n)<input name="trials" type="number" min="0" max="1000" value="10" required></label>
          <label>Successes (k)<input name="successes" type="number" min="0" value="3" required></label>
          <label>Success probability<input name="probability" type="number" min="0" max="1" step="any" value="0.5" required></label>
          <select name="event" aria-label="Probability event">
            <option value="exactly">Exactly k successes</option>
            <option value="atMost">At most k successes</option>
          </select>
          <button>Calculate probability</button>
        </form>
        <p>Assumes independent trials with the same success probability. Supports binomial exact and cumulative probabilities for up to 1,000 trials.</p>
      </section>
      <section>
        <h2>Finance: time value of money</h2>
        <form id="finance-form">
          <label>Calculation
            <select name="operation">
              <option value="futureValue">Future value</option>
              <option value="presentValue">Present value</option>
              <option value="periodicPayment">Loan payment per period</option>
              <option value="netPresentValue">Net present value</option>
            </select>
          </label>
          <label>Amount / principal<input name="amount" type="number" step="any" value="1000" required></label>
          <label>Rate per period (%)<input name="periodicRate" type="number" step="any" value="5" required></label>
          <label>Number of periods<input name="periods" type="number" min="1" max="10000" value="12" required></label>
          <label>NPV cash flows (semicolon-separated; first is today)
            <input name="cashFlows" placeholder="-1000; 600; 600" value="-1000; 600; 600">
          </label>
          <button>Calculate finance result</button>
        </form>
        <p>Uses a constant rate per period. Loan payments assume equal end-of-period payments; NPV treats the first cash flow as time zero. This calculator does not provide financial advice.</p>
      </section>
      <section>
        <h2>Source study questions</h2>
        <form id="generate-question-form">
          <input name="topic" placeholder="Topic or leave blank for all documents">
          <button ${state.documents.length ? '' : 'disabled'}>Generate from sources</button>
        </form>
        ${studyQuestionList(state)}
      </section>
`

    root.querySelector('#chat-provider')?.addEventListener('change', (event) => {
      selectedProvider = (event.currentTarget as HTMLSelectElement).value as 'qwen' | 'gemini'
      const sendButton = root.querySelector<HTMLButtonElement>('#send-message')
      if (sendButton) sendButton.disabled = selectedProvider === 'qwen' && !state.loadedModelId
    })

    root.querySelector('#import-document')?.addEventListener('click', () =>
      act(async () => { await plugin.importDocument(); notice = 'Document extracted and indexed locally.' }))
    root.querySelectorAll<HTMLButtonElement>('[data-delete-document]').forEach((button) =>
      button.addEventListener('click', () => act(async () => {
        const documentId = button.dataset.deleteDocument
        if (!documentId || !window.confirm('Remove this document and its indexed text?')) return
        await plugin.deleteDocument({ documentId })
        notice = 'Document removed from local knowledge.'
      })))
    root.querySelector('#calculate-form')?.addEventListener('submit', (event) => {
      event.preventDefault()
      const form = event.currentTarget as HTMLFormElement
      const expression = new FormData(form).get('expression') as string
      void act(async () => {
        const result = await plugin.calculate({ expression })
        notice = `${result.expression} = ${result.value}`
      })
    })
    root.querySelector('#verify-form')?.addEventListener('submit', (event) => {
      event.preventDefault()
      const form = event.currentTarget as HTMLFormElement
      const data = new FormData(form)
      void act(async () => {
        const result = await plugin.verifyMathAnswer({
          expression: data.get('expression') as string,
          claimedAnswer: data.get('claimedAnswer') as string,
        })
        notice = result.isCorrect
          ? `Verified correct: ${result.expression} = ${result.computedAnswer}.`
          : `Incorrect: ${result.expression} = ${result.computedAnswer}; proposed ${result.claimedAnswer}.`
      })
    })
    root.querySelector('#probability-form')?.addEventListener('submit', (event) => {
      event.preventDefault()
      const data = new FormData(event.currentTarget as HTMLFormElement)
      void act(async () => {
        const result = await plugin.calculateBinomialProbability({
          trials: Number(data.get('trials')),
          successes: Number(data.get('successes')),
          probability: Number(data.get('probability')),
          event: data.get('event') as 'exactly' | 'atMost',
        })
        const eventText = result.event === 'exactly'
          ? `P(X = ${result.successes})`
          : `P(X ≤ ${result.successes})`
        notice = `${eventText} = ${(result.result * 100).toFixed(4)}%`
      })
    })
    root.querySelector('#finance-form')?.addEventListener('submit', (event) => {
      event.preventDefault()
      const data = new FormData(event.currentTarget as HTMLFormElement)
      void act(async () => {
        const result = await plugin.calculateFinance({
          operation: data.get('operation') as
            | 'futureValue'
            | 'presentValue'
            | 'periodicPayment'
            | 'netPresentValue',
          amount: Number(data.get('amount')),
          periodicRate: Number(data.get('periodicRate')) / 100,
          periods: Number(data.get('periods')),
          cashFlows: String(data.get('cashFlows') ?? ''),
        })
        notice = `${result.operation}: ${result.result.toFixed(2)}`
      })
    })
    root.querySelector('#generate-question-form')?.addEventListener('submit', (event) => {
      event.preventDefault()
      const form = event.currentTarget as HTMLFormElement
      const topic = new FormData(form).get('topic') as string
      void act(async () => {
        await plugin.generateStudyQuestions({ topic })
        notice = 'Generated source-derived study questions.'
      })
    })
    root.querySelectorAll<HTMLButtonElement>('[data-study-question]').forEach((button) =>
      button.addEventListener('click', () => {
        const questionId = button.dataset.studyQuestion
        if (!questionId) return
        const answer = window.prompt('Answer this source-derived question:')
        if (!answer) return
        void act(async () => {
          const result = await plugin.submitStudyAnswer({ questionId, answer })
          notice = result.isCorrect
            ? `Correct. Source: ${result.documentName}, page ${result.pageStart}.`
            : `Incorrect. The source answer is ${result.correctAnswer}: ${result.sourceText}`
          if (result.mastered) notice += ' Mastered after two consecutive correct answers.'
        })
      }))
    root.querySelector('#import-model')?.addEventListener('click', () =>
      act(async () => { await plugin.importModel(); notice = 'Model imported into private app storage.' }))
    root.querySelectorAll<HTMLButtonElement>('[data-load-model]').forEach((button) =>
      button.addEventListener('click', () => act(async () => {
        const modelId = button.dataset.loadModel
        if (!modelId) return
        const loaded = await plugin.loadModel({ modelId })
        notice = `Loaded ${loaded.name}; context ${loaded.contextTokens} tokens; estimated RAM ${formatBytes(loaded.estimatedRamBytes)}.`
      })))
    root.querySelectorAll<HTMLButtonElement>('[data-delete-model]').forEach((button) =>
      button.addEventListener('click', () => act(async () => {
        const modelId = button.dataset.deleteModel
        if (!modelId || !window.confirm('Remove this model from this device?')) return
        await plugin.deleteModel({ modelId })
        if (state.loadedModelId === modelId) notice = 'Model removed.'
      })))
    root.querySelector('#unload-model')?.addEventListener('click', () =>
      act(async () => { await plugin.unloadModel(); notice = 'Model unloaded from memory.' }))
    root.querySelector('#new-conversation')?.addEventListener('click', () =>
      act(async () => {
        const conversation = await plugin.createConversation()
        activeConversationId = conversation.id
        notice = ''
      }))
    root.querySelectorAll<HTMLButtonElement>('[data-conversation]').forEach((button) =>
      button.addEventListener('click', () => {
        activeConversationId = button.dataset.conversation
        void renderSafely()
      }))
    root.querySelector('#chat-form')?.addEventListener('submit', (event) => {
      event.preventDefault()
      const form = event.currentTarget as HTMLFormElement
      const prompt = new FormData(form).get('prompt') as string
      void act(async () => {
        const response = await plugin.sendMessage({
          conversationId: activeConversationId,
          prompt,
          provider: selectedProvider,
        })
        activeConversationId = response.conversationId
        notice = ''
      })
    })
  }

  const renderSafely = async () => {
    try {
      await render()
    } catch (error) {
      const message = error instanceof Error ? error.message : 'Could not load local assistant state.'
      root.innerHTML = `<p role="alert">${escapeHtml(message)}</p><button id="retry">Retry</button>`
      root.querySelector('#retry')?.addEventListener('click', () => void renderSafely())
    }
  }

  const act = async (operation: () => Promise<void>) => {
    notice = 'Generating your answer…'
    await renderSafely()
    try {
      await operation()
    } catch (error) {
      notice = error instanceof Error ? error.message : 'The offline operation failed.'
    }
    await renderSafely()
  }

  await renderSafely()
}

function modelList(state: AssistantState) {
  if (!state.models.length) return '<p>No local models imported.</p>'
  return `<ul>${state.models.map((model) => `
    <li>${escapeHtml(model.name)} (${formatBytes(model.bytes)})
      ${state.loadedModelId === model.id
        ? '<strong>Loaded</strong>'
        : state.loadedModelId
          ? '<span>Unload the active model to switch.</span>'
          : `<button data-load-model="${escapeHtml(model.id)}">Load</button>`}
      <button data-delete-model="${escapeHtml(model.id)}">Remove</button>
    </li>`).join('')}</ul>`
}

function documentList(state: AssistantState) {
  if (!state.documents.length) return '<p>No documents indexed.</p>'
  return `<ul>${state.documents.map((document) => `
    <li>${escapeHtml(document.name)} (${formatBytes(document.bytes)})
      <button data-delete-document="${escapeHtml(document.id)}">Remove</button>
    </li>`).join('')}</ul>`
}

function verificationList(state: AssistantState) {
  if (!state.mathVerifications.length) return '<p>No math checks recorded.</p>'
  return `<ul>${state.mathVerifications.slice(0, 10).map((item) => `
    <li>${escapeHtml(item.expression)} = ${escapeHtml(item.computedAnswer)}
      ${item.claimedAnswer === null
        ? ''
        : item.isCorrect
          ? ' — independently verified correct'
          : ` — proposed ${escapeHtml(item.claimedAnswer)} was incorrect`}
    </li>`).join('')}</ul>`
}

function studyQuestionList(state: AssistantState) {
  if (!state.studyQuestions.length) return '<p>No outstanding source questions.</p>'
  return `<ul>${state.studyQuestions.map((question) => `
    <li>
      ${escapeHtml(question.prompt)}
      <span>— ${escapeHtml(question.documentName)}, page ${question.pageStart}</span>
      <button data-study-question="${escapeHtml(question.id)}">Answer</button>
    </li>`).join('')}</ul>`
}

function messageList(messages: ChatMessage[]) {
  return messages.map((message) => `
    <article><strong>${message.role === 'user' ? 'You' : 'Pocket Academic'}</strong>
    <p>${escapeHtml(message.content)}</p>
    ${message.evidenceAudit ? evidenceAuditView(message.evidenceAudit) : ''}
    </article>`).join('')
}

function evidenceAuditView(audit: NonNullable<ChatMessage['evidenceAudit']>) {
  const status = {
    no_evidence: 'No local excerpts were retrieved for this answer.',
    no_assessable_claims: 'No factual claims could be assessed.',
    no_lexical_matches: 'No lexical matches were found in retrieved excerpts.',
    partial_lexical_matches: 'Some claims have possible lexical matches.',
    lexical_matches_found: 'Claims have possible lexical matches.',
  }[audit.status]
  const claims = audit.claims.length
    ? `<ul>${audit.claims.map((claim) => `
        <li><p>${escapeHtml(claim.claim)}</p>
          ${claim.matches.length
            ? claim.matches.map((match) => `
              <blockquote>${escapeHtml(match.excerpt)}</blockquote>
              <small>Possible source: ${escapeHtml(match.documentName)}, page${match.pageStart === match.pageEnd ? '' : 's'} ${match.pageStart}${match.pageStart === match.pageEnd ? '' : `–${match.pageEnd}`}. Shared terms: ${escapeHtml(match.sharedTerms.join(', '))}.</small>`).join('')
            : '<small>No lexical match found in retrieved excerpts.</small>'}
        </li>`).join('')}</ul>`
    : ''
  return `<aside><strong>Evidence review: ${status}</strong>${claims}
    <small>Lexical overlap only—not semantic or correctness verification. Review the source passage yourself.</small></aside>`
}

function formatBytes(bytes: number) {
  return `${(bytes / (1024 ** 3)).toFixed(2)} GiB`
}
