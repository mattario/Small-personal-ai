import { Capacitor, registerPlugin } from '@capacitor/core'

export interface LocalModel {
  id: string
  name: string
  bytes: number
  importedAt: number
  selected: boolean
}

export interface Conversation {
  id: string
  title: string
  updatedAt: number
}

export interface ChatMessage {
  id: string
  conversationId: string
  role: 'user' | 'assistant'
  content: string
  createdAt: number
  evidenceAudit: AnswerEvidenceAudit | null
}

export interface AnswerEvidenceAudit {
  status:
    | 'no_evidence'
    | 'no_assessable_claims'
    | 'no_lexical_matches'
    | 'partial_lexical_matches'
    | 'lexical_matches_found'
  claims: AnswerEvidenceClaim[]
}

export interface AnswerEvidenceClaim {
  claim: string
  matches: AnswerEvidenceMatch[]
}

export interface AnswerEvidenceMatch {
  documentName: string
  pageStart: number
  pageEnd: number
  sharedTerms: string[]
  excerpt: string
}

export interface AcademicDocument {
  id: string
  name: string
  mimeType: string
  bytes: number
  importedAt: number
}

export interface MathVerification {
  id: string
  expression: string
  claimedAnswer: string | null
  computedAnswer: string
  isCorrect: boolean
  createdAt: number
}

export interface StudyQuestion {
  id: string
  prompt: string
  answer: string
  documentId: string
  documentName: string
  pageStart: number
  pageEnd: number
  sourceText: string
  correctStreak: number
  mastered: boolean
  createdAt: number
}

export interface AssistantState {
  models: LocalModel[]
  conversations: Conversation[]
  documents: AcademicDocument[]
  mathVerifications: MathVerification[]
  studyQuestions: StudyQuestion[]
  loadedModelId: string | null
}

export interface PocketAcademicPlugin {
  getState(): Promise<AssistantState>
  importModel(): Promise<LocalModel>
  loadModel(options: { modelId: string }): Promise<{
    modelId: string
    name: string
    contextTokens: number
    threads: number
    estimatedRamBytes: number
  }>
  unloadModel(): Promise<{ loadedModelId: null }>
  deleteModel(options: { modelId: string }): Promise<{ deletedModelId: string }>
  importDocument(): Promise<AcademicDocument>
  deleteDocument(options: { documentId: string }): Promise<{ deletedDocumentId: string }>
  calculate(options: { expression: string }): Promise<{ expression: string; value: string }>
  verifyMathAnswer(options: {
    expression: string
    claimedAnswer: string
  }): Promise<{
    expression: string
    claimedAnswer: string
    computedAnswer: string
    isCorrect: boolean
  }>
  calculateBinomialProbability(options: {
    trials: number
    successes: number
    probability: number
    event: 'exactly' | 'atMost'
  }): Promise<{
    event: 'exactly' | 'atMost'
    trials: number
    successes: number
    probability: number
    result: number
  }>
  calculateFinance(options: {
    operation: 'futureValue' | 'presentValue' | 'periodicPayment' | 'netPresentValue'
    amount: number
    periodicRate: number
    periods: number
    cashFlows: string
  }): Promise<{
    operation: 'futureValue' | 'presentValue' | 'periodicPayment' | 'netPresentValue'
    result: number
  }>
  generateStudyQuestions(options: { topic: string }): Promise<{ questions: StudyQuestion[] }>
  submitStudyAnswer(options: {
    questionId: string
    answer: string
  }): Promise<{
    isCorrect: boolean
    correctAnswer: string
    sourceText: string
    documentName: string
    pageStart: number
    mastered: boolean
  }>
  createConversation(): Promise<Conversation>
  getMessages(options: { conversationId: string }): Promise<{ messages: ChatMessage[] }>
  sendMessage(options: { conversationId?: string; prompt: string; provider: 'qwen' | 'gemini' }): Promise<{
    conversationId: string
    message: ChatMessage
  }>
}

export const isAndroidApp = Capacitor.getPlatform() === 'android'

export const pocketAcademic = isAndroidApp
  ? registerPlugin<PocketAcademicPlugin>('PocketAcademic')
  : null
