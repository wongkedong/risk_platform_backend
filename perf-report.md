# Phase 4A Performance Benchmark Report

- Generated at: 2026-12-30T14:40:21.8979298
- Base URL: `http://localhost:8080`
- Scenario A concurrency: 20 threads, 5s
- P95 target: < 200 ms, error rate target: 0%
- Scenario B max allowed P95 degradation: 50.0%

## Scenario A - High-frequency dashboard throughput and P95

Result: **PASS**

| Metric | Value |
| :--- | ---: |
| Total requests | 5969 |
| Errors | 0 |
| Error rate (%) | 0.00 |
| QPS | 1186.29 |
| P50 (ms) | 3.23 |
| P95 (ms) | 63.69 |
| P99 (ms) | 96.48 |
| Duration (ms) | 5031 |

| Endpoint | Requests | Errors | QPS | P50 (ms) | P95 (ms) | P99 (ms) |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: |
| monitoring-overview | 1985 | 0 | 394.50 | 2.70 | 4.30 | 5.62 |
| performance-rank-narrow | 1989 | 0 | 395.30 | 2.74 | 4.40 | 6.08 |
| semantic-view-query | 1995 | 0 | 396.49 | 40.40 | 85.64 | 117.49 |

## Scenario B - Resource bulkhead isolation

Background compute-heavy workload: concurrent `local-deterministic` stress-test task submissions while foreground query-fast/dashboard requests run.

Result: **PASS**

### Foreground baseline (no background load)

| Metric | Value |
| :--- | ---: |
| Total requests | 11604 |
| Errors | 0 |
| Error rate (%) | 0.00 |
| QPS | 5794.56 |
| P50 (ms) | 3.28 |
| P95 (ms) | 4.84 |
| P99 (ms) | 7.84 |
| Duration (ms) | 2002 |

| Endpoint | Requests | Errors | QPS | P50 (ms) | P95 (ms) | P99 (ms) |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: |
| monitoring-overview | 5803 | 0 | 2897.78 | 3.24 | 4.81 | 7.65 |
| performance-rank-narrow | 5801 | 0 | 2896.78 | 3.32 | 4.87 | 8.07 |

### Foreground under background recomputation

| Metric | Value |
| :--- | ---: |
| Total requests | 26898 |
| Errors | 0 |
| Error rate (%) | 0.00 |
| QPS | 5377.95 |
| P50 (ms) | 3.47 |
| P95 (ms) | 5.85 |
| P99 (ms) | 8.10 |
| Duration (ms) | 5001 |

| Endpoint | Requests | Errors | QPS | P50 (ms) | P95 (ms) | P99 (ms) |
| :--- | ---: | ---: | ---: | ---: | ---: | ---: |
| monitoring-overview | 13448 | 0 | 2688.78 | 3.44 | 5.79 | 7.73 |
| performance-rank-narrow | 13450 | 0 | 2689.18 | 3.51 | 5.95 | 8.32 |

### Isolation comparison

| Metric | Baseline | Under background load |
| :--- | ---: | ---: |
| P50 (ms) | 3.28 | 3.47 |
| P95 (ms) | 4.84 | 5.85 |
| P99 (ms) | 7.84 | 8.10 |
| Error rate (%) | 0.00 | 0.00 |
| Foreground P95 degradation (%) | — | 20.83 |

### Background stress-test submission

| Submitted | Accepted | Bulkhead rejected | Other errors |
| ---: | ---: | ---: | ---: |
| 174 | 173 | 0 | 0 |

## Notes

Scenario A endpoints: monitoring overview narrow table, performance rank narrow table, declarative semantic view. Scenario B foreground endpoints: interactive dashboard monitoring overview and performance rank queries while local-deterministic stress-test tasks are submitted continuously in the background.
