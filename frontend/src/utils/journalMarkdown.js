import MarkdownIt from 'markdown-it'

const markdown = new MarkdownIt({ html: false, breaks: true })
const SMALL_NOTE = /<small>([^<>\n]*)<\/small>/iy
const PREVIEW_LINES = 8

markdown.inline.ruler.before('html_inline', 'small_note', (state, silent) => {
  SMALL_NOTE.lastIndex = state.pos
  const note = SMALL_NOTE.exec(state.src)
  const end = SMALL_NOTE.lastIndex
  if (!note || end > state.posMax) return false

  if (!silent) {
    state.push('small_open', 'small', 1)
    state.push('text', '', 0).content = note[1]
    state.push('small_close', 'small', -1)
  }
  state.pos = end
  return true
})

const renderImage = markdown.renderer.rules.image
markdown.renderer.rules.image = (tokens, index, options, env, renderer) => {
  const token = tokens[index]
  token.attrSet('loading', 'lazy')
  token.attrSet('decoding', 'async')
  token.attrSet('referrerpolicy', 'no-referrer')
  const image = renderImage(tokens, index, options, env, renderer)
  for (let previous = index - 1; previous >= 0; previous--) {
    if (tokens[previous].type === 'link_open') return image
    if (tokens[previous].type === 'link_close') break
  }
  const label = token.attrGet('alt') ? '' : ' aria-label="查看大图"'
  return `<button type="button" class="image-trigger" aria-haspopup="dialog"${label}>${image}</button>`
}

markdown.renderer.rules.table_open = () => '<div class="markdown-table" role="region" aria-label="文档表格" tabindex="0"><table>\n'
markdown.renderer.rules.table_close = () => '</table></div>\n'

function inlineText(tokens) {
  return tokens.map((token) => {
    switch (token.type) {
      case 'text':
      case 'code_inline':
        return token.content
      case 'softbreak':
      case 'hardbreak':
        return '\n'
      case 'image':
        return inlineText(token.children)
      default:
        return ''
    }
  }).join('')
}

function previewOf(tokens, limit) {
  const text = tokens.map((token) => {
    if (token.type === 'inline') return inlineText(token.children)
    if (token.type === 'fence' || token.type === 'code_block') return token.content.trimEnd()
    return ''
  }).filter(Boolean).join('\n\n').trim()

  const firstLines = text.split('\n', PREVIEW_LINES + 1).slice(0, PREVIEW_LINES).join('\n')
  const excerpt = Array.from(firstLines.slice(0, limit * 2)).slice(0, limit).join('')
  return excerpt.length < text.length ? `${excerpt.trimEnd()}…`.split(/\n{2,}/) : null
}

export function renderJournalMarkdown(content, previewLimit) {
  const env = {}
  const tokens = markdown.parse(content, env)
  return {
    html: markdown.renderer.render(tokens, markdown.options, env),
    preview: previewLimit ? previewOf(tokens, previewLimit) : null,
  }
}
