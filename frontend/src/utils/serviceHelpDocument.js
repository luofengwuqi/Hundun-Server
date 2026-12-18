const DOCUMENT_HEAD = `
  <meta http-equiv="Content-Security-Policy"
    content="default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src data:; base-uri 'none'; form-action 'none'">
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <style>
    :where(body) { margin: clamp(16px, 4vw, 36px); color: #2b2622; font: 16px/1.7 sans-serif; overflow-wrap: anywhere; }
    :where(img, svg) { max-width: 100%; height: auto; }
    :where(pre) { overflow: auto; }
  </style>`

export function buildServiceHelpDocument(html) {
  const inertDocument = document.createElement('template').content.ownerDocument
  const root = inertDocument.createElement('html')
  root.innerHTML = html
  root.lang = 'zh-CN'

  for (const node of root.querySelectorAll(
    'base, meta, link, script, iframe, frame, frameset, object, embed, portal, fencedframe, form, template, animate, set',
  )) {
    node.remove()
  }
  for (const link of root.querySelectorAll('a, area')) {
    const href = link.getAttribute('href')
    link.removeAttribute('target')
    link.removeAttribute('download')
    link.removeAttribute('ping')
    link.removeAttributeNS('http://www.w3.org/1999/xlink', 'href')
    if (href?.startsWith('#')) link.setAttribute('href', `about:srcdoc${href}`)
    else link.removeAttribute('href')
  }

  const head = root.querySelector('head') || root.insertBefore(inertDocument.createElement('head'), root.firstChild)
  head.insertAdjacentHTML('afterbegin', DOCUMENT_HEAD)
  return `<!doctype html>${root.outerHTML}`
}
