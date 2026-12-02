# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 프로젝트 개요

취업 활동(서류 제출 ~ 면접) 기록 관리용 Spring Boot 3.5 / Java 21 백엔드 (Gradle, JPA, PostgreSQL). 프론트엔드는 별도 저장소(Vercel 배포)이며, 설계 문서와 구현 계획은 `docs/` 아래에 둔다. `docs/`는 `docs/ERD.md`만 git에서 추적하고 나머지(`incidents`, `ssm` 등)는 로컬 전용이다.

## 명령어

```bash
./gradlew test jacocoTestReport                     # 테스트 + 커버리지 리포트 (build/reports/jacoco/test/html/index.html)
./gradlew jacocoTestCoverageVerification            # 라인 커버리지 70% 유지선 확인 (테스트 선행)
./gradlew pitest                                    # 도메인 패키지 뮤테이션 테스트 (build/reports/pitest/index.html)
```

- Swagger UI: `/swagger-ui.html`
- DB 설정은 `application.yml`의 환경변수(`PG*`, Railway/Render 배포 기준)를 쓴다. `ddl-auto: update`이며 마이그레이션 도구는 없다.
- 이메일 인증은 Redis와 Gmail API(HTTPS)를 쓴다. Render 무료 플랜이 SMTP 포트(25/465/587)를 막아서 SMTP는 쓰지 않는다. `GMAIL_REFRESH_TOKEN`은 `gmail.send` 범위이고 동의 화면이 프로덕션 게시 상태여야 만료되지 않는다. `MAIL_FROM`은 토큰을 발급한 Gmail 주소이며, `GMAIL_*`와 `MAIL_FROM`은 기본값이 없어 미설정 시 기동에 실패한다. 로컬 Redis는 `docker run -d -p 6379:6379 redis:7`.
- 회사 이름 자동완성은 OpenDART 기업 목록(`DART_API_KEY`)을 `company_catalog` 테이블에 적재해 쓴다. 키는 선택이며 없으면 목록만 받지 않고 기동은 정상이다. 카탈로그가 비어 있으면 기동 후 1회, 이후 매주 일요일 07:30에 갱신한다. 운영은 `deploy/docker-compose.prod.yml`이 환경변수를 하나씩 넘기므로 새 환경변수는 `deploy/`의 compose·`.env.example`·`setup-server.sh`에도 함께 추가한다.
- 테스트 메서드명은 한글(`POST_applications_지원_건을_등록한다`) 스타일을 따른다.

## 아키텍처

패키지는 `com.ssangtteongnip` 아래 계층형 + DDD 풍으로 나뉜다.

- `web/<기능>` — REST 컨트롤러 (`/api/**`)와 본문 값이 1개인 요청의 `XxxRequest`
- `application/service` — 트랜잭션 서비스 (클래스 `@Transactional(readOnly = true)`, 쓰기 메서드만 `@Transactional`), 본문 값이 2개 이상인 요청 `XxxRequest`(`@Valid` 검증 포함)는 `service/request`, 응답 DTO는 `service/dto`
- `domain/<aggregate>` — 엔티티, enum, **Repository 인터페이스**. 비즈니스 규칙은 엔티티/enum이 담당 (예: `JobApplicationStatus.canAdvanceTo`로 상태 전이 검증)
- `infrastructure/persistence` — `XxxJpaRepository`가 `JpaRepository`와 도메인 `XxxRepository` 인터페이스를 **함께 상속**하는 구조 (별도 어댑터 구현 없음)
- `global` — 오류는 `BusinessException` + `ErrorCode`로 던지고 `GlobalExceptionHandler`가 응답으로 바꾼다

엔티티는 정적 팩토리 `create(...)`로 생성한다.

### 계층 의존 규칙

의존 방향은 `web → application → domain ← infrastructure`다. 별도 포트/어댑터 패키지나 `XxxPort`·`XxxAdapter` 클래스는 만들지 않는다. 외부 시스템 경계(`FileStorage`, `MailSender` 등)는 이미 도메인의 인터페이스와 `infrastructure` 구현체로 나뉘어 있고, 구현체가 하나뿐이라 그 이상의 추상화는 이득이 없다.

- **도메인은 `jakarta.persistence`까지만 허용하고 Spring은 쓰지 않는다.** JPA 엔티티와 도메인 모델을 나누면 엔티티 수만큼 매핑 클래스가 늘고 Dirty Checking·지연 로딩의 이점을 잃는다. 지금 규모에서 JPA 교체는 확정이 아니므로 이 타협을 택했다. 생성·수정 시각은 Spring Data Auditing 대신 `@PrePersist`/`@PreUpdate`로 채운다.
- 컨트롤러는 엔티티를 반환하지 않는다. 서비스가 트랜잭션 안에서 `XxxResponse`로 변환해 돌려준다. 다른 서비스가 쓰는 엔티티 조회는 `findById`, 컨트롤러용은 `findDetail`처럼 나눈다.
- 이 규칙은 `ArchitectureTest`(ArchUnit)가 검사한다. 어기면 `./gradlew test`가 실패한다.

### Spring Data JPA 메소드 이름

- 파생 쿼리 이름이 **30자 이상**이거나, 조건이 **3개 이상**이거나, `OrderBy`가 붙으면 쓰지 않고 `@Query`와 의미 중심 이름으로 바꾼다. (예: `findInPeriod`, `findRatings`)
- `@Query`는 `XxxJpaRepository`에 `@Override`로 둔다. 정렬·범위 포함 여부 같은 의미는 주석이 아니라 메소드 이름에 담고, 파라미터가 알려주는 정보(`ByCompanyId` 등)는 이름에 반복하지 않는다. (예: `findNewestRatedReviews(companyId)`)
- 파라미터는 `@Param`으로 이름을 명시한다.
- `@Query` 안에 클래스·enum의 전체 경로를 쓰지 않는다. 집계 결과는 `select new 경로(...)` 대신 `select a.x, count(a)`로 쓰고 반환 타입(record)에 맡기며(생성자 인자 순서와 같게, 별칭 없이), enum 값은 경로 없이 쓴다. (예: `a.status = RESUME_SUBMITTED`)
- 기준 미만의 짧은 파생 쿼리(`findByUserIdAndStatus`)는 그대로 둔다.

### 계층별 책임

- 서비스는 로직을 호출하는 layer 이다.
- 로직을 수행하는 것은 도메인 layer에서 수행되며, domain 값을 꺼내서 service에서 처리하지 않는다.

### 요청·응답 DTO

- Service에 넘기는 값의 개수는 `userId`(토큰)와 URL 경로 값을 빼고 요청 본문 기준으로 센다.
  - 본문 값이 2개 이상이면 컨트롤러가 받은 `XxxRequest`를 그대로 Service에 넘긴다. Service의 입력이므로 `application/service/request`에 둔다 (`application`이 `web`을 참조하면 안 된다).
  - 본문 값이 1개면 컨트롤러가 꺼내서 값으로 넘긴다. 이 Request는 JSON 본문 모양을 받는 용도라 `web`에 둔다.
- Request를 Service 입력용 객체(Command)로 다시 복사하지 않는다. API 모양과 Service 입력이 같은 동안 복사본은 매핑 코드와 필드 순서 실수만 늘린다. 둘이 실제로 달라질 때(중첩 구조, 여러 API가 같은 Service를 다른 모양으로 부를 때) 나눈다.
- 생략 시 기본값은 Request의 compact 생성자에서 채운다. 컨트롤러가 아닌 곳에서 Request를 만들어도 Service가 받는 값이 같아야 하기 때문이다. 기본값 테스트는 서비스 테스트에 둔다.
- Response는 Service가 만들어 반환하므로 `application/service/dto`에 둔다 (`web`이 `application`을 참조하는 방향만 허용).

### 검증 위치

- Request의 검증 어노테이션은 **입력이 깨졌는지**(빈 값, 길이, DB 컬럼 한도)만 본다.
- 도메인 규칙(값의 범위, 형식, 날짜 조건, 상태 전이)은 엔티티·값 객체가 원본이다. 컨트롤러를 거치지 않는 경로도 같은 규칙을 지켜야 하기 때문이다. 같은 규칙을 Request에도 두는 것은 필드별 오류 메시지를 위한 선택이다.
- 오늘 날짜가 필요한 규칙은 `@PastOrPresent` 같은 어노테이션 대신 도메인이 `Clock`으로 만든 `today`를 받아 검사한다.

## 동시성: 확인한 뒤 처리하지 않는다

- 시도 횟수·쿨다운·중복 방지·일회성처럼 한도를 지키는 로직은 "읽고 판단한 뒤 갱신"으로 쓰지 않는다. 원자 연산(Redis `INCR`/`setIfAbsent`, DB 유니크 제약)을 **먼저** 실행하고 그 결과로 판단한다. 읽는 시점에는 동시 요청이 모두 같은 상태를 보기 때문이다.
- 이런 로직의 테스트는 순차 호출로 끝내지 않는다. "다른 요청이 이미 한도를 소진한 상태"를 Fake에 미리 만들고, 맞는 입력이 와도 거절되는지 확인한다.
- 인증·한도·중복 방지 코드를 새로 쓰거나 바꾼 PR은 만들기 전에 `/code-review`(인증이면 `/security-review`도)를 실행한다. 쓴 사람의 가정과 분리된 눈으로 한 번 더 읽는다.

## OOP 원칙 (코드 작성·수정 시 필수)

오브젝트(조영호) 기반이다. 항상 지킬 규칙은 `.claude/rules/`에 있고 `src/**/*.java`를 다룰 때 자동으로 적용된다.

- `rules/java-oop.md`: 책임 배정, 엔티티, 분기·상속, 의존성, 추상화는 변형이 둘 이상일 때만
- `rules/method-naming.md`: 동사형 이름, `of`/`from` 지양, 대상이 드러나는 이름, 인자에 긴 식 금지, 판단·변경 분리

새 클래스·기능을 설계하거나 기존 코드를 리팩터링할 때는 `oop-principles` 스킬을 호출한다. 책임을 맡길 객체를 정하는 절차, 상황별 판단(`design-decisions.md`), 사전 스캔 절차(`legacy-scan.md`)가 있다.

### 코드 생성 규칙

- 원칙에 어긋나는 설계를 발견하면 **코드 생성 전** 사용자에게 알리고 대안을 제시한다.
- 원칙을 타협해야 하면 이유를 명시하고 사용자 승인을 받는다.
- 행동이 없는 단순 CRUD/DTO는 캡슐화 원칙 적용 대상에서 제외한다.
- 추상화(인터페이스·전략)는 **지금 확정된 변형이 둘 이상**일 때만 만든다. "나중에 붙일 수 있다"는 확정이 아니므로 현재 변형 하나만 구현하고, 그 판단을 가정으로 명시한다.

### 기존 코드 수정 시

- 코드를 쓰기 **전에** 수정 대상과 연관 클래스(Service ↔ 엔티티·Repository, Controller ↔ Service·DTO)를 함께 읽고 사전 스캔을 한다. 위반(getter 판단, Service의 도메인 로직)이 있으면 코드 작성 전에 `📋 사전 스캔 결과`로 보고하고 확인을 받는다. 위반이 없으면 보고 없이 진행한다.
- 기존 나쁜 구조(getter 남용, Service의 도메인 로직, String 상태값)를 답습하지 않는다. 리팩터링 후 추가하고 무엇을 왜 바꿨는지 한 줄로 고지한다.
- 타입 분기 if/else에 새 타입 추가 요청이 오면 전략 패턴으로 전환 후 추가하고 고지한다.
- `abstract class` 상속 구조에 `extends` 추가 요청이 오면 합성으로 전환 후 추가하고 고지한다.

## 주의사항

- 연관관계가 LAZY라서 컨트롤러/DTO 변환 시점에 `LazyInitializationException`이 발생할 수 있다. 서비스 트랜잭션 안에서 필요한 연관을 초기화할 것.
- CORS 허용 origin은 `CorsConfig`에 하드코딩되어 있다 (localhost:5173, `*.vercel.app`, 프론트엔드 Vercel 도메인). 프론트 도메인이 바뀌면 여기를 수정.
- 삭제 예정(`@Deprecated(forRemoval = true)`)으로 표시된 API는 새로 쓰지 않는다. 컴파일 경고 `[removal]`이 나오면 그 자리에서 새 API로 교체하고, 라이브러리 버전을 올린 뒤에는 `./gradlew compileJava compileTestJava --rerun-tasks`로 경고가 0건인지 확인한다. (예: `@MockBean` 대신 `@MockitoBean`)

## 테스트 작성

- 테스트 코드를 작성·수정·리뷰할 때는 반드시 `writing-tests` 스킬(`.claude/skills/writing-tests/SKILL.md`)을 먼저 호출해 그 기준을 따른다. 새 로직을 추가하는 기능 작업에서 테스트를 함께 쓸 때도 같다.
- 커버리지 유지선은 라인 70~80%다. 숫자를 맞추려는 테스트를 쓰지 않고, 부족하면 빠진 도메인 규칙·실패 경로 테스트를 찾는다.

## 작업 규칙

- 작업을 시작하기 전에 항상 `git fetch origin --prune`으로 원격을 받고, 로컬 `main`이 `origin/main`보다 뒤처졌는지 확인한다. 뒤처졌으면 `git fetch origin main:main`으로 최신화한 뒤 그 `main`에서 브랜치를 딴다. 이미 있는 브랜치에서 이어 작업할 때도 `origin/main`과의 차이를 먼저 확인해, 뒤처졌으면 알리고 반영 방법을 정한다. 오래된 `main`이나 `CLAUDE.md`를 보고 작업하지 않기 위해서다.
- 브랜치·커밋·PR·머지 방식과 형식은 프로젝트 `.claude/skills/commit-and-pr-format` 스킬을 따른다. 커밋·PR 작업 전에 스킬을 호출한다.
- 브랜치의 목적(기능·리팩터링 한 건)이 끝나고 `./gradlew test`가 통과하면 별도 확인 없이 push·PR 생성까지 하고, 머지는 사용자가 지시하거나 확인한 뒤에 한다. 테스트가 실패하면 커밋/push하지 않는다.
- PR은 브랜치당 1개다. 같은 목적에 딸린 문서·`CLAUDE.md`·스킬 수정은 그 브랜치에 커밋만 하고 별도 PR을 만들지 않는다.
- 커밋 메시지에 `Co-Authored-By` 등 Claude 관련 attribution 줄을 넣지 않는다.
- 작업 중 내용이 바뀔 때마다 그 자리에서 커밋한다. 특히 스킬을 만들거나 고칠 때는 초안, 테스트 후 수정 1회마다 각각 커밋하고, 본문에 "무엇이 잘못 나왔고 왜 바꿨는지"를 적는다. 끝난 뒤 한 번에 커밋하지 않는다. 문제가 자주 생기는 지점을 커밋 이력에서 찾아 개선하기 위해서다.
- 엔티티(`@Entity`/`@Embeddable`)의 테이블·컬럼·관계를 바꾸면 같은 커밋에서 `docs/ERD.md`도 고친다. `.claude/hooks/erd-guard.py`가 엔티티 수정 시 알려주고, ERD 없이 엔티티만 커밋하려 하면 차단한다. `ddl-auto: update`는 컬럼 추가만 하므로 운영 DB에 직접 DDL이 필요한지도 함께 확인한다.
- `fix` 커밋 본문에는 `원인:`, `영향:`, `놓친 이유:`, `재발 방지:`를 항목당 150자 이내로, 신입이 읽어도 이해되게 전문용어를 풀어 적는다. 항목이 없으면 `.claude/hooks/incident-report.py`가 커밋을 차단한다(상세는 `.claude/hooks/CLAUDE.md`).

## Hook으로 강제되는 규칙

지침만으로는 놓칠 수 있어서, 아래 규칙은 `.claude/settings.json`의 Hook(`.claude/hooks/guard.cjs`)이 명령 실행 직전에 검사하고 어기면 **차단**한다.

| 상황 | 검사 | 어기면 |
|---|---|---|
| `gh pr create` (소스가 바뀐 PR만) | 현재 커밋(HEAD)에 대한 `/security-review` 기록이 있는가 | 차단 (스킬을 실행한다) |
| `gh pr merge` (소스가 바뀐 PR만) | PR 최신 커밋에 대한 `/security-review` 기록이 있는가 | 차단 |
| 소스(`src/`, Gradle 설정)가 바뀐 `git commit`, `git push`, `gh pr create` | 현재 소스로 `./gradlew test`가 통과한 기록이 있는가 | 차단 (테스트를 다시 실행한다) |
| `git commit`, `gh pr create` | `commit-and-pr-format` 스킬을 이 세션에서 실행했는가 | 스킬이 설치돼 있으면 차단, 없으면 알리기만 한다 |

- **보안 리뷰는 소스(`src/`, Gradle 설정)가 바뀐 PR에만 요구한다.** 문서·`CLAUDE.md`·rules·스킬·훅·설정만 바뀐 PR은 리뷰 없이 만들고 머지한다.
- **보안 리뷰는 커밋마다 유효하다.** 소스가 바뀐 PR에서 리뷰 뒤에 커밋이 하나라도 늘면(테스트·문서 커밋 포함) PR을 만들거나 머지하기 전에 `/security-review`를 다시 실행한다. 그래서 리뷰는 **마지막 커밋 뒤에** 돌린다. 위의 "인증·한도·중복 방지 코드는 PR 전에 `/code-review`(인증이면 `/security-review`)" 규칙과 함께 지킨다.
- 훅을 수정하거나 동작을 검증할 때는 `.claude/hooks/CLAUDE.md`를 따른다.
