# Melody Bubble 서버 MVP

Android 앱과 분리된 Spring Boot Kotlin 서버입니다. REST 기준은 [`../docs/API_CONTRACT.md`](../docs/API_CONTRACT.md)이며, 주변 사용자에게는 원본 좌표·거리·방향을 절대 내려주지 않습니다.

## 실행

1. `cp .env.example .env` 후 `POSTGRES_PASSWORD`, `RABBITMQ_PASSWORD`, `JWT_SECRET`(32바이트 이상)을 채웁니다.
2. `docker compose up -d`로 PostGIS와 RabbitMQ를 실행합니다.
3. JDK 21에서 `./gradlew bootRun` 또는 설치된 Gradle로 `gradle bootRun`을 실행합니다.

Docker가 현재 설치되어 있지 않은 환경이라면 Docker Desktop 설치 후 위 명령을 실행하면 됩니다. 앱 서버는 `http://localhost:8080`, RabbitMQ 관리 화면은 `http://localhost:15672`입니다.

Apple Silicon에서는 공식 PostGIS 이미지가 amd64만 제공하므로 Compose가 Docker Desktop emulation으로 실행합니다. 첫 실행은 이미지 다운로드와 에뮬레이션 초기화 때문에 다소 오래 걸릴 수 있습니다.

초기 개발 계정은 `demo@melody.local` / `demo1234`입니다. 시작 후 즉시 시드되며, 운영 배포에서는 이 시더를 비활성화하고 별도 가입 흐름으로 교체해야 합니다.

## 제공 범위

### 인증 요청 제한

로그인 실패를 포함한 모든 시도를 기존 PostgreSQL의 `auth_request_rate_limits`에 기록합니다.
`V38` 마이그레이션은 실제 서버 배포 시 적용됩니다. 별도 Redis나 유료 서비스는 필요하지 않습니다.

| 요청 | IP별 제한 | 대상별 제한 |
| --- | --- | --- |
| 비밀번호 로그인 | 1분에 30회 | 이메일당 15분에 10회 |
| 회원가입 | 1시간에 10회 | 이메일당 1시간에 5회 |
| Google 로그인 | 1분에 30회 | — |
| 로그인 유지 토큰 갱신 | 1분에 120회 | 제시한 토큰당 1분에 10회 |
| 이메일 중복 확인 | 1분에 60회 | 이메일당 1분에 10회 |

최초 요청부터 계산하는 고정 시간창이며, 제한 중의 추가 요청은 대기 시간을 늘리지 않습니다.
초과 요청에는 `429`, `Retry-After`(초), `Cache-Control: no-store`를 반환합니다.
이메일은 공백·대소문자를 정규화하고, IP·이메일·토큰 원문 대신 기존 `JWT_SECRET`으로 만든 용도별 HMAC만 저장합니다.
카운터는 인증 트랜잭션과 별도로 커밋되므로 인증 실패·서버 재시작·여러 서버 인스턴스에서도 유지됩니다.
만료된 지 하루 이상인 카운터는 매시간 정리합니다. JWT 비밀키를 교체하면 새 카운터를 사용합니다.

배포 전 프록시 설정:

- 로컬 직접 연결은 `AUTH_TRUSTED_PROXY_CIDRS`를 비워 둡니다. 전달 헤더를 신뢰하지 않습니다.
- ALB 뒤에서는 ALB가 실제 연결에 사용하는 서브넷 CIDR만 쉼표로 지정합니다. 전체 인터넷 범위를 지정하지 않습니다.
- 서버 보안 그룹은 ALB에서 오는 연결만 허용해야 하며 ALB의 X-Forwarded-For 처리는 기본 `append` 모드를 사용합니다.
- 현재 IP 파서는 포트 없는 IP 주소를 사용하므로 ALB의 XFF 클라이언트 포트 보존 옵션은 꺼 둡니다.
- `server.forward-headers-strategy=none`을 유지합니다. 앱의 주소 판별기가 신뢰된 직접 프록시와 마지막 XFF 주소만 확인합니다.
- 신뢰된 프록시에서 온 요청에 XFF가 없거나 중복·유효하지 않으면 `400`으로 거절합니다. 다른 카운터로 넘어가 제한을 피할 수 없게 합니다.
- 프록시 CIDR을 설정하지 않으면 ALB 자체 주소별로 합산되어 여러 사용자가 한도에 함께 걸릴 수 있습니다.

이 방식은 [OWASP의 계정 단위 시도 제한 지침](https://cheatsheetseries.owasp.org/cheatsheets/Authentication_Cheat_Sheet.html#login-throttling)과
[AWS의 신뢰된 ALB에서 추가한 XFF 주소 처리 규칙](https://docs.aws.amazon.com/elasticloadbalancing/latest/application/x-forwarded-headers.html)을 따릅니다.

기본 서버 테스트에 더해 실제 PostgreSQL의 동시 요청·트랜잭션·만료 처리를 확인하려면,
루프백에만 연결된 임시 PostgreSQL의 전용 `auth_rate_limit_test` DB를 사용합니다.
`AUTH_RATE_LIMIT_TEST_DB_URL=jdbc:postgresql://127.0.0.1:<port>/auth_rate_limit_test`를 설정한 뒤 `../gradlew test`를 실행합니다.
이 테스트는 `postgres` 사용자와 테스트 전용 암호 `local-rate-limit-test-only`를 사용하고 해당 DB의 제한 카운터, 테스트 사용자·토큰, 접근 토큰 폐기 기록을 초기화합니다.
환경변수가 없으면 PostgreSQL 통합 테스트는 건너뛰며, 이 주소 형식 외의 DB에서는 실행하지 않습니다.

### 로그인 유지 토큰 갱신

`POST /api/v1/auth/refresh`는 유효한 토큰을 한 번만 사용 완료 처리하면서 해당 계정을 반환하는
`UPDATE ... RETURNING`을 사용합니다. 서로 다른 서버에 같은 토큰의 요청이 동시에 도착해도
요청 제한 검사를 통과한 요청 중 한 요청만 새 토큰을 발급받고, 나머지는 `401`을 받습니다.
만료·로그아웃·이미 사용된 토큰도 `401`로 거절합니다.
사용 완료 처리와 대체 토큰 저장은 같은 트랜잭션이므로 발급 중 오류가 나면 둘 다 취소되어 기존 토큰으로 재시도할 수 있습니다.
다른 기기의 독립된 토큰은 유지합니다. 새 환경변수나 DB 마이그레이션은 필요하지 않습니다.

위의 PostgreSQL 테스트 설정으로 갱신 검증도 실행됩니다. 실제 `V5` 토큰 스키마와 별도 서비스 인스턴스 둘을 사용하며,
12개 요청이 같은 토큰 행에서 동시에 대기하도록 만든 뒤 성공이 정확히 1개인지 확인합니다.
발급 실패 시 복구, 만료·로그아웃·잘못된 토큰 거절, 다음 토큰의 정상 갱신과 다른 기기의 세션 유지도 확인합니다.
이 변경은 동시 중복 발급을 막는 범위이며, 토큰 탈취를 판별하거나 관련 세션 전체를 자동 폐기하는 기능은 포함하지 않습니다.

### 서버 재시작과 여러 서버에서의 로그아웃

로그아웃한 접근 토큰은 `V39`의 `revoked_access_tokens`에 기록합니다. 계정과 JWT 식별자를 함께 해시한 값과
만료·폐기 시각만 저장하며, JWT 원문은 저장하지 않습니다. 접근 토큰 폐기와 갱신 토큰 폐기는 같은 로그아웃 트랜잭션에 참여합니다.
기록에 실패하면 로그아웃은 오류를 반환하고 DB 변경은 함께 취소됩니다.

REST 인증과 STOMP 연결·수신·송신에서 같은 DB를 조회하므로, 로그아웃 완료 후 다른 서버나 재시작한 서버에서도
해당 접근 토큰을 거절합니다. 이미 연결된 STOMP 세션에도 다음 인증 검사부터 적용합니다.
탈퇴하여 `users`에 없는 계정도 거절합니다. DB 조회 실패 시 REST는 `503`과 `Retry-After: 5`를 반환하고,
STOMP 요청과 메시지 전달은 차단합니다. 조회 실패를 정상 인증으로 처리하지 않습니다.

유효하다는 결과를 서버 메모리에 캐시하지 않으므로 인증 검사마다 DB 조회가 한 번 추가됩니다.
모든 서버는 같은 주 DB를 사용해야 합니다. 토큰 만료도 DB 시각으로 검사하며, 만료된 지 하루 이상인 폐기 기록은 매시간 정리합니다.
새 클라우드 자원이나 비밀값은 필요하지 않습니다. 실제 배포 시 모든 서버에 `V39`와 새 코드를 적용해야 하며,
이전 코드가 남아 있는 동안에는 여러 서버에서의 차단을 보장할 수 없습니다.

폐기 대상은 로그아웃 요청에 제시한 접근 토큰과 해당 갱신 토큰입니다. 독립된 다른 기기의 로그인은 유지합니다.
갱신 토큰을 생략하면 기존 동작처럼 해당 계정의 모든 갱신 토큰을 폐기하지만,
다른 기기에서 이미 발급된 접근 토큰 전체를 폐기하는 기능은 아닙니다. 이미 인증 검사를 통과한 처리 중 요청은 취소하지 않습니다.

위 PostgreSQL 테스트 설정으로 실제 REST 보안 필터, STOMP 검사, 서버 인스턴스 둘과 인스턴스 재생성을 검증합니다.
트랜잭션 취소·DB 오류·다른 기기 유지·계정 탈퇴·만료 기록 정리도 포함합니다.

### API 및 기능

- `POST /api/v1/auth/login` JWT 발급
- 인증된 `GET /api/v1/nearby/snapshot`, `GET /api/v1/nearby/popular-tracks`, `GET /api/v1/nearby/{handle}`
- `POST /api/v1/nearby/{handle}/reactions`, 재연결 복구용 `GET /api/v1/nearby/reactions`, 음악 상태 변경 실시간 push
- 채팅 메시지 저장·읽음 처리와 `/user/queue/chat` 실시간 이벤트
- 위치 기반 건물 라운지 입장·heartbeat와 하위 라운지 snapshot·카드·리액션·투표
- 참가자 전용 `/topic/sub-lounges/{id}` 실시간 이벤트와 구독 권한 검사
- OSM 기반 실제 건물 캐시와 사용자 생성 하위 라운지(`/api/v1/building-lounges/**`)
- STOMP `/ws`: `Authorization: Bearer {accessToken}` CONNECT 인증, 10초 heartbeat
- 개인 queue: `/user/queue/chat|reactions|nearby|notifications|errors|ack`
- Flyway 기반 PostGIS 스키마: 사용자, 개인정보 설정, 최신 위치 TTL, 음악 상태, 채팅, 라운지·투표
- 안정적인 `profileHandle`, 멜로디 별칭, 취향 지문과 `GET /api/v1/profiles/{profileHandle}` 공개 프로필
- 주변 세션과 무관한 프로필 팔로우

`current_locations`에는 세션당 최신 위치만 유지하며 90초 TTL 뒤 주변 조회에서 제외됩니다. 주변 조회는 15m로 제한되고 정확한 거리 대신 5m·10m·15m 구간만 반환합니다. `displayPosition`의 각도는 `nearbyHandle`에서 결정되므로 실제 방향을 표현하지 않습니다.

실시간 이벤트는 모두 아래 envelope를 사용하며, 채팅·리액션·음악 쓰기 이벤트는 DB commit 이후에만 발행합니다.

```json
{"eventId":"uuid","type":"CHAT_MESSAGE_CREATED","version":1,"timestamp":"2026-07-11T12:00:00Z","payload":{}}
```

로컬 기본값은 단일 인스턴스용 simple broker입니다. `compose.production.yaml`은 RabbitMQ STOMP plugin과 broker relay를 활성화하며, `/user` destination registry도 broker를 통해 인스턴스 간 공유합니다. 외부 relay가 없는 ECS 설정은 누락 방지를 위해 최대 task 수를 1로 제한합니다.

## VM 배포

VM에서는 `.env.production.example`을 `.env`로 복사해 빈 secret을 채운 뒤 실행합니다.

```bash
docker compose --env-file .env -f compose.production.yaml up -d --build
curl http://127.0.0.1:8080/actuator/health
```

PostgreSQL과 애플리케이션 포트는 VM의 loopback에만 바인딩됩니다. 외부 API 접속은 Cloudflare Tunnel, DB 개발자 접속은 SSH tunnel을 통해서만 허용합니다. RabbitMQ는 Docker 내부 네트워크에만 존재합니다.

운영 대시보드는 `/internal/ops`에서 확인합니다. HTTP Basic 인증을 사용하며 `.env`의 `OPS_USERNAME`, `OPS_PASSWORD`로만 접근할 수 있습니다. 사용자 비밀번호, JWT, 위치 좌표, 메시지 본문은 표시하지 않습니다.

## DBeaver로 운영 DB 구조 확인

먼저 VPN을 연결한 Mac에서 SSH tunnel을 유지합니다.

```bash
./scripts/open-db-tunnel.sh
```

DBeaver의 PostgreSQL 연결값은 다음과 같습니다.

```text
Host: localhost
Port: 15432
Database: melody_bubble
Username: melody
Password: VM의 server/.env에 있는 POSTGRES_PASSWORD
```

비밀번호는 저장소나 채팅에 복사하지 않습니다. `15432`는 Mac의 loopback 포트이고 VM에서는 PostgreSQL이 `127.0.0.1:5432`에만 열리므로 인터넷에서 DB로 직접 접근할 수 없습니다.

DBeaver 연결 후 `public` schema에서 테이블·컬럼·인덱스·외래 키를 확인하거나 ER Diagram을 열 수 있습니다. Flyway 적용 상태는 아래 쿼리로 확인합니다.

```sql
SELECT installed_rank, version, description, installed_on, success
FROM flyway_schema_history
ORDER BY installed_rank;
```

## Android Room 확인

앱을 debug로 실행한 뒤 Android Studio의 `View → Tool Windows → App Inspection → Database Inspector`에서 `melody_alias_candidates`를 확인합니다. 좌표·JWT·주변 사용자 목록은 Room에 저장하지 않습니다.
