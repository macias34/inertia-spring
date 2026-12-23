export type Note = {
  id: number
  title: string
  body: string
}

export type Latest = {
  notes: Note[]
  loadedAt: string
}

export type Count = {
  total: number
  countedAt: string
}

export type Figures = {
  words: number
  longestWord: string
}
