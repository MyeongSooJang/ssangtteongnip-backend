# 쌍떡잎 (ssangtteongnip)

취업 활동(서류 제출 ~ 면접)을 한곳에 기록하고 관리하는 서비스의 **백엔드**입니다.
어느 회사에 언제 지원했고, 지금 어떤 단계이며, 면접에서 무엇을 물어봤는지를 잊지 않고 남기는 것이 목적입니다.

- 프론트엔드: [ssangtteongnip-frontend](https://github.com/MyeongSooJang/ssangtteongnip-frontend) (React + TypeScript, Vercel 배포)
- API 문서: 서버를 띄운 뒤 `/swagger-ui.html`
- 개인정보처리방침: [PRIVACY.md](PRIVACY.md)

## 주요 기능

| 기능 | 설명 |
|---|---|
| 지원 현황 | 서류 제출 → 면접 → 합격/불합격 상태를 관리합니다. 허용되지 않는 상태 전이는 도메인이 거절합니다. |
| 일정 · 면접 | 지원 건별 일정과 면접(질문 기록 포함)을 등록합니다. 면접 일정을 등록하면 면접 단계로 넘어갑니다. |
| 회사 후기 | 지원한 회사의 전형 후기와 평점, 면접 질문을 남깁니다. |
| 회사 이름 자동완성 | OpenDART 기업 목록을 `company_catalog`에 적재해 검색합니다. |
| 프로필 · 파일 | 프로필과 이력서·포트폴리오·자격증 파일을 관리합니다. 파일은 S3에 저장하고 presigned URL로 내려줍니다. |
| 계획 | 취업 준비 계획과 달성 증빙, 미달 사유를 기록합니다. |
| 학습 기록 | 날짜별 학습 내용과 이미지를 기록합니다. |
| 게시판 | 닉네임으로 글과 이미지를 올리는 게시판입니다. |
| 회원가입 · 로그인 | 이메일 인증 코드로 가입하고 JWT로 인증합니다. |

## 기술 스택

- **언어·프레임워크**: Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, QueryDSL
- **저장소**: PostgreSQL, Redis(이메일 인증 코드), AWS S3(파일·이미지)
- **외부 연동**: Gmail API(인증 메일), OpenDART(기업 목록)
- **테스트·품질**: JUnit 5, ArchUnit, JaCoCo, PIT(뮤테이션 테스트)
- **배포**: Docker, GitHub Actions, AWS(ECR, EC2), Caddy

## 시작하기

### 사전 요구사항

- JDK 21
- PostgreSQL (기본 DB 이름 `ssangtteongnip`)
- Redis: `docker run -d -p 6379:6379 redis:7`
- 이메일 인증용 Gmail API 자격 증명과 파일 저장용 S3 버킷

### 환경변수

| 이름 | 필수 | 기본값 | 설명 |
|---|---|---|---|
| `PGHOST` `PGPORT` `PGDATABASE` | | `localhost` `5432` `ssangtteongnip` | PostgreSQL 접속 정보 |
| `PGUSER` `PGPASSWORD` | | `postgres` `postgres` | PostgreSQL 계정 |
| `REDIS_URL` | | `redis://localhost:6379` | 이메일 인증 코드 저장소 |
| `JWT_SECRET` | ✅ | | JWT 서명 키 |
| `JWT_EXPIRATION_MINUTES` | | `1440` | 토큰 만료 시간(분) |
| `MAIL_FROM` | ✅ | | 발신 주소. Refresh Token을 발급한 Gmail 주소 |
| `GMAIL_CLIENT_ID` `GMAIL_CLIENT_SECRET` `GMAIL_REFRESH_TOKEN` | ✅ | | Gmail API 자격 증명 (`gmail.send` 범위) |
| `S3_BUCKET` | ✅ | | 파일·이미지 버킷 |
| `AWS_REGION` | | `ap-northeast-2` | S3 리전. 자격 증명은 AWS SDK 기본 체인을 따릅니다 |
| `S3_PRESIGN_TTL` | | `5m` | 다운로드 URL 유효 시간 |
| `DART_API_KEY` | | 없음 | OpenDART 키. 없으면 기업 목록만 받지 않고 기동은 정상입니다 |

`✅`가 붙은 항목은 기본값이 없어서 설정하지 않으면 기동에 실패합니다.

### 실행

```bash
./gradlew bootRun
```

### 테스트

```bash
./gradlew test jacocoTestReport          # 테스트 + 커버리지 (build/reports/jacoco/test/html/index.html)
./gradlew jacocoTestCoverageVerification # 라인 커버리지 70% 유지선 확인
./gradlew pitest                         # 도메인 패키지 뮤테이션 테스트 (build/reports/pitest/index.html)
```

## 아키텍처

`com.ssangtteongnip` 아래를 계층형 + DDD 풍으로 나눕니다.

```
web  →  application  →  domain  ←  infrastructure
```

| 패키지 | 역할 |
|---|---|
| `web/<기능>` | REST 컨트롤러(`/api/**`) |
| `application/service` | 트랜잭션 서비스. 도메인 로직을 호출만 하고 요청·응답 DTO를 다룹니다 |
| `domain/<aggregate>` | 엔티티, enum, Repository 인터페이스. 비즈니스 규칙의 원본입니다 |
| `infrastructure` | JPA·Redis·S3·Gmail 구현체 |
| `global` | 설정, `BusinessException` + `ErrorCode` 오류 처리 |

이 의존 방향은 `ArchitectureTest`(ArchUnit)가 검사하며, 어기면 `./gradlew test`가 실패합니다.
테이블 구성은 [docs/ERD.md](docs/ERD.md)에서 볼 수 있습니다.

## 설계 결정

- **도메인이 규칙을 가집니다.** 서비스에서 값을 꺼내 판단하지 않고 엔티티·enum에 맡깁니다. 예를 들어 지원 상태 전이는 `JobApplicationStatus.canChangeStatus`가 검증합니다.
- **JPA 엔티티를 도메인 모델로 씁니다.** 엔티티와 도메인 모델을 나누면 엔티티 수만큼 매핑 클래스가 늘고 Dirty Checking·지연 로딩의 이점을 잃습니다. 도메인은 `jakarta.persistence`까지만 쓰고 Spring에는 의존하지 않습니다.
- **한도·중복 방지는 확인한 뒤 처리하지 않습니다.** 시도 횟수나 쿨다운은 "읽고 판단 후 갱신"이 아니라 Redis `INCR`·`setIfAbsent` 같은 원자 연산을 먼저 실행하고 그 결과로 판단합니다. 동시 요청이 모두 같은 상태를 읽는 문제를 피하기 위해서입니다.
- **인증 메일은 SMTP가 아니라 Gmail API(HTTPS)로 보냅니다.** 초기 배포 환경이 SMTP 포트(25/465/587)를 막았기 때문입니다.
- **목록 조회는 QueryDSL 동적 쿼리로 통합했습니다.** 지원·일정 목록의 필터 조합마다 파생 쿼리를 늘리지 않기 위해서입니다.
- **마이그레이션 도구 없이 `ddl-auto: update`를 씁니다.** 컬럼 추가만 반영되므로 컬럼 삭제나 변경이 필요하면 운영 DB에 직접 DDL을 실행합니다.

## 배포

- `main`에 머지하면 GitHub Actions(`deploy.yml`)가 테스트 → arm64 이미지 빌드 → ECR 푸시 → EC2 배포 순으로 진행합니다. 인증은 장기 키 없이 GitHub OIDC를 씁니다.
- EC2 단일 서버에서 `deploy/docker-compose.prod.yml`로 앱을 실행하고 Caddy가 HTTPS를 처리합니다.
- 서버 초기 설정은 `deploy/setup-server.sh`, 환경변수 양식은 `deploy/.env.example`입니다. 새 환경변수는 compose·`.env.example`·`setup-server.sh`에 함께 추가합니다.
- DB 백업과 복구는 `deploy/backup.sh`, `deploy/restore.sh`를 씁니다.

## 기여

- 새 작업은 `main`에서 브랜치를 따서 진행하고 PR로 머지합니다. `main`에 직접 커밋하지 않습니다.
- 커밋 메시지는 Conventional Commits를 한국어로 씁니다. 예: `feat(order): 주문 할인 정책 추가`
- 규칙의 상세는 [CLAUDE.md](CLAUDE.md)에 있습니다.
