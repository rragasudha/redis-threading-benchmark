# redis-threading-benchmark

Benchmarks Redis I/O threading (Redis 6+ feature) vs single-threaded I/O under concurrent load using a Spring Boot app and Apache Bench — to show whether parallelizing socket read/write actually moves the needle.

## How to run

Everything runs in Docker — no local Java, Maven, `ab`, or `redis-cli` required.

```bash
# 1. Build and start all services (Redis x2 + Spring Boot app)
docker compose up -d --build

# 2. Run the benchmark (needs bash — use WSL, Git Bash, or any Linux terminal)
./load-test/run.sh
```

Raw ab output lands in `results/`. The script prints a summary table at the end.

## Results

| Mode   | RPS | p99 (ms) | CPU sys |
|--------|-----|----------|---------|
| single | —   | —        | —       |
| multi  | —   | —        | —       |

Fill in after running `./load-test/run.sh`. CPU sys comes from `results/single-info.txt` and `results/multi-info.txt` (`used_cpu_sys` field).

## Key takeaway

Enable `io-threads` in production when:
- You have **high concurrency** (50+ simultaneous connections)
- Payloads are larger (more bytes to read/write per request)
- Redis is becoming CPU-bound on I/O, not on command processing

Low-concurrency or low-RPS workloads will see little to no difference — the I/O thread overhead outweighs the benefit at small scale.
