#!/usr/bin/env bash
set -euo pipefail

RESULTS_DIR="$(dirname "$0")/../results"
APP_URL="http://localhost:8080"

mkdir -p "$RESULTS_DIR"

echo "==> Pre-warming both Redis instances with 100 keys..."
for i in $(seq 1 100); do
  curl -s -X POST "$APP_URL/cache/key$i?mode=single" \
    -H "Content-Type: text/plain" -d "value-$i" > /dev/null
  curl -s -X POST "$APP_URL/cache/key$i?mode=multi" \
    -H "Content-Type: text/plain" -d "value-$i" > /dev/null
done
echo "    Pre-warm complete."

echo ""
echo "==> Running ab benchmark: single-threaded Redis (I/O threading OFF)..."
ab -n 50000 -c 200 "$APP_URL/cache/key1?mode=single" \
  > "$RESULTS_DIR/single-read.txt" 2>&1
echo "    Results saved to results/single-read.txt"

echo ""
echo "==> Running ab benchmark: multi-threaded Redis (I/O threading ON)..."
ab -n 50000 -c 200 "$APP_URL/cache/key1?mode=multi" \
  > "$RESULTS_DIR/multi-read.txt" 2>&1
echo "    Results saved to results/multi-read.txt"

echo ""
echo "==> Capturing redis-cli INFO stats..."
docker compose exec -T redis-single redis-cli -p 6379 INFO stats > "$RESULTS_DIR/single-info.txt"
docker compose exec -T redis-multi  redis-cli -p 6380 INFO stats > "$RESULTS_DIR/multi-info.txt"
echo "    Stats saved to results/single-info.txt and results/multi-info.txt"

# --- parse ab output for summary table ---
extract_rps()  { grep "^Requests per second:" "$1" | awk '{print $4}'; }
extract_p99()  { grep "^ *99%" "$1" | awk '{print $2}'; }
extract_mean() { grep "^Time per request:" "$1" | head -1 | awk '{print $4}'; }

SINGLE_RPS=$(extract_rps  "$RESULTS_DIR/single-read.txt")
SINGLE_P99=$(extract_p99  "$RESULTS_DIR/single-read.txt")
SINGLE_MEAN=$(extract_mean "$RESULTS_DIR/single-read.txt")

MULTI_RPS=$(extract_rps   "$RESULTS_DIR/multi-read.txt")
MULTI_P99=$(extract_p99   "$RESULTS_DIR/multi-read.txt")
MULTI_MEAN=$(extract_mean  "$RESULTS_DIR/multi-read.txt")

echo ""
echo "============================================================"
echo " Redis I/O Threading Benchmark Results"
echo "============================================================"
printf "%-12s %-14s %-12s %-14s\n" "Mode" "RPS" "p99 (ms)" "Mean req (ms)"
echo "------------------------------------------------------------"
printf "%-12s %-14s %-12s %-14s\n" "single"  "${SINGLE_RPS}"  "${SINGLE_P99}"  "${SINGLE_MEAN}"
printf "%-12s %-14s %-12s %-14s\n" "multi"   "${MULTI_RPS}"   "${MULTI_P99}"   "${MULTI_MEAN}"
echo "============================================================"
