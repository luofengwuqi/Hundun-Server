const CPU_DIMENSIONS = ['guest_nice', 'guest', 'steal', 'softirq', 'irq', 'user', 'system', 'nice', 'iowait']

function valueOf(sample, key) {
  const value = sample?.values?.[key]
  return typeof value === 'number' && Number.isFinite(value) ? value : null
}

function sumOf(sample, keys) {
  let total = 0
  for (const key of keys) {
    const value = valueOf(sample, key)
    if (value === null) return null
    total += value
  }
  return total
}

function percentOf(part, total) {
  if (part === null || total === null || total <= 0) return null
  return Math.min(100, Math.max(0, (part / total) * 100))
}

function absoluteRate(sample, key) {
  const value = valueOf(sample, key)
  return value === null ? null : Math.abs(value)
}

export function buildHostOverview(payload) {
  const charts = payload && typeof payload === 'object' ? payload : {}
  const cpuTotal = sumOf(charts.cpu, CPU_DIMENSIONS)
  const cpuPercent = cpuTotal === null ? null : Math.min(100, Math.max(0, cpuTotal))

  const ramTotal = sumOf(charts.ram, ['free', 'used', 'cached', 'buffers'])
  const ramUsed = valueOf(charts.ram, 'used')
  const availableMiB = valueOf(charts.available, 'avail')
  let usedMiB = null
  let memoryBasis = null
  if (ramTotal !== null && availableMiB !== null) {
    usedMiB = Math.min(ramTotal, Math.max(0, ramTotal - availableMiB))
    memoryBasis = 'available'
  } else if (ramUsed !== null) {
    usedMiB = ramUsed
    memoryBasis = 'netdata'
  }

  const diskAvailable = valueOf(charts.rootDisk, 'avail')
  const diskUsed = valueOf(charts.rootDisk, 'used')
  const diskReserved = valueOf(charts.rootDisk, 'reserved for root')
  const hasDisk = diskAvailable !== null && diskUsed !== null && diskReserved !== null
  const diskTotal = hasDisk ? diskAvailable + diskUsed + diskReserved : null

  const swapFree = valueOf(charts.swap, 'free')
  const swapUsed = valueOf(charts.swap, 'used')
  const swapTotal = swapFree !== null && swapUsed !== null ? swapFree + swapUsed : null

  const timestamps = Object.values(charts)
    .map((sample) => sample?.timestamp)
    .filter((timestamp) => Number.isFinite(timestamp) && timestamp > 0)

  return {
    cpu: {
      percent: cpuPercent,
      iowait: valueOf(charts.cpu, 'iowait'),
    },
    memory: {
      totalMiB: ramTotal,
      usedMiB,
      availableMiB,
      percent: percentOf(usedMiB, ramTotal),
      basis: memoryBasis,
    },
    swap: {
      usedMiB: swapUsed,
      totalMiB: swapTotal,
      percent: percentOf(swapUsed, swapTotal),
    },
    disk: {
      totalGiB: hasDisk ? diskTotal : null,
      usedGiB: diskUsed,
      availableGiB: diskAvailable,
      reservedGiB: diskReserved,
      usedPercent: hasDisk ? percentOf(diskUsed, diskTotal) : null,
      reservedPercent: hasDisk ? percentOf(diskReserved, diskTotal) : null,
    },
    diskIo: {
      readKiBps: absoluteRate(charts.diskIo, 'reads'),
      writeKiBps: absoluteRate(charts.diskIo, 'writes'),
    },
    network: {
      receivedKbps: absoluteRate(charts.network, 'received'),
      sentKbps: absoluteRate(charts.network, 'sent'),
    },
    load: {
      one: valueOf(charts.load, 'load1'),
      five: valueOf(charts.load, 'load5'),
      fifteen: valueOf(charts.load, 'load15'),
    },
    uptimeSeconds: (() => {
      const uptime = valueOf(charts.uptime, 'uptime')
      return uptime !== null && uptime >= 0 ? uptime : null
    })(),
    sampledAt: timestamps.length ? Math.max(...timestamps) : null,
  }
}

export function hasHostMetrics(overview) {
  return Boolean(
    overview &&
      (overview.cpu.percent !== null ||
        overview.memory.usedMiB !== null ||
        overview.disk.usedGiB !== null ||
        overview.diskIo.readKiBps !== null ||
        overview.network.receivedKbps !== null ||
        overview.uptimeSeconds !== null),
  )
}

export function formatPercent(value) {
  return Number.isFinite(value) ? `${value.toFixed(1)}%` : '—'
}

export function formatPercentValue(value) {
  return Number.isFinite(value) ? value.toFixed(1) : '—'
}

export function formatSizeFromMiB(value) {
  if (!Number.isFinite(value)) return '—'
  const absolute = Math.abs(value)
  if (absolute >= 1024) return `${(absolute / 1024).toFixed(2)} GiB`
  return `${absolute.toFixed(1)} MiB`
}

export function formatGiB(value) {
  return Number.isFinite(value) ? formatSizeFromMiB(value * 1024) : '—'
}

export function formatDiskRate(kibPerSecond) {
  if (!Number.isFinite(kibPerSecond)) return '—'
  const absolute = Math.abs(kibPerSecond)
  if (absolute >= 1024 * 1024) return `${(absolute / 1024 / 1024).toFixed(2)} GiB/s`
  if (absolute >= 1024) return `${(absolute / 1024).toFixed(2)} MiB/s`
  return `${absolute.toFixed(1)} KiB/s`
}

export function formatNetworkRate(kbitPerSecond) {
  if (!Number.isFinite(kbitPerSecond)) return '—'
  const absolute = Math.abs(kbitPerSecond)
  if (absolute >= 1_000_000) return `${(absolute / 1_000_000).toFixed(2)} Gbit/s`
  if (absolute >= 1000) return `${(absolute / 1000).toFixed(2)} Mbit/s`
  return `${absolute.toFixed(1)} kbit/s`
}

export function formatUptime(seconds) {
  if (!Number.isFinite(seconds) || seconds < 0) return '—'
  const total = Math.floor(seconds)
  const days = Math.floor(total / 86400)
  const hours = Math.floor((total % 86400) / 3600)
  const minutes = Math.floor((total % 3600) / 60)
  if (days > 0) return `${days} 天 ${hours} 小时`
  if (hours > 0) return `${hours} 小时 ${minutes} 分钟`
  if (minutes > 0) return `${minutes} 分钟`
  return `${total} 秒`
}

export function formatLoad(value) {
  return Number.isFinite(value) ? value.toFixed(2) : '—'
}

export function meterLevel(percent) {
  if (!Number.isFinite(percent)) return 'unknown'
  if (percent >= 90) return 'critical'
  if (percent >= 75) return 'warn'
  return 'normal'
}

export function formatBeijingTime(unixSeconds) {
  if (!Number.isFinite(unixSeconds) || unixSeconds <= 0) return '—'
  const shifted = new Date((unixSeconds + 8 * 3600) * 1000)
  const part = (value) => String(value).padStart(2, '0')
  return `${shifted.getUTCFullYear()}-${part(shifted.getUTCMonth() + 1)}-${part(shifted.getUTCDate())} ${part(shifted.getUTCHours())}:${part(shifted.getUTCMinutes())}:${part(shifted.getUTCSeconds())}`
}
