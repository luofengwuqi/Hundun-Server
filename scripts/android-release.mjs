#!/usr/bin/env node

import { createHash } from 'node:crypto'
import { spawnSync } from 'node:child_process'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const VERSION_FILE = path.join(ROOT, 'android/version.properties')
const DEFAULT_APK = path.join(ROOT, 'android/app/build/outputs/apk/release/app-release.apk')
const RELEASE_ROOT = path.join(ROOT, 'android/app/build/releases')
const REPOSITORY = 'luofengwuqi/Hundun-Server'
const DEFAULT_MIN_SUPPORTED = 2_026_040_001
const MANIFEST_NAME = 'hundun-update.json'
const VERSION_PATTERN = /^(20\d{2}|21[0-4]\d)\.([1-4])\.([1-9]\d{0,3})$/

function fail(message) {
  console.error(`错误：${message}`)
  process.exit(1)
}

function parseArgs(argv) {
  const positional = []
  const options = {}
  for (let index = 0; index < argv.length; index += 1) {
    const argument = argv[index]
    if (argument === '--help' || argument === '-h') {
      options.help = true
    } else if (
      argument === '--dry-run' ||
      argument === '--write' ||
      argument === '--resume' ||
      argument === '--offline' ||
      argument === '--allow-dirty'
    ) {
      options[argument.slice(2)] = true
    } else if (argument.startsWith('--')) {
      const equals = argument.indexOf('=')
      if (equals > 0) {
        options[argument.slice(2, equals)] = argument.slice(equals + 1)
      } else {
        const value = argv[index + 1]
        if (value === undefined || value.startsWith('--')) fail(`${argument} 缺少参数值`)
        options[argument.slice(2)] = value
        index += 1
      }
    } else {
      positional.push(argument)
    }
  }
  return { command: positional[0], positional: positional.slice(1), options }
}

function versionCodeFor(versionName) {
  const match = VERSION_PATTERN.exec(versionName)
  if (!match) return null
  const code = Number(match[1]) * 1_000_000 + Number(match[2]) * 10_000 + Number(match[3])
  return code >= 1 && code <= 2_147_483_647 ? code : null
}

function partsFor(versionName) {
  const match = VERSION_PATTERN.exec(versionName)
  return match
    ? { year: Number(match[1]), quarter: Number(match[2]), sequence: Number(match[3]) }
    : null
}

function readVersion() {
  const text = fs.readFileSync(VERSION_FILE, 'utf8')
  const code = Number(/^VERSION_CODE=(\d+)\s*$/m.exec(text)?.[1])
  const name = /^VERSION_NAME=(.+?)\s*$/m.exec(text)?.[1]
  const expected = versionCodeFor(name || '')
  if (!expected || expected !== code) {
    fail(`version.properties 版本不合法：${name || '<空>'} / ${code || '<空>'}`)
  }
  return { name, code }
}

function writeVersion(name) {
  const code = versionCodeFor(name)
  if (!code) fail(`版本名不合法：${name}`)
  fs.writeFileSync(VERSION_FILE, `VERSION_CODE=${code}\nVERSION_NAME=${name}\n`, 'utf8')
  return { name, code }
}

function todayInShanghai(dateArg) {
  if (dateArg) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dateArg)) fail('--date 需要 YYYY-MM-DD')
    const [year, month, day] = dateArg.split('-').map(Number)
    return { year, month, day }
  }
  const formatted = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date())
  const [year, month, day] = formatted.split('-').map(Number)
  return { year, month, day }
}

function quarterOf(month) {
  return Math.floor((month - 1) / 3) + 1
}

function run(command, args, options = {}) {
  const result = spawnSync(command, args, {
    cwd: ROOT,
    encoding: 'utf8',
    maxBuffer: 32 * 1024 * 1024,
    ...options,
  })
  if (result.error) throw result.error
  return result
}

function sha256File(filePath) {
  const hash = createHash('sha256')
  hash.update(fs.readFileSync(filePath))
  return hash.digest('hex')
}

function findBuildTool(name) {
  const roots = [
    process.env.ANDROID_HOME,
    process.env.ANDROID_SDK_ROOT,
    path.join(os.homedir(), 'Android/Sdk'),
  ].filter(Boolean)
  for (const sdk of roots) {
    const buildTools = path.join(sdk, 'build-tools')
    if (!fs.existsSync(buildTools)) continue
    const versions = fs
      .readdirSync(buildTools)
      .sort((left, right) => right.localeCompare(left, undefined, { numeric: true }))
    for (const version of versions) {
      const candidate = path.join(buildTools, version, name)
      if (fs.existsSync(candidate)) return candidate
      if (fs.existsSync(`${candidate}.bat`)) return `${candidate}.bat`
    }
  }
  fail(`找不到 Android build-tools 的 ${name}，请设置 ANDROID_HOME`)
}

function validateApk(apkPath, version) {
  if (!fs.existsSync(apkPath) || !fs.statSync(apkPath).isFile()) {
    fail(`找不到 Release APK：${apkPath}`)
  }
  const aapt = findBuildTool('aapt')
  const badging = run(aapt, ['dump', 'badging', apkPath])
  if (badging.status !== 0) fail(`aapt 读取 APK 失败：${badging.stderr.trim()}`)
  const packageLine = badging.stdout.split('\n').find((line) => line.startsWith('package:'))
  if (!packageLine) fail('APK 缺少 package 信息')
  const packageName = /name='([^']+)'/.exec(packageLine)?.[1]
  const versionCode = Number(/versionCode='(\d+)'/.exec(packageLine)?.[1])
  const versionName = /versionName='([^']+)'/.exec(packageLine)?.[1]
  if (packageName !== 'com.hundun.server.android') {
    fail(`APK 包名不符：${packageName || '<空>'}`)
  }
  if (versionCode !== version.code || versionName !== version.name) {
    fail(
      `APK 版本与 version.properties 不一致：APK ${versionName}/${versionCode}，` +
        `仓库 ${version.name}/${version.code}`,
    )
  }
  if (/^application-debuggable:/m.test(badging.stdout)) {
    fail('APK 声明了 debuggable，不能作为正式发布包')
  }
  const apksigner = findBuildTool('apksigner')
  const verified = run(apksigner, ['verify', '--verbose', '--print-certs', apkPath])
  if (verified.status !== 0) {
    fail(`APK 签名校验失败：${(verified.stderr || verified.stdout).trim()}`)
  }
  const signer = /Signer #1 certificate SHA-256 digest: ([0-9a-f]{64})/i.exec(verified.stdout)?.[1]
  if (!signer) fail('无法读取 APK 签名证书指纹')
  return { signer: signer.toLowerCase() }
}

function normalizeNotes(notes) {
  const value = (notes || '').replace(/\r\n/g, '\n').trim()
  if (value.length > 2000) fail('更新说明超过 2000 字符')
  if (value.includes('\u0000')) fail('更新说明包含非法字符')
  return value
}

function readReleaseArtifacts() {
  const version = readVersion()
  const outputDir = path.join(RELEASE_ROOT, version.name)
  const apkName = `hundun-server-${version.name}.apk`
  const apkPath = path.join(outputDir, apkName)
  const manifestPath = path.join(outputDir, MANIFEST_NAME)
  if (!fs.existsSync(apkPath) || !fs.existsSync(manifestPath)) {
    fail(`发布目录缺少产物，请先执行 prepare：${outputDir}`)
  }
  let manifest
  try {
    manifest = JSON.parse(fs.readFileSync(manifestPath, 'utf8'))
  } catch (error) {
    fail(`更新清单不是合法 JSON：${error.message}`)
  }
  if (
    manifest.schema !== 1 ||
    manifest.versionCode !== version.code ||
    manifest.versionName !== version.name ||
    manifest.apkAsset !== apkName ||
    !/^[0-9a-f]{64}$/.test(manifest.sha256 || '') ||
    !Number.isInteger(manifest.sizeBytes) ||
    manifest.sizeBytes <= 0 ||
    !Number.isInteger(manifest.minSupportedVersionCode) ||
    manifest.minSupportedVersionCode < 0 ||
    manifest.minSupportedVersionCode > manifest.versionCode ||
    typeof manifest.notes !== 'string' ||
    manifest.notes.length > 2000
  ) {
    fail('更新清单字段或版本与当前仓库不一致')
  }
  const apkBytes = fs.readFileSync(apkPath)
  if (apkBytes.length !== manifest.sizeBytes) {
    fail(`APK 大小与清单不一致：${apkBytes.length} != ${manifest.sizeBytes}`)
  }
  if (sha256File(apkPath) !== manifest.sha256) {
    fail('APK SHA-256 与清单不一致')
  }
  return { version, outputDir, apkName, apkPath, manifestPath, manifest }
}

function listLocalTags() {
  const result = run('git', ['tag', '--list'])
  if (result.status !== 0) return []
  return result.stdout.split(/\r?\n/).filter(Boolean)
}

async function fetchJson(url, options = {}) {
  const response = await fetch(url, {
    ...options,
    signal: AbortSignal.timeout(options.timeoutMs || 12_000),
    headers: {
      Accept: 'application/json',
      'User-Agent': 'HundunServerAndroidRelease',
      ...(options.headers || {}),
    },
  })
  if (!response.ok) {
    const body = (await response.text()).slice(0, 300)
    throw new Error(`HTTP ${response.status}${body ? `: ${body}` : ''}`)
  }
  return response.json()
}

async function listRemoteReleases() {
  const providers = [
    {
      name: 'GitHub',
      url: `https://api.github.com/repos/${REPOSITORY}/releases?per_page=100`,
    },
    {
      name: 'Gitee',
      url: `https://gitee.com/api/v5/repos/${REPOSITORY}/releases?per_page=100`,
    },
  ]
  const tags = []
  for (const provider of providers) {
    try {
      const releases = await fetchJson(provider.url)
      if (Array.isArray(releases)) {
        for (const release of releases) {
          if (typeof release?.tag_name === 'string') tags.push(release.tag_name)
        }
      }
    } catch (error) {
      console.warn(`提示：读取 ${provider.name} Release 列表失败（${error.message}），将仅参考本地版本。`)
    }
  }
  return tags
}

async function commandNextVersion(options) {
  const date = todayInShanghai(options.date)
  const dateQuarter = { year: date.year, quarter: quarterOf(date.month) }
  const current = readVersion()
  const currentParts = partsFor(current.name)
  let target = dateQuarter
  if (
    currentParts.year > dateQuarter.year ||
    (currentParts.year === dateQuarter.year && currentParts.quarter > dateQuarter.quarter)
  ) {
    target = { year: currentParts.year, quarter: currentParts.quarter }
  }
  let maxSequence = 0
  const noteSequence = (tag) => {
    const name = tag.startsWith('v') ? tag.slice(1) : tag
    const parts = partsFor(name)
    if (parts && parts.year === target.year && parts.quarter === target.quarter) {
      maxSequence = Math.max(maxSequence, parts.sequence)
    }
  }
  listLocalTags().forEach(noteSequence)
  if (partsFor(current.name).year === target.year && partsFor(current.name).quarter === target.quarter) {
    maxSequence = Math.max(maxSequence, partsFor(current.name).sequence)
  }
  if (options.offline !== true) {
    ;(await listRemoteReleases()).forEach(noteSequence)
  }
  const nextName = `${target.year}.${target.quarter}.${maxSequence + 1}`
  const nextCode = versionCodeFor(nextName)
  if (options.write) {
    writeVersion(nextName)
    console.log(`已写入 ${path.relative(ROOT, VERSION_FILE)}：${nextName}（构建 ${nextCode}）`)
  } else {
    console.log(`${nextName}（构建 ${nextCode}）`)
  }
}

function commandPrepare(options) {
  const version = readVersion()
  const apkPath = path.resolve(ROOT, options.apk || DEFAULT_APK)
  const signature = validateApk(apkPath, version)
  let notes = ''
  if (options['notes-file']) {
    const notesPath = path.resolve(process.cwd(), options['notes-file'])
    if (!fs.existsSync(notesPath)) fail(`找不到更新说明文件：${notesPath}`)
    notes = fs.readFileSync(notesPath, 'utf8')
  } else if (options.notes) {
    notes = options.notes
  }
  notes = normalizeNotes(notes)

  let minSupported = DEFAULT_MIN_SUPPORTED
  if (options['min-supported']) {
    const raw = options['min-supported']
    minSupported = /^\d+$/.test(raw) ? Number(raw) : versionCodeFor(raw)
    if (!Number.isInteger(minSupported) || minSupported < 0 || minSupported > version.code) {
      fail('--min-supported 必须是合法版本名或 0 到当前 versionCode 之间的整数')
    }
  }
  if (minSupported > version.code) fail('minSupportedVersionCode 不能高于当前版本')

  const outputDir = path.join(RELEASE_ROOT, version.name)
  fs.rmSync(outputDir, { recursive: true, force: true })
  fs.mkdirSync(outputDir, { recursive: true })
  const apkName = `hundun-server-${version.name}.apk`
  const targetApk = path.join(outputDir, apkName)
  fs.copyFileSync(apkPath, targetApk)
  const manifest = {
    schema: 1,
    versionCode: version.code,
    versionName: version.name,
    minSupportedVersionCode: minSupported,
    sha256: sha256File(targetApk),
    sizeBytes: fs.statSync(targetApk).size,
    apkAsset: apkName,
    notes,
  }
  const manifestPath = path.join(outputDir, MANIFEST_NAME)
  fs.writeFileSync(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`, 'utf8')
  fs.writeFileSync(
    path.join(outputDir, 'SHA256SUMS'),
    `${sha256File(targetApk)}  ${apkName}\n${sha256File(manifestPath)}  ${MANIFEST_NAME}\n`,
    'utf8',
  )
  console.log(`版本：${version.name}（构建 ${version.code}）`)
  console.log(`APK：${path.relative(ROOT, targetApk)} (${manifest.sizeBytes} 字节)`)
  console.log(`清单：${path.relative(ROOT, manifestPath)}`)
  console.log(`SHA-256：${manifest.sha256}`)
  console.log(`签名证书 SHA-256：${signature.signer}`)
  console.log(`最低支持构建：${minSupported}`)
}

function resolveGiteeToken() {
  const fromEnv = (process.env.GITEE_TOKEN || process.env.GITEE_ACCESS_TOKEN || '').trim()
  if (fromEnv) return fromEnv
  const result = spawnSync('git', ['credential', 'fill'], {
    cwd: ROOT,
    encoding: 'utf8',
    input: 'protocol=https\nhost=gitee.com\n\n',
    timeout: 8_000,
    env: { ...process.env, GIT_TERMINAL_PROMPT: '0' },
  })
  if (result.status === 0) {
    const match = /^password=(.+)$/m.exec(result.stdout || '')
    if (match?.[1]?.trim()) return match[1].trim()
  }
  fail('缺少 Gitee 凭据：请设置 GITEE_TOKEN，或在 git 凭据中配置 gitee.com 的访问令牌')
}

function ensureCleanTree(options) {
  if (options['allow-dirty']) return
  const status = run('git', ['status', '--porcelain'])
  if (status.status !== 0) fail('无法检查 Git 工作区')
  if (status.stdout.trim()) {
    fail('发布前请先提交并推送工作区改动，避免从脏工作树生成 Release；仅调试可用 --allow-dirty')
  }
}

function giteeUrl(suffix, token) {
  return `https://gitee.com/api/v5/repos/${REPOSITORY}${suffix}${suffix.includes('?') ? '&' : '?'}access_token=${encodeURIComponent(token)}`
}

async function findGiteeRelease(tag, token) {
  const response = await fetch(giteeUrl(`/releases/tags/${encodeURIComponent(tag)}`, token), {
    headers: { Accept: 'application/json', 'User-Agent': 'HundunServerAndroidRelease' },
    signal: AbortSignal.timeout(12_000),
  })
  if (response.status === 404) return null
  if (!response.ok) {
    throw new Error(`Gitee 查询 Release 失败：HTTP ${response.status}`)
  }
  return response.json()
}

async function publishGitee(artifacts, options) {
  const token = options['dry-run']
    ? (process.env.GITEE_TOKEN || process.env.GITEE_ACCESS_TOKEN || '').trim() || 'dry-run'
    : resolveGiteeToken()
  const tag = `v${artifacts.version.name}`
  let release
  if (options['dry-run']) {
    try {
      release = await findGiteeRelease(tag, token)
    } catch {
      release = null
    }
  } else {
    release = await findGiteeRelease(tag, token)
  }
  const existingNames = new Set((release?.assets || []).map((asset) => asset?.name).filter(Boolean))
  const candidates = [
    { name: artifacts.apkName, path: artifacts.apkPath },
    { name: MANIFEST_NAME, path: artifacts.manifestPath },
  ]
  if (release) {
    const missing = candidates.filter((item) => !existingNames.has(item.name))
    if (missing.length === 0) {
      console.log(`Gitee Release 已存在且附件齐全：${tag}`)
      return
    }
    if (!options.resume) {
      fail(`Gitee Release ${tag} 已存在但缺少附件，确认后加 --resume 补传`)
    }
  } else {
    if (options['dry-run']) {
      console.log(`[dry-run] 创建 Gitee Release ${tag} 并上传 ${candidates.map((item) => item.name).join('、')}`)
      return
    }
    const body = artifacts.manifest.notes || `版本 ${artifacts.version.name}`
    const response = await fetch(giteeUrl('/releases', token), {
      method: 'POST',
      headers: {
        Accept: 'application/json',
        'Content-Type': 'application/json',
        'User-Agent': 'HundunServerAndroidRelease',
      },
      body: JSON.stringify({
        tag_name: tag,
        name: `${artifacts.version.name}`,
        body,
        prerelease: false,
        target_commitish: 'master',
      }),
      signal: AbortSignal.timeout(20_000),
    })
    if (!response.ok && response.status !== 201) {
      const text = (await response.text()).slice(0, 300)
      fail(`Gitee 创建 Release 失败：HTTP ${response.status} ${text}`)
    }
    release = await response.json()
    console.log(`Gitee Release 已创建：${tag}`)
  }
  if (options['dry-run']) {
    console.log(`[dry-run] 上传 Gitee 附件 ${candidates.map((item) => item.name).join('、')}`)
    return
  }
  const releaseId = release.id
  if (!releaseId) fail('Gitee Release 响应缺少 id')
  const uploaded = new Set(existingNames)
  for (const item of candidates) {
    if (uploaded.has(item.name)) continue
    const form = new FormData()
    form.append(
      'file',
      new Blob([fs.readFileSync(item.path)], { type: 'application/octet-stream' }),
      item.name,
    )
    const response = await fetch(giteeUrl(`/releases/${releaseId}/attach_files`, token), {
      method: 'POST',
      body: form,
      headers: { Accept: 'application/json', 'User-Agent': 'HundunServerAndroidRelease' },
      signal: AbortSignal.timeout(180_000),
    })
    if (!response.ok && response.status !== 201) {
      const text = (await response.text()).slice(0, 300)
      fail(`Gitee 上传 ${item.name} 失败：HTTP ${response.status} ${text}`)
    }
    uploaded.add(item.name)
    console.log(`Gitee 已上传：${item.name}`)
  }
}

function findGithubRelease(tag) {
  const result = run('gh', ['api', `repos/${REPOSITORY}/releases/tags/${tag}`])
  if (result.status === 0) return JSON.parse(result.stdout)
  if (/HTTP 404|Not Found/i.test(`${result.stderr}\n${result.stdout}`)) return null
  fail(`GitHub 查询 Release 失败：${result.stderr.trim() || result.stdout.trim()}`)
}

function publishGithub(artifacts, options) {
  const tag = `v${artifacts.version.name}`
  const release = findGithubRelease(tag)
  const candidates = [
    { name: artifacts.apkName, path: artifacts.apkPath },
    { name: MANIFEST_NAME, path: artifacts.manifestPath },
  ]
  if (release) {
    const existing = new Map((release.assets || []).map((asset) => [asset.name, asset]))
    const missing = candidates.filter((item) => !existing.has(item.name))
    if (missing.length === 0) {
      console.log(`GitHub Release 已存在且附件齐全：${tag}`)
      return
    }
    if (!options.resume) {
      fail(`GitHub Release ${tag} 已存在但缺少附件，确认后加 --resume 补传`)
    }
    if (options['dry-run']) {
      console.log(`[dry-run] 补传 GitHub 附件 ${missing.map((item) => item.name).join('、')}`)
      return
    }
    const result = run(
      'gh',
      ['release', 'upload', tag, ...missing.map((item) => item.path), '--repo', REPOSITORY],
      { timeout: 180_000 },
    )
    if (result.status !== 0) fail(`GitHub 补传附件失败：${result.stderr.trim()}`)
    console.log(`GitHub 已补传：${missing.map((item) => item.name).join('、')}`)
    return
  }
  if (options['dry-run']) {
    console.log(`[dry-run] 创建 GitHub Release ${tag} 并上传 ${candidates.map((item) => item.name).join('、')}`)
    return
  }
  const head = run('git', ['rev-parse', 'HEAD'])
  if (head.status !== 0) fail('无法读取当前 Git 提交')
  const body = artifacts.manifest.notes || `版本 ${artifacts.version.name}`
  const result = run(
    'gh',
    [
      'release',
      'create',
      tag,
      ...candidates.map((item) => item.path),
      '--repo',
      REPOSITORY,
      '--target',
      head.stdout.trim(),
      '--title',
      artifacts.version.name,
      '--notes',
      body,
    ],
    { timeout: 180_000 },
  )
  if (result.status !== 0) fail(`GitHub 创建 Release 失败：${result.stderr.trim()}`)
  console.log(`GitHub Release 已创建：${result.stdout.trim()}`)
}

async function verifyPublished(provider, tag, artifacts, manifestBytes) {
  const url =
    provider === 'github'
      ? `https://api.github.com/repos/${REPOSITORY}/releases/tags/${encodeURIComponent(tag)}`
      : `https://gitee.com/api/v5/repos/${REPOSITORY}/releases/tags/${encodeURIComponent(tag)}`
  const release = await fetchJson(url, { timeoutMs: 15_000 })
  const assets = Array.isArray(release.assets) ? release.assets : []
  const manifestAsset = assets.find((asset) => asset?.name === MANIFEST_NAME)
  if (!manifestAsset?.browser_download_url) {
    fail(`${provider} Release 缺少 ${MANIFEST_NAME}`)
  }
  if (!assets.some((asset) => asset?.name === artifacts.apkName)) {
    fail(`${provider} Release 缺少 ${artifacts.apkName}`)
  }
  const response = await fetch(manifestAsset.browser_download_url, {
    signal: AbortSignal.timeout(30_000),
    headers: { 'User-Agent': 'HundunServerAndroidRelease' },
  })
  if (!response.ok) fail(`${provider} 清单下载失败：HTTP ${response.status}`)
  const remote = Buffer.from(await response.arrayBuffer())
  if (!remote.equals(manifestBytes)) {
    fail(`${provider} 远端 ${MANIFEST_NAME} 与本地不一致`)
  }
}

async function commandPublish(options) {
  if (!options['dry-run']) ensureCleanTree(options)
  const artifacts = readReleaseArtifacts()
  const provider = options.provider || 'all'
  if (!['all', 'github', 'gitee'].includes(provider)) {
    fail('--provider 仅支持 all、github、gitee')
  }
  const tag = `v${artifacts.version.name}`
  console.log(`准备发布：${tag}（${artifacts.manifest.sizeBytes} 字节）`)
  if (options['dry-run']) {
    console.log('[dry-run] 不创建 Release、不上传附件。')
  }
  if (provider === 'all' || provider === 'github') {
    publishGithub(artifacts, options)
  }
  if (provider === 'all' || provider === 'gitee') {
    await publishGitee(artifacts, options)
  }
  if (options['dry-run']) return
  const manifestBytes = fs.readFileSync(artifacts.manifestPath)
  if (provider === 'all' || provider === 'github') {
    await verifyPublished('github', tag, artifacts, manifestBytes)
    console.log(`已核验 GitHub Release 下载清单：${tag}`)
  }
  if (provider === 'all' || provider === 'gitee') {
    await verifyPublished('gitee', tag, artifacts, manifestBytes)
    console.log(`已核验 Gitee Release 下载清单：${tag}`)
  }
}

function printHelp() {
  console.log(`用法：node scripts/android-release.mjs <命令> [选项]

命令：
  next-version [--date=YYYY-MM-DD] [--write] [--offline]
      按 YYYY.季度.序号 计算下一个版本；--write 写回 android/version.properties。
  prepare [--apk <path>] [--notes-file <path> | --notes <text>] [--min-supported <版本名或构建号>]
      校验正式签名 APK、生成 hundun-server-<版本>.apk、hundun-update.json 与 SHA256SUMS。
  publish [--dry-run] [--provider=all|github|gitee] [--resume] [--allow-dirty]
      把构建目录中的 APK 和更新清单发布到 GitHub 与 Gitee Release，并核验公开下载清单。

Gitee 凭据：环境变量 GITEE_TOKEN，或本机 git credential（gitee.com）。
GitHub 凭据：已登录的 gh CLI。`)
}

const parsed = parseArgs(process.argv.slice(2))
if (parsed.options.help || !parsed.command) {
  printHelp()
  process.exit(parsed.command ? 0 : 1)
}

try {
  switch (parsed.command) {
    case 'next-version':
      await commandNextVersion(parsed.options)
      break
    case 'prepare':
      commandPrepare(parsed.options)
      break
    case 'publish':
      await commandPublish(parsed.options)
      break
    default:
      fail(`未知命令：${parsed.command}`)
  }
} catch (error) {
  fail(error instanceof Error ? error.message : String(error))
}
