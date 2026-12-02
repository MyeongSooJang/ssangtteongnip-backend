---
paths:
  - "src/main/java/**/web/**"
  - "src/main/java/**/application/service/**"
---

# 요청·응답 DTO와 검증 위치

## 요청·응답 DTO

- Service에 넘기는 값의 개수는 `userId`(토큰)와 URL 경로 값을 빼고 요청 본문 기준으로 센다.
  - 본문 값이 2개 이상이면 컨트롤러가 받은 `XxxRequest`를 그대로 Service에 넘긴다. Service의 입력이므로 `application/service/request`에 둔다 (`application`이 `web`을 참조하면 안 된다).
  - 본문 값이 1개면 컨트롤러가 꺼내서 값으로 넘긴다. 이 Request는 JSON 본문 모양을 받는 용도라 `web`에 둔다.
- Request를 Service 입력용 객체(Command)로 다시 복사하지 않는다. API 모양과 Service 입력이 같은 동안 복사본은 매핑 코드와 필드 순서 실수만 늘린다. 둘이 실제로 달라질 때(중첩 구조, 여러 API가 같은 Service를 다른 모양으로 부를 때) 나눈다.
- 생략 시 기본값은 Request의 compact 생성자에서 채운다. 컨트롤러가 아닌 곳에서 Request를 만들어도 Service가 받는 값이 같아야 하기 때문이다. 기본값 테스트는 서비스 테스트에 둔다.
- Response는 Service가 만들어 반환하므로 `application/service/dto`에 둔다 (`web`이 `application`을 참조하는 방향만 허용).

## 검증 위치

- Request의 검증 어노테이션은 **입력이 깨졌는지**(빈 값, 길이, DB 컬럼 한도)만 본다.
- 도메인 규칙(값의 범위, 형식, 날짜 조건, 상태 전이)은 엔티티·값 객체가 원본이다. 컨트롤러를 거치지 않는 경로도 같은 규칙을 지켜야 하기 때문이다. 같은 규칙을 Request에도 두는 것은 필드별 오류 메시지를 위한 선택이다.
- 오늘 날짜가 필요한 규칙은 `@PastOrPresent` 같은 어노테이션 대신 도메인이 `Clock`으로 만든 `today`를 받아 검사한다.
