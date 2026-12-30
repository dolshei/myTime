# MyTime

한 주의 할 일을 꺼내 가용 시간에 배치하고, 계획(PLAN)과 실제(DO)를 비교하는 시간 관리 앱입니다.

| 폴더 | 내용 |
| --- | --- |
| `app` | React Native(Expo) 앱 |
| `server` | Spring Boot API |

## 로컬에서 실행하기

JDK 25, Node.js 22.13 이상, Docker가 필요합니다.

```bash
docker compose up -d           # MySQL 8.4, 메일 확인용 Mailpit(http://localhost:8025)
cd server && ./gradlew bootRun # http://localhost:8080/actuator/health
```

```bash
cd app
npm install
npm start                      # i: iOS 시뮬레이터, a: Android 에뮬레이터
```

## 로그인 설정

이메일 로그인은 따로 설정하지 않아도 됩니다. 확인 번호는 Mailpit에서 볼 수 있습니다. Google과 Apple 로그인은 네이티브 모듈을 쓰므로 Expo Go가 아닌 개발 빌드(`npx expo run:ios`, `npx expo run:android`)가 필요합니다.

| 위치 | 환경 변수 | 내용 |
| --- | --- | --- |
| 서버 | `GOOGLE_CLIENT_IDS` | Google 웹, iOS 클라이언트 ID(쉼표로 구분) |
| 서버 | `APPLE_CLIENT_IDS` | iOS 번들 ID(`com.dolshei.mytime`) |
| 서버 | `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_AUTH`, `MAIL_STARTTLS`, `MAIL_FROM` | 메일 발송 서버 |
| 앱 | `app/.env.example` 참고 | API 주소, Google 클라이언트 ID |

값이 없는 로그인 방식은 서버가 막습니다.

## 검사

```bash
cd server && ./gradlew build   # Docker로 MySQL을 띄워 테스트합니다
cd app && npm run typecheck && npm run lint && npm test
```

## 시간 규칙

- 하루는 새벽 3시에 시작합니다. 새벽 1시의 기록은 전날에 속합니다.
- 시각은 플래너 날짜와 그날 새벽 3시부터 지난 분(0~1440)으로 저장합니다.
- 최소 단위는 10분입니다.

같은 규칙이 `server`의 `PlannerDay`와 `app`의 `planner-day.ts`에 있습니다. 한쪽을 바꾸면 다른 쪽도 함께 바꿉니다.
