# 다른 컴퓨터에서 초대 코드로 함께 만들기

MMM의 기존 Spring Boot 서버를 Cloudflare Quick Tunnel의 HTTPS 주소로 연결한다. 별도 Cloudflare 계정이나 도메인은 필요 없다. 계정 인증·곡 권한·초대 코드 검사는 기존 MMM 서버가 처리하며, PostgreSQL은 호스트 컴퓨터의 루프백에만 열린다.

## 서버를 여는 사람 · Windows

1. Java 21 이상과 현재 버전의 MMM 실행 묶음을 준비한다. 소스에서 실행한다면 먼저 `build-m2.ps1`로 빌드한다.
2. 프로젝트 또는 실행 묶음의 **`share-server.cmd`**를 더블클릭한다. 첫 실행은 공식 Cloudflare 연결 도구를 내려받아 SHA-256을 검사한다. 관리자 권한·공유기 포트 포워딩은 필요 없다.
3. **공유 준비 완료**가 나오면 **내 앱 원격으로 열기**를 누른다. 이 서버에 가입하고 로그인한다.
4. 공동 곡을 만들고 **초대**에서 **서버 주소와 코드 함께 복사**를 누른다. 복사한 내용을 팀원에게 전달한다.
5. 공동 작업 중에는 공유 서버 창과 컴퓨터를 켜 둔다. **공유 종료** 또는 창 닫기로 터널·Spring Boot·PostgreSQL을 종료한다.

이 실행기는 기존 로컬 미리보기와 별도로 `%USERPROFILE%\.mmm\tunnel-server`에 계정과 곡을 저장한다. 이전 로컬 모드의 계정·곡·초대 코드는 이 서버로 자동 이동하지 않는다. 공유 서버의 데이터는 재시작 후 유지된다.

## 초대받는 사람

1. 호스트와 같은 버전의 MMM 앱과 Java 21 이상을 준비한다. 운영체제에 맞는 접속용 ZIP 전체를 푼다.
2. Windows는 **`join-server.cmd`**, 맥은 **`connect.command`**를 실행하고 전달받은 `https://…trycloudflare.com` 주소를 붙여 넣는다. 서버 연결을 확인하면 로그인 화면이 열린다. 소스의 macOS 클라이언트는 기존 `app/connect.command`를 사용한다. [맥 실행 안내](MAC-CLIENT.md).
3. 이 서버에 가입하거나 기존 서버 계정으로 로그인한다.
4. 곡 보관함의 **초대 참여**에서 초대 코드를 입력하면 해당 공동 곡 화면으로 바로 이동한다. 오늘 날짜와 내 파트가 선택된다.
5. 공동 곡 화면은 약 **2초마다 자동 갱신**한다. 새로운 참여자와 저장·수정·탈퇴가 새로고침을 누르지 않아도 표시된다. 각자 오늘 기록을 저장하면 다른 참여자의 열린 공동 곡에도 반영된다.

자동 갱신은 보고 있는 주간의 기록만 조회하며 선택한 날짜·참여자·음과 재생 상태를 유지한다. 다른 화면으로 이동하면 갱신을 중단한다. 일시적인 연결 끊김에는 기존 화면을 유지하고 자동으로 재연결하며, **새로고침** 버튼으로 직접 다시 불러올 수도 있다. 화면의 참여자 목록은 곡에 가입한 사람을 뜻하며 현재 접속 중인지 표시하는 목록은 아니다.

이 기능은 클라이언트 업데이트로 적용되며 기존 Spring Boot API와 호환된다. 참여자가 서로의 입장과 기록을 자동으로 보려면 양쪽 앱을 새 버전으로 실행한다. 서버와 DB를 교체하거나 초기화할 필요는 없다.

공유 주소는 API 서버 주소다. 크롬에 주소만 입력해도 MMM 연주 화면이 열리는 방식은 아니며, MMM 앱으로 접속한다. 이 기능은 저장된 기록의 공유·합주이며 네트워크를 통한 실시간 소리 중계는 포함하지 않는다.

## 주소·초대 코드·종료

- Quick Tunnel 주소는 실행할 때마다 바뀐다. 재실행 후 새 주소를 팀원에게 전달한다. 앱 연결 화면은 마지막 주소를 기억하므로 새 주소로 바꿔 입력한다.
- 같은 데이터 폴더를 사용하면 계정·곡·멤버·초대 코드는 유지된다. 초대 코드의 기존 유효기간은 7일이다. 코드를 새 주소의 **같은 서버 데이터**에 입력해야 한다.
- 기본 서버 포트는 `127.0.0.1:18080`, DB는 `127.0.0.1:54339`다. 외부에는 Cloudflare를 통한 HTTP API만 전달하며 DB 포트는 전달하지 않는다.
- 포트 충돌 시 기존 서버를 자동으로 노출하지 않고 시작을 중단한다. 별도 포트는 `share-server.cmd -Port 18082 -DatabasePort 54341`로 지정한다.
- 같은 데이터 폴더의 공유 실행기를 중복 실행할 수 없다. 작업 중 컴퓨터가 절전되면 연결이 끊기므로 재실행이 필요할 수 있다.
- 고정 주소와 상시 운영이 필요하면 Cloudflare 계정·도메인으로 관리형 Tunnel을 구성하고 상시 켜진 서버에 배치한다. Quick Tunnel은 테스트·개발용이다.

## 로그와 개발 확인

연결 상태: `%USERPROFILE%\.mmm\tunnel-server\session\connection.json`.
터널·서버 실행 출력: 같은 폴더의 `cloudflare.err.log`, `server.out.log`, `server.err.log`.
활동 로그: `%USERPROFILE%\.mmm\logs\activity.log` 또는 `MMM_LOG_DIR`로 지정한 위치. 비밀번호·토큰·초대 코드는 로그에 남기지 않는다.

서버 주소는 앱의 원격 데이터 폴더에 `server-address.txt`로 기억한다. 이 파일에는 주소만 쓰며 계정 비밀값을 저장하지 않는다. 외부 HTTP 주소, 주소에 포함한 계정 정보·쿼리·리다이렉트는 허용하지 않는다.

검증용 서버를 별도로 실행하려면:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File devserver/share-server.ps1 -Headless -DataDirectory "$PWD/app/build/tunnel-e2e-data" -Port 18081 -DatabasePort 54340
```

`app/build.ps1`로 컴파일한 뒤 별도 공개 주소를 `mmm.CloudflareSmokeTest HTTPS주소`에 전달하면, 두 독립 JVM 클라이언트로 가입·로그인·초대 참여·상호 기록 조회·저장·수정·재로그인을 검사한다. 테스트 계정과 곡을 생성하므로 반드시 위의 별도 테스트 데이터 서버에서 실행한다. 종료는 상태 파일에 기록된 `stopFile` 경로에 빈 파일을 생성한다.

## 공식 자료

- [Cloudflare Quick Tunnels: 계정 없이 임시 HTTPS 주소 생성, 실행 중에만 접속, 주소 변경과 제한](https://developers.cloudflare.com/tunnel/get-started/quick-tunnels/)
- [Cloudflare cloudflared 공식 배포](https://github.com/cloudflare/cloudflared/releases)

Windows 호스트용 실행 파일은 `devserver/cloudflared-release.json`에 버전·다운로드 주소·SHA-256을 고정한다. 바이너리·서버 데이터·터널 실행 상태는 Git과 배포 파일에서 제외한다.
