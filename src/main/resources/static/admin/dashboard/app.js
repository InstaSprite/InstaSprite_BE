/**
 * InstaSprite Admin Dashboard — Vanilla JS Application
 * Auto-refreshes every 5s, renders canvas charts, protected by HTTP Basic Auth.
 */

// ── API Helper ──────────────────────────────────────────────────
const API_BASE = '/api/v1/admin/dashboard';

async function apiFetch(endpoint) {
  const res = await fetch(API_BASE + endpoint, {
    credentials: 'same-origin',
    headers: { 'Accept': 'application/json' }
  });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  const json = await res.json();
  return json.data;
}

// ── Utilities ───────────────────────────────────────────────────
function formatUptime(seconds) {
  const d = Math.floor(seconds / 86400);
  const h = Math.floor((seconds % 86400) / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = Math.floor(seconds % 60);
  const parts = [];
  if (d > 0) parts.push(d + 'd');
  if (h > 0) parts.push(h + 'h');
  if (m > 0) parts.push(m + 'm');
  parts.push(s + 's');
  return parts.join(' ');
}

function formatRelativeTime(timestamp) {
  const diff = Math.floor((Date.now() - timestamp) / 1000);
  if (diff < 5) return 'just now';
  if (diff < 60) return diff + 's ago';
  if (diff < 3600) return Math.floor(diff / 60) + 'm ago';
  if (diff < 86400) return Math.floor(diff / 3600) + 'h ago';
  return Math.floor(diff / 86400) + 'd ago';
}

function formatTime(timestamp) {
  const d = new Date(timestamp);
  return d.toLocaleTimeString('en-US', { hour12: false });
}

function formatNumber(n) {
  if (n == null) return '—';
  return Number(n).toLocaleString('en-US');
}

function getMethodClass(method) {
  return (method || '').toLowerCase();
}

function getStatusPillClass(status) {
  if (status >= 500) return 's5xx';
  if (status >= 400) return 's4xx';
  if (status >= 300) return 's3xx';
  return 's2xx';
}

// ── Dashboard App ───────────────────────────────────────────────
class DashboardApp {
  constructor() {
    this.pollingInterval = null;
    this.isConnected = true;

    // DOM refs
    this.connectionDot = document.getElementById('connectionDot');
    this.lastUpdated = document.getElementById('lastUpdated');
    this.autoRefreshToggle = document.getElementById('autoRefreshToggle');

    // Charts
    this.requestsChartCanvas = document.getElementById('requestsChart');
    this.statusChartCanvas = document.getElementById('statusChart');
  }

  init() {
    // Auto-refresh toggle
    this.autoRefreshToggle.addEventListener('change', () => {
      if (this.autoRefreshToggle.checked) {
        this.startPolling();
      } else {
        this.stopPolling();
      }
    });

    this.fetchAll();
    this.startPolling();
  }

  startPolling(intervalMs = 5000) {
    this.stopPolling();
    this.pollingInterval = setInterval(() => this.fetchAll(), intervalMs);
  }

  stopPolling() {
    if (this.pollingInterval) {
      clearInterval(this.pollingInterval);
      this.pollingInterval = null;
    }
  }

  async fetchAll() {
    const results = await Promise.allSettled([
      apiFetch('/overview').then(d => this.renderOverview(d)),
      apiFetch('/requests/recent').then(d => this.renderRecentRequests(d)),
      apiFetch('/requests/timeseries').then(d => this.renderRequestsChart(d)),
      apiFetch('/endpoints').then(d => this.renderEndpoints(d)),
      apiFetch('/status-codes').then(d => this.renderStatusCodeChart(d)),
      apiFetch('/health').then(d => this.renderHealth(d)),
    ]);

    const anyFailed = results.some(r => r.status === 'rejected');
    this.setConnectionStatus(!anyFailed);
    this.lastUpdated.textContent = 'Updated ' + formatTime(Date.now());
  }

  setConnectionStatus(connected) {
    this.isConnected = connected;
    this.connectionDot.className = 'connection-dot' + (connected ? '' : ' error');
  }

  // ── Renderers ───────────────────────────────────────────────

  renderOverview(data) {
    // Status badge
    const badge = document.getElementById('statusBadge');
    const statusText = document.getElementById('statusText');
    statusText.textContent = data.serverStatus || 'UP';
    badge.className = 'status-badge ' + ((data.serverStatus || 'UP').toLowerCase());

    // Uptime
    document.getElementById('uptimeDisplay').textContent = formatUptime(data.uptimeSeconds);
    const startTime = new Date(Date.now() - data.uptimeSeconds * 1000);
    document.getElementById('startTimeDisplay').textContent =
      'Server start: ' + startTime.toLocaleString();

    // KPI cards
    document.getElementById('kpiTotalRequests').textContent = formatNumber(data.totalRequests);

    const errorEl = document.getElementById('kpiErrorRate');
    const errorRate = data.errorRatePercent || 0;
    errorEl.textContent = errorRate.toFixed(2) + '%';
    errorEl.className = 'kpi-value ' + (errorRate < 1 ? 'success' : errorRate < 5 ? 'warning' : 'danger');

    document.getElementById('kpiAvgLatency').textContent =
      (data.avgLatencyMs || 0).toFixed(1) + 'ms';

    // JVM
    if (data.jvm) {
      const jvm = data.jvm;
      document.getElementById('jvmDetail').textContent =
        `${jvm.heapUsedMb}MB / ${jvm.heapMaxMb}MB (${jvm.heapUsagePercent.toFixed(1)}%) • ${jvm.threadCount} threads`;

      const bar = document.getElementById('heapBar');
      bar.style.width = jvm.heapUsagePercent + '%';
      bar.className = 'progress-fill' +
        (jvm.heapUsagePercent > 90 ? ' danger' : jvm.heapUsagePercent > 70 ? ' warning' : '');
    }
  }

  renderHealth(data) {
    const dbDot = document.getElementById('dbDot');
    const dbDetail = document.getElementById('dbDetail');
    dbDot.className = 'infra-dot ' + (data.databaseUp ? 'up' : 'down');
    dbDetail.textContent = data.databaseUp
      ? `Connected (${data.dbResponseMs}ms)`
      : 'Disconnected';

    const redisDot = document.getElementById('redisDot');
    const redisDetail = document.getElementById('redisDetail');
    redisDot.className = 'infra-dot ' + (data.redisUp ? 'up' : 'down');
    redisDetail.textContent = data.redisUp
      ? `Connected (${data.redisResponseMs}ms)`
      : (data.redisResponseMs < 0 ? 'Not configured' : 'Disconnected');
  }

  renderEndpoints(data) {
    const tbody = document.getElementById('endpointsBody');
    if (!data || data.length === 0) {
      tbody.innerHTML = '<tr><td colspan="5" class="empty-state">No endpoint data yet</td></tr>';
      return;
    }
    tbody.innerHTML = data.map(ep => {
      const parts = ep.endpoint.split(' ');
      const method = parts[0] || '';
      const path = parts.slice(1).join(' ') || ep.endpoint;
      return `<tr>
        <td><span class="method-badge ${getMethodClass(method)}">${method}</span> ${path}</td>
        <td>${formatNumber(ep.callCount)}</td>
        <td>${ep.avgLatencyMs.toFixed(1)}</td>
        <td>${ep.p95LatencyMs}</td>
        <td>${ep.maxLatencyMs}</td>
      </tr>`;
    }).join('');
  }


  renderRecentRequests(data) {
    const tbody = document.getElementById('requestLogBody');
    if (!data || data.length === 0) {
      tbody.innerHTML = '<tr><td colspan="6" class="empty-state">No requests yet</td></tr>';
      return;
    }
    tbody.innerHTML = data.slice(0, 50).map(r => `<tr>
      <td>${formatTime(r.timestamp)}</td>
      <td><span class="method-badge ${getMethodClass(r.method)}">${r.method}</span></td>
      <td style="max-width:300px;overflow:hidden;text-overflow:ellipsis" title="${r.uri}">${r.uri}</td>
      <td><span class="status-pill ${getStatusPillClass(r.status)}">${r.status}</span></td>
      <td>${r.durationMs}ms</td>
      <td>${r.memberId || 'anon'}</td>
    </tr>`).join('');
  }

  // ── Canvas: Line Chart (Requests/min) ───────────────────────

  renderRequestsChart(data) {
    if (!data || data.length === 0) return;

    const canvas = this.requestsChartCanvas;
    const ctx = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    const rect = canvas.getBoundingClientRect();
    canvas.width = rect.width * dpr;
    canvas.height = rect.height * dpr;
    ctx.scale(dpr, dpr);

    const W = rect.width;
    const H = rect.height;
    const pad = { top: 20, right: 20, bottom: 30, left: 45 };
    const chartW = W - pad.left - pad.right;
    const chartH = H - pad.top - pad.bottom;

    // Sort ascending
    const sorted = [...data].sort((a, b) => a.timestampMinute - b.timestampMinute);
    const counts = sorted.map(d => d.requestCount);
    const maxVal = Math.max(...counts, 1);

    ctx.clearRect(0, 0, W, H);

    // Grid lines
    ctx.strokeStyle = 'rgba(186,194,222,0.1)';
    ctx.lineWidth = 1;
    const gridLines = 5;
    for (let i = 0; i <= gridLines; i++) {
      const y = pad.top + (chartH / gridLines) * i;
      ctx.beginPath();
      ctx.moveTo(pad.left, y);
      ctx.lineTo(W - pad.right, y);
      ctx.stroke();

      // Y-axis labels
      const val = Math.round(maxVal - (maxVal / gridLines) * i);
      ctx.fillStyle = '#bac2de';
      ctx.font = '10px Roboto, sans-serif';
      ctx.textAlign = 'right';
      ctx.fillText(val, pad.left - 8, y + 3);
    }

    if (sorted.length < 2) return;

    // Build points
    const points = sorted.map((d, i) => ({
      x: pad.left + (i / (sorted.length - 1)) * chartW,
      y: pad.top + chartH - (d.requestCount / maxVal) * chartH,
    }));

    // Gradient fill
    const gradient = ctx.createLinearGradient(0, pad.top, 0, pad.top + chartH);
    gradient.addColorStop(0, 'rgba(137,180,250,0.3)');
    gradient.addColorStop(1, 'rgba(137,180,250,0)');

    ctx.beginPath();
    ctx.moveTo(points[0].x, pad.top + chartH);
    ctx.lineTo(points[0].x, points[0].y);
    for (let i = 1; i < points.length; i++) {
      const cpx = (points[i - 1].x + points[i].x) / 2;
      ctx.bezierCurveTo(cpx, points[i - 1].y, cpx, points[i].y, points[i].x, points[i].y);
    }
    ctx.lineTo(points[points.length - 1].x, pad.top + chartH);
    ctx.closePath();
    ctx.fillStyle = gradient;
    ctx.fill();

    // Line
    ctx.beginPath();
    ctx.moveTo(points[0].x, points[0].y);
    for (let i = 1; i < points.length; i++) {
      const cpx = (points[i - 1].x + points[i].x) / 2;
      ctx.bezierCurveTo(cpx, points[i - 1].y, cpx, points[i].y, points[i].x, points[i].y);
    }
    ctx.strokeStyle = '#89b4fa';
    ctx.lineWidth = 2;
    ctx.shadowColor = 'rgba(137,180,250,0.5)';
    ctx.shadowBlur = 8;
    ctx.stroke();
    ctx.shadowBlur = 0;

    // Dots
    points.forEach(p => {
      ctx.beginPath();
      ctx.arc(p.x, p.y, 3, 0, Math.PI * 2);
      ctx.fillStyle = '#cba6f7';
      ctx.fill();
    });

    // X-axis labels (every 10th)
    ctx.fillStyle = '#bac2de';
    ctx.font = '9px Roboto, sans-serif';
    ctx.textAlign = 'center';
    const step = Math.max(1, Math.floor(sorted.length / 6));
    for (let i = 0; i < sorted.length; i += step) {
      const x = pad.left + (i / (sorted.length - 1)) * chartW;
      const time = new Date(sorted[i].timestampMinute);
      const label = time.toLocaleTimeString('en-US', { hour: '2-digit', minute: '2-digit', hour12: false });
      ctx.fillText(label, x, H - 8);
    }
  }

  // ── Canvas: Doughnut Chart (Status Codes) ───────────────────

  renderStatusCodeChart(data) {
    if (!data || Object.keys(data).length === 0) return;

    const canvas = this.statusChartCanvas;
    const ctx = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    const rect = canvas.getBoundingClientRect();
    canvas.width = rect.width * dpr;
    canvas.height = rect.height * dpr;
    ctx.scale(dpr, dpr);

    const W = rect.width;
    const H = rect.height;
    const cx = W / 2;
    const cy = H / 2;
    const radius = Math.min(W, H) / 2 - 20;
    const innerRadius = radius * 0.6;

    // Group by category
    const categories = { '2xx': 0, '3xx': 0, '4xx': 0, '5xx': 0 };
    const colors = {
      '2xx': '#a6e3a1',
      '3xx': '#89b4fa',
      '4xx': '#f9e2af',
      '5xx': '#f38ba8',
    };

    let total = 0;
    for (const [code, count] of Object.entries(data)) {
      const c = parseInt(code);
      if (c >= 500) categories['5xx'] += count;
      else if (c >= 400) categories['4xx'] += count;
      else if (c >= 300) categories['3xx'] += count;
      else categories['2xx'] += count;
      total += count;
    }

    ctx.clearRect(0, 0, W, H);

    if (total === 0) return;

    // Draw arcs
    let startAngle = -Math.PI / 2;
    const entries = Object.entries(categories).filter(([, v]) => v > 0);

    entries.forEach(([cat, count]) => {
      const sweep = (count / total) * Math.PI * 2;

      ctx.beginPath();
      ctx.arc(cx, cy, radius, startAngle, startAngle + sweep);
      ctx.arc(cx, cy, innerRadius, startAngle + sweep, startAngle, true);
      ctx.closePath();
      ctx.fillStyle = colors[cat];
      ctx.fill();

      startAngle += sweep;
    });

    // Center text
    ctx.fillStyle = '#cdd6f4';
    ctx.font = 'bold 20px Roboto, sans-serif';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText(formatNumber(total), cx, cy - 6);
    ctx.font = '10px Roboto, sans-serif';
    ctx.fillStyle = '#bac2de';
    ctx.fillText('total', cx, cy + 12);

    // Legend
    const legend = document.getElementById('statusLegend');
    legend.innerHTML = entries.map(([cat, count]) =>
      `<span class="legend-item">
        <span class="legend-dot" style="background:${colors[cat]}"></span>
        ${cat}: ${formatNumber(count)} (${(count / total * 100).toFixed(1)}%)
      </span>`
    ).join('');
  }
}

// ── Init ────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
  const app = new DashboardApp();
  app.init();
});
