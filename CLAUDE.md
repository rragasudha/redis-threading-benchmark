# redis-threading-benchmark — Claude Code Context

## What we are building

A minimal Spring Boot project that benchmarks Redis behavior with **I/O threading disabled (default)** vs **I/O threading enabled (Redis 6+)** under concurrent load. No UI. No dashboard. Results are raw output from Apache Bench + `redis-cli INFO stats` snapshots saved to the `results/` folder.

The goal is to learn and demonstrate: Redis's single-threaded command processing is intentional, but I/O (socket read/write) can be parallelized since Redis 6. We want to measure whether that matters in a real Spring Boot workload.

---

## Local setup requirements

- Java 17+
- Maven
- Docker + Docker Compose
- Apache Bench (`ab`) — install via `brew install httpd` on Mac or `apt install apache2-utils` on Linux
- `redis-cli` — comes with Docker or install separately

---

## Project structure to generate

```
redis-threading-benchmark/
├── docker/
│   ├── redis-single.conf        # I/O threading disabled (default Redis behavior)
│   └── redis-multi.conf         # io-threads 4, io-threads-do-reads yes
├── docker-compose.yml           # two Redis instances: single on 6379, multi on 6380
├── src/
│   └── main/
│       ├── java/com/rragasudha/redisthreading/
│       │   ├── config/
│       │   │   └── RedisConfig.java         # two named LettuceConnectionFactory beans
│       │   ├── controller/
│       │   │   └── CacheController.java     # GET /cache/{key}, POST /cache/{key}
│       │   │                                # query param ?mode=single or ?mode=multi
│       │   └── service/
│       │       └── CacheService.java        # routes to correct Redis instance by mode
│       └── resources/
│           └── application.yml
├── load-test/
│   └── run.sh                   # runs ab against both modes, saves output to results/
├── results/                     # gitignored; raw ab output lands here
│   └── .gitkeep
└── README.md
```

---

## Key implementation details

### docker-compose.yml
- Two Redis 7 services: `redis-single` (port 6379) and `redis-multi` (port 6380)
- Each mounts its own config file from `./docker/`
- Both use `redis:7-alpine` image

### redis-single.conf
```
# Explicit defaults — I/O threading off
io-threads 1
io-threads-do-reads no
```

### redis-multi.conf
```
# I/O threading enabled
io-threads 4
io-threads-do-reads yes
```

> **IMPORTANT for Claude Code:** `io-threads` must not exceed the number of CPU cores on the host machine. Check core count with `nproc` (Linux) or `sysctl -n hw.logicalcpu` (Mac) before setting this value. If the machine has fewer than 4 cores, set `io-threads 2` instead. Redis will log a warning and fall back silently if this is misconfigured, which will invalidate the benchmark results without any obvious error.

### RedisConfig.java
- Define two `LettuceConnectionFactory` beans: `singleThreadedFactory` (port 6379) and `multiThreadedFactory` (port 6380)
- Define two `RedisTemplate<String, String>` beans: `singleRedisTemplate` and `multiRedisTemplate`
- Use `@Primary` on the single-threaded bean to avoid Spring autoconfiguration conflicts
- Use `StringRedisSerializer` for both key and value
- **IMPORTANT:** Do NOT use Spring's Redis autoconfiguration (`spring.data.redis.*` properties) to define the connection. Both factories must be defined explicitly as `@Bean` methods in this config class with hardcoded host/port from `application.yml` via `@Value`. If autoconfiguration takes over for either bean, both endpoints will hit the same Redis instance and the benchmark is invalid.

### CacheController.java
- `POST /cache/{key}?mode=single|multi` — writes value (request body) to the appropriate Redis
- `GET /cache/{key}?mode=single|multi` — reads from the appropriate Redis
- Returns plain text responses (no JSON wrapper needed)

### CacheService.java
- Accepts `mode` string, routes to `singleRedisTemplate` or `multiRedisTemplate`
- Simple `opsForValue().get()` and `opsForValue().set()`

### application.yml
```yaml
spring:
  application:
    name: redis-threading-benchmark

redis:
  single:
    host: localhost
    port: 6379
  multi:
    host: localhost
    port: 6380

server:
  port: 8080
```

---

## load-test/run.sh

The script should:
1. Pre-warm both Redis instances with 100 keys (use curl in a loop)
2. Run `ab` read benchmark against single-threaded Redis:
   - `ab -n 10000 -c 50 "http://localhost:8080/cache/key1?mode=single"`
   - Save output to `results/single-read.txt`
3. Run `ab` read benchmark against multi-threaded Redis:
   - `ab -n 10000 -c 50 "http://localhost:8080/cache/key1?mode=multi"`
   - Save output to `results/multi-read.txt`
4. Capture `redis-cli -p 6379 INFO stats` → `results/single-info.txt`
5. Capture `redis-cli -p 6380 INFO stats` → `results/multi-info.txt`
6. Print a summary table to stdout:
   - Requests/sec (from ab output line "Requests per second")
   - p99 latency (from ab output line "99%")
   - Time per request (mean)

Key `ab` flags to use:
- `-n 10000` — total requests
- `-c 50` — concurrent connections (this is where I/O threading shows impact)
- `-k` — keep-alive (realistic)
- For POST benchmark: `-p payload.txt -T text/plain`

---

## What we are testing and why

### The core question
Redis processes commands on a **single thread** — always has, always will (by design). This eliminates lock contention and makes behavior predictable. But in Redis 6+, the **reading from socket and writing responses** can happen on multiple I/O threads, freeing the command thread to process more commands.

### What shows the difference
- **High concurrency** (`-c 50` and above) — more simultaneous connections = more I/O work
- **Read-heavy workload** — reads benefit most from `io-threads-do-reads yes`
- **Throughput (RPS)** — primary metric
- **p99 latency** — secondary metric; should drop under load with threading enabled

### What won't show a difference
- Low concurrency (`-c 1` or `-c 5`) — I/O thread overhead isn't worth it
- Very small payloads at low RPS — network isn't the bottleneck

### Redis INFO fields to highlight in the article
From `redis-cli INFO stats`:
- `instantaneous_ops_per_sec` — live ops/sec
- `total_commands_processed` — cumulative
- `used_cpu_sys` — system CPU (will be higher with threading, expected)
- `used_cpu_user` — user CPU

---

## What NOT to build

- No dashboard, no Chart.js, no SSE
- No Memcached
- No Spring Cache abstraction (`@Cacheable`) — use `RedisTemplate` directly so behavior is explicit
- No metrics endpoint (Actuator/Micrometer) — `redis-cli INFO` is sufficient
- No write-heavy benchmark for now — reads are the interesting case for I/O threading

---

## Maven dependencies needed

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
```

> **IMPORTANT for Claude Code:** Do NOT add Jedis as a dependency or switch the client to Jedis for any reason. Lettuce is the default client in `spring-boot-starter-data-redis` and must stay as-is. Jedis uses blocking I/O per thread and will NOT reflect the Redis I/O threading difference — the benchmark will show no meaningful delta. The entire point of this project depends on Lettuce's async, non-blocking I/O model.

Spring Boot version: 3.x, Java 17.

---

## README.md should include

1. One-liner explaining what this benchmarks and why
2. How to run: `docker-compose up -d` → `mvn spring-boot:run` → `./load-test/run.sh`
3. Results table (fill in after running — placeholder columns: Mode | RPS | p99 ms | CPU sys)
4. Key takeaway: when to enable `io-threads` in production (high concurrency, large payloads, CPU-bound Redis)

---

## Notes for Claude Code

- Keep all Java files minimal — no Lombok needed, plain Java is fine
- The `run.sh` should be executable (`chmod +x`) and have a shebang
- `results/` directory should exist with a `.gitkeep` so it's tracked in git but output files are gitignored
- Add `results/*.txt` to `.gitignore`
- The interesting code is `RedisConfig.java` (two beans) and `run.sh` (the actual test) — make those clean and well-commented
