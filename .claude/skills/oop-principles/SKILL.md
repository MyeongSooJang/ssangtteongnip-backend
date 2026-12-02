---
name: oop-principles
description: Use when designing or refactoring Java/Spring/JPA code in this project ("기능 추가", "리팩터링", "설계 제안", "어디에 둘까", "인터페이스 만들까", "확장 대비"), when a Service reads entity getters to decide something, branches on type/status with if/switch, or reuses code with extends, or when tempted to add an interface/strategy for a requirement that may come later.
---

# 요구사항을 객체의 책임으로 바꾸기

항상 지킬 코딩 규칙(엔티티, 분기, 의존성, 과잉 적용 방지)은 `.claude/rules/java-oop.md`에 있고 Java 파일을 다룰 때 자동으로 적용된다. 이 스킬은 규칙이 답하지 않는 **"이 요구를 어떤 객체에 어떻게 맡길까"를 정하는 절차**만 다룬다.

핵심: **지금 있는 변형과 지금 있는 규칙만 객체로 만든다.** 구조는 요구가 실제로 둘 이상이 될 때 늘린다.

## 작성 절차

1. **요구를 메시지로 바꾼다.** 문장 하나를 "누가 누구에게 무엇을 시키는가"로 쓴다. (`interview.addQuestion(q)`, `application.accept()`)
2. **책임을 맡을 객체를 고른다.** `references/design-decisions.md`에서 지금 상황에 맞는 절을 찾아 신호를 대조한다.
3. **기존 코드를 먼저 스캔한다.** 수정이면 대상과 연관 클래스를 읽고 getter 판단, Service의 도메인 로직, 타입 분기를 찾는다. 절차와 보고 형식은 `references/legacy-scan.md`.
4. **구조를 정한다.** `java-oop.md`의 '추상화는 변형이 둘 이상일 때만'을 통과한 것만 만든다. 확정 여부를 사용자 표현으로 읽고, 가정은 설계 판단 요약에 적는다.
5. **구현하고 고지한다.** 기존 구조를 바꿨다면 무엇을 왜 바꿨는지 한 줄로 알린다. 범위 밖에서 본 위반은 고치지 말고 보고만 한다.

## 참조

| 파일 | 언제 |
|---|---|
| `references/design-decisions.md` | 책임 위치, 분기 처리, 의존성, 상속·합성을 정할 때 (상황별 신호와 조치) |
| `references/legacy-scan.md` | 기존 코드를 수정하기 전 사전 스캔 절차와 보고 형식 |

## 합리화 함정 — 이 생각이 들면 STOP

| 생각 | 현실 |
|---|---|
| "기존 코드 스타일을 유지해야 한다" | 나쁜 스타일은 답습하지 않는다. 옮기고 고지한다. |
| "빠르게 하려면 if/else에 넣자" | 빠른 추가가 부채다. 도메인으로 옮기는 변경이 오히려 작다. |
| "나중에 쓸 수도 있으니 인터페이스부터" | '수도 있다'는 확정이 아니다. 변형이 둘이 되면 추가한다. |
| "원칙을 지켰으니 클래스가 많아도 된다" | 신규 타입이 많으면 과설계 신호다. 줄일 수 있는지 먼저 본다. |
| "이 위반도 같은 파일이니 같이 고치자" | 범위 밖이다. 보고만 한다. |
