import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';
import { Counter, Rate, Trend } from 'k6/metrics';

// k6는 별도 프로그램이다. 이 파일에는 검색 요청과 부하 조건만 정의한다.
const baseUrl = __ENV.BASE_URL || 'http://127.0.0.1:18080';
const candidate = __ENV.CANDIDATE || 'B';
const vus = Number(__ENV.VUS || 1);
const warmupSeconds = Number(__ENV.WARMUP_SECONDS || 3);
const durationSeconds = Number(__ENV.DURATION_SECONDS || 10);
const output = __ENV.REPORT_DIR || '.';
if (!['A', 'B', 'C'].includes(candidate) || ![1, 5, 10, 20].includes(vus)) throw new Error('Invalid candidate or VUS');
if (warmupSeconds < 1 || warmupSeconds > 10 || durationSeconds < 5 || durationSeconds > 30) throw new Error('Invalid duration');
const keywords = ['주스', '사과 주스', '주스를', '초콜릿 과자', '녹차라떼', '초콜릿', '아메리카노', '존재하지않는상품검증'];
const baseline = JSON.parse(open('../../docs/comparison/scale-100k/before/db-responses.json'));
const path = candidate === 'C' ? 'es' : 'db';
const measuredRequests = new Counter('search_requests');
const measuredSuccesses = new Counter('search_successes');
const errorRate = new Rate('search_error_rate');
const latency = new Trend('search_duration', true);
const successLatency = new Trend('search_success_duration', true);
const lastCompletion = new Trend('search_completion_ms', true);

export const options = {
  scenarios: {
    search: { executor: 'constant-vus', vus, duration: `${warmupSeconds + durationSeconds}s`, gracefulStop: '10s' },
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(95)'],
  tags: { candidate, vus: String(vus) },
};

function url(keyword) {
  return `${baseUrl}/api/products/search/${path}?keyword=${encodeURIComponent(keyword)}&page=0&size=12`;
}

function canonical(value) {
  if (Array.isArray(value)) return value.map(canonical);
  if (value !== null && typeof value === 'object') {
    const sorted = {};
    for (const key of Object.keys(value).sort()) sorted[key] = canonical(value[key]);
    return sorted;
  }
  return value;
}

export function setup() {
  // 잘못된 대상이나 결과가 아닌지 확인한다. 이 호출은 측정 지표에서 제외한다.
  for (const keyword of keywords) {
    const response = http.get(url(keyword), { timeout: '10s', tags: { phase: 'preflight' } });
    let body;
    try { body = response.json(); } catch (_) { throw new Error('Preflight invalid JSON'); }
    if (response.status !== 200 || !Array.isArray(body.items)) throw new Error('Preflight failed');
    if (candidate !== 'C' && JSON.stringify(canonical(body)) !== JSON.stringify(canonical(baseline[keyword]))) throw new Error(`DB result changed: ${keyword}`);
  }
}

export default function () {
  const keyword = keywords[(exec.vu.idInTest - 1 + exec.vu.iterationInScenario) % keywords.length];
  const started = Date.now();
  const measureStart = exec.scenario.startTime + warmupSeconds * 1000;
  const isMeasurement = started >= measureStart;
  const response = http.get(url(keyword), {
    timeout: '10s', tags: { phase: isMeasurement ? 'measure' : 'warmup', keyword },
  });
  let validBody = false;
  try { validBody = Array.isArray(response.json().items); } catch (_) { /* 오류율로 기록 */ }
  const ok = response.status === 200 && validBody;
  check(response, { 'HTTP 200': r => r.status === 200, 'items array': () => validBody });
  if (!isMeasurement) return;
  measuredRequests.add(1);
  errorRate.add(!ok);
  // k6 표준 HTTP duration: sending + waiting + receiving. JSON 파싱은 제외된다.
  latency.add(response.timings.duration);
  if (ok) { measuredSuccesses.add(1); successLatency.add(response.timings.duration); }
  lastCompletion.add(Date.now() - measureStart);
}

export function handleSummary(data) {
  const values = name => data.metrics[name] ? data.metrics[name].values : {};
  const requests = values('search_requests').count || 0;
  const successes = values('search_successes').count || 0;
  const elapsedSeconds = Math.max(durationSeconds, (values('search_completion_ms').max || 0) / 1000);
  const result = {
    tool: 'k6', candidate, vus, warmupSeconds, durationSeconds, elapsedSeconds,
    requests, successes, errors: requests - successes,
    errorRate: values('search_error_rate').rate || 0,
    successRps: successes / elapsedSeconds,
    p50: values('search_success_duration').med ?? null,
    p95: values('search_success_duration')['p(95)'] ?? null,
    p95All: values('search_duration')['p(95)'] ?? null,
    timing: 'k6 response.timings.duration: sending + waiting + receiving',
  };
  return {
    [`${output}/summary.json`]: JSON.stringify(data, null, 2),
    [`${output}/result.json`]: JSON.stringify(result, null, 2),
    stdout: `k6 ${candidate}, VUs=${vus}, requests=${requests}, errors=${result.errors}, p95=${result.p95}, successRps=${result.successRps}\n`,
  };
}
