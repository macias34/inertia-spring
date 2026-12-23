export type Token = {
  text: string
  kind: 'plain' | 'keyword' | 'string' | 'annotation' | 'type' | 'number' | 'call'
}

const kotlinFiles = import.meta.glob<string>('../../src/main/kotlin/io/github/macias34/gallery/pages/*.kt', {
  query: '?raw',
  import: 'default',
  eager: true,
})

const reactFiles = import.meta.glob<string>(['./Pages/*.tsx', './components/CurrentUser.tsx', './ssr.tsx'], {
  query: '?raw',
  import: 'default',
  eager: true,
})

const KOTLIN_TOKEN =
  /(?<string>"(?:\\.|[^"\\])*")|(?<annotation>@(?:field:)?\w+)|(?<keyword>\b(?:class|data|fun|val|return|if|else|private|import|package|object|true|false|null)\b)|(?<number>\b\d+\b)|(?<type>\b[A-Z]\w*\b)|(?<call>\b[a-z]\w*(?=\s?[({]))/g

const REACT_TOKEN =
  /(?<string>"[^"]*"|'[^']*'|`[^`]*`)|(?<keyword>\b(?:import|from|export|default|async|await|function|const|return|type|if|else|new|true|false|null|undefined)\b)|(?<number>\b\d+\b)|(?<type>\b[A-Z]\w*\b)|(?<call>\b[a-z]\w*(?=\())/g

const isKotlin = (path: string) => path.endsWith('.kt')

function withoutImports(lines: string[]) {
  const lastImport = lines.findLastIndex((line) => line.startsWith('import '))
  return lines.slice(lastImport + 2)
}

export function linesOf(path: string): string[] {
  const nameInItsFolder = path.slice(path.lastIndexOf('/'))
  const files = isKotlin(path) ? kotlinFiles : reactFiles
  const source = Object.entries(files).find(([file]) => file.endsWith(nameInItsFolder))?.[1]
  if (source === undefined) throw new Error(`No file at ${path}`)

  const lines = source.trimEnd().split('\n')
  return isKotlin(path) ? withoutImports(lines) : lines
}

export function tokensOf(line: string, path: string): Token[] {
  const tokens: Token[] = []
  let end = 0
  for (const match of line.matchAll(isKotlin(path) ? KOTLIN_TOKEN : REACT_TOKEN)) {
    const kind = Object.entries(match.groups ?? {}).find(([, text]) => text !== undefined)?.[0] as Token['kind']
    if (match.index > end) tokens.push({ text: line.slice(end, match.index), kind: 'plain' })
    tokens.push({ text: match[0], kind })
    end = match.index + match[0].length
  }
  if (end < line.length) tokens.push({ text: line.slice(end), kind: 'plain' })
  return tokens
}
