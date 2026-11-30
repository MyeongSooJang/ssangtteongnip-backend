# 쌍떡잎 (ssangtteongnip)

취업 활동(서류 제출 ~ 면접)을 한곳에 기록하고 관리하는 서비스의 **백엔드**입니다.

- 서비스: https://ssangtteongnip.com
- 프론트엔드 저장소: [ssangtteongnip-frontend](https://github.com/MyeongSooJang/ssangtteongnip-frontend) (React + TypeScript, Vercel)
- API 문서: 서버를 띄운 뒤 `/swagger-ui.html`
- 개인정보처리방침: [PRIVACY.md](PRIVACY.md)

## 프로젝트 개요

| 항목 | 내용 |
|---|---|
| 개발 기간 | 2026.10.26 ~ (진행 중) |
| 인원 | 1인 (기획·설계·백엔드·배포) |
| 만든 이유 | 서류 합격 여부를 관리하고, 취업 활동 전반에 도움을 받기 위해 만들었습니다. |

## 주요 기능

1. **지원 현황 관리**: 서류 제출 → 면접 → 합격/불합격 상태를 관리하고, 지원 건별 일정과 면접(질문 기록 포함)을 등록합니다. 허용되지 않는 상태 전이는 도메인이 거절합니다.
2. **회사 후기와 이름 자동완성**: 전형 후기·평점·면접 질문을 남기고, OpenDART 기업 목록으로 회사 이름을 자동완성합니다.
3. **프로필과 파일**: 프로필, 이력서·포트폴리오·자격증 파일을 관리합니다. 파일은 S3에 저장하고 presigned URL로 내려줍니다.
4. **계획과 학습 기록**: 취업 준비 계획의 달성 증빙·미달 사유와 날짜별 학습 내용·이미지를 기록합니다.
5. **게시판**: 닉네임으로 글과 이미지를 올립니다.

회원가입은 이메일 인증 코드로 하고, 로그인은 JWT로 인증합니다.

## 기술 스택

| 구분 | 기술 |
|---|---|
| 언어·프레임워크 | Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, QueryDSL |
| 데이터베이스 | PostgreSQL 18, Redis 7(이메일 인증 코드) |
| 스토리지·외부 연동 | AWS S3(파일·이미지), Gmail API(인증 메일), OpenDART(기업 목록) |
| 인프라 | AWS EC2, ECR, Docker Compose, Caddy(HTTPS 리버스 프록시) |
| 배포 | GitHub Actions CI/CD. 테스트 → 이미지 빌드 → ECR 푸시 → SSM으로 EC2 배포. AWS 인증은 GitHub OIDC |
| 테스트·품질 | JUnit 5, ArchUnit, JaCoCo, PIT(뮤테이션 테스트) |

## 아키텍처

### 시스템 구성

```mermaid
flowchart LR
    User([사용자]) --> FE[프론트엔드<br/>Vercel]
    FE -->|HTTPS /api| Caddy

    subgraph EC2["AWS EC2 (Docker Compose)"]
        Caddy[Caddy<br/>HTTPS·gzip] --> App[Spring Boot 앱]
        App --> PG[(PostgreSQL)]
        App --> Redis[(Redis)]
    end

    App --> S3[(AWS S3)]
    App --> Gmail[Gmail API]
    App --> DART[OpenDART]
```

- 앱, PostgreSQL, Redis, Caddy가 EC2 한 대에서 Docker Compose로 함께 실행됩니다.
- 파일과 이미지는 S3에 두고, 앱은 다운로드용 presigned URL만 발급합니다.
- 인증 코드는 Redis에 5분만 보관합니다.

### 배포 흐름

```mermaid
flowchart LR
    Push[main 머지] --> Test[테스트]
    Test --> Build[arm64 이미지 빌드]
    Build --> ECR[(ECR)]
    Build --> S3d[(S3<br/>deploy 파일)]
    ECR --> SSM[SSM 명령 전송]
    S3d --> SSM
    SSM --> EC2[EC2에서 pull 후 재시작]
```

### 계층 구조

`com.ssangtteongnip` 아래를 계층형 + DDD 풍으로 나눕니다. 의존 방향은 다음과 같습니다.

```
web  →  application  →  domain  ←  infrastructure
```

| 패키지 | 역할 |
|---|---|
| `web/<기능>` | REST 컨트롤러(`/api/**`) |
| `application/service` | 트랜잭션 서비스. 도메인 로직을 호출하고 요청·응답 DTO를 다룹니다 |
| `domain/<aggregate>` | 엔티티, enum, Repository 인터페이스. 비즈니스 규칙의 원본입니다 |
| `infrastructure` | JPA·Redis·S3·Gmail 구현체 |
| `global` | 설정, `BusinessException` + `ErrorCode` 오류 처리 |

이 의존 방향은 `ArchitectureTest`(ArchUnit)가 검사하며, 어기면 `./gradlew test`가 실패합니다.

### 설계 원칙

- **규칙은 도메인이 가집니다.** 서비스는 로직을 호출만 하고, 판단은 엔티티·enum이 맡습니다. 예를 들어 지원 상태 전이는 `JobApplicationStatus.canChangeStatus`가 검증합니다.
- **한도를 지키는 로직은 확인한 뒤 처리하지 않습니다.** 인증 쿨다운과 시도 횟수는 Redis `setIfAbsent`·`INCR`로 먼저 실행하고 그 결과로 판단합니다. 닉네임 중복은 DB 유니크 제약 위반을 잡아 409로 응답합니다. 동시 요청이 모두 같은 상태를 읽는 문제를 피하기 위해서입니다.
- **JPA 엔티티를 도메인 모델로 씁니다.** 엔티티와 도메인 모델을 나누면 엔티티 수만큼 매핑 클래스가 늘고 Dirty Checking·지연 로딩의 이점을 잃습니다. 그래서 도메인은 `jakarta.persistence`까지만 쓰고 Spring에는 의존하지 않는 타협을 택했습니다.
- **인증 메일은 SMTP가 아니라 Gmail API(HTTPS)로 보냅니다.** 초기 배포 환경이 SMTP 포트(25/465/587)를 막았기 때문입니다.
- **목록 조회는 QueryDSL 동적 쿼리로 통합했습니다.** 지원·일정 목록의 필터 조합마다 파생 쿼리를 늘리지 않기 위해서입니다.

테이블 구성은 [docs/ERD.md](docs/ERD.md)에서 볼 수 있습니다.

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

### 실행과 테스트

```bash
./gradlew bootRun                        # 서버 실행
./gradlew test jacocoTestReport          # 테스트 + 커버리지 (build/reports/jacoco/test/html/index.html)
./gradlew jacocoTestCoverageVerification # 라인 커버리지 70% 유지선 확인
./gradlew pitest                         # 도메인 패키지 뮤테이션 테스트 (build/reports/pitest/index.html)
```

## 배포

- `main`에 머지하면 GitHub Actions(`deploy.yml`)가 배포합니다. 장기 액세스 키 없이 GitHub OIDC로 AWS 임시 자격증명을 받습니다.
- 서버 초기 설정은 `deploy/setup-server.sh`, 환경변수 양식은 `deploy/.env.example`입니다. 새 환경변수는 compose·`.env.example`·`setup-server.sh`에 함께 추가합니다.
- DB 백업과 복구는 `deploy/backup.sh`, `deploy/restore.sh`를 씁니다.

## 한계와 개선 방향

- **마이그레이션 도구가 없습니다.** `ddl-auto: update`는 컬럼 추가만 반영하므로 컬럼 삭제·변경은 운영 DB에 직접 DDL을 실행합니다.
- **단일 서버 구성입니다.** 앱·DB·Redis·Caddy가 EC2 한 대에서 돌아가서 서버 장애가 곧 서비스 중단입니다.

## 기여

- 새 작업은 `main`에서 브랜치를 따서 진행하고 PR로 머지합니다. `main`에 직접 커밋하지 않습니다.
- 커밋 메시지는 Conventional Commits를 한국어로 씁니다. 예: `feat(order): 주문 할인 정책 추가`
- 규칙의 상세는 [CLAUDE.md](CLAUDE.md)에 있습니다.
