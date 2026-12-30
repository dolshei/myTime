# 배포

AWS Lightsail 서버 한 대(메모리 4GB)에서 HTTPS(Caddy), API, MySQL을 함께 실행합니다. 배포는 GitHub의 Actions 화면에서 직접 시작합니다.

## 처음 한 번 준비하기

### 1. 서버와 도메인

1. Lightsail에서 서울 리전, Ubuntu 24.04, 메모리 4GB 서버를 만들고 고정 IP를 연결합니다.
2. 방화벽에서 TCP 80, TCP 443, UDP 443을 엽니다. SSH(22)는 GitHub Actions가 접속하므로 열어 두고, 키로만 로그인하게 둡니다.
3. 도메인의 A 레코드를 고정 IP로 연결합니다. IPv6 주소를 쓰지 않으면 AAAA 레코드는 만들지 않습니다.
4. Lightsail의 자동 스냅샷을 켭니다. 서버가 통째로 사라져도 되돌릴 수 있습니다.

### 2. 서버 안

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker "$USER"
sudo install -d -o "$USER" /opt/mytime
```

다시 로그인한 뒤 `.env.example`을 `/opt/mytime/.env`로 옮겨 채우고, 다른 사용자가 읽지 못하게 합니다.

```bash
chmod 600 /opt/mytime/.env
```

매일 새벽 4시(한국 시각)에 백업하도록 `crontab -e`에 추가합니다. 서버 시각이 UTC일 때의 값입니다.

```cron
0 19 * * * /opt/mytime/backup.sh >> /opt/mytime/backup.log 2>&1
```

### 3. GitHub

저장소의 Settings > Environments에서 `production`을 만들고, 배포할 수 있는 브랜치를 `main`으로 제한한 뒤 Secrets를 넣습니다.

| 이름 | 내용 |
| --- | --- |
| `DEPLOY_HOST` | 서버의 고정 IP |
| `DEPLOY_USER` | SSH 사용자(Lightsail Ubuntu는 `ubuntu`) |
| `DEPLOY_SSH_KEY` | 배포용으로 새로 만든 SSH 개인 키 |
| `DEPLOY_KNOWN_HOSTS` | `ssh-keyscan <고정 IP>`의 결과. 서버의 지문과 같은지 확인합니다 |

Actions 화면의 실행 버튼은 저장소의 기본 브랜치가 `main`이어야 나타납니다.

## 배포하기

Actions > Deploy > Run workflow를 누릅니다. 테스트를 거쳐 이미지를 만들고, 서버에서 백업한 뒤 새 버전으로 바꿉니다. 새 버전이 뜨지 않으면 이전 버전으로 되돌립니다. 바꾸는 동안 수십 초 정도 접속이 끊깁니다.

이미지는 되돌려도 데이터베이스 변경(Flyway)은 되돌아가지 않습니다. 열이나 테이블을 지우는 변경은 이전 버전이 더 쓰지 않는 것을 확인한 다음 배포에 넣습니다.

## 백업에서 되돌리기

```bash
cd /opt/mytime
./restore.sh backups/mytime-20261230-190000.sql.gz
```

백업은 같은 서버에 30일 동안 보관합니다. 서버 고장에는 자동 스냅샷으로 대비합니다.

## 상태 확인

```bash
curl https://<도메인>/actuator/health
cd /opt/mytime && docker compose logs --tail 100 server
```

## 앱 빌드

Expo 계정이 필요합니다. `app` 폴더에서 처음 한 번 `npx eas-cli@latest init`으로 프로젝트를 연결합니다.

EAS의 `preview`, `production` 환경에 `app/.env.example`의 값을 넣습니다. `EXPO_PUBLIC_API_URL`은 `https://<도메인>`입니다.

```bash
npx eas-cli@latest build --profile preview --platform android     # 휴대폰에 바로 설치하는 APK
npx eas-cli@latest build --profile preview --platform ios         # 등록한 아이폰에 설치
npx eas-cli@latest build --profile production --platform all      # 스토어 제출용
```

- 아이폰용 빌드에는 Apple Developer Program 가입이 필요합니다.
- Android에서 Google 로그인을 쓰려면 EAS가 만든 서명 키의 SHA-1로 Google Cloud에 Android 클라이언트를 추가합니다. Play 스토어에 올린 뒤에는 Play 앱 서명 키의 SHA-1도 추가합니다.
