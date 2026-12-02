# 맥에서 기존 공유 서버에 접속하기

현재 main의 로고 도입부·진주빛 음 디자인·초대 후 바로 입장·자동 갱신을 그대로 사용한다. 기존 `app/run.command`와 `app/connect.command`로 실행한다. Windows 호스트의 서버와 Cloudflare 주소도 그대로 사용한다.

## 접속용 ZIP으로 실행

1. **`MMM-client-macOS.zip` 전체를 푼다.** Java 21 이상이 필요하며, 이전에 잘 실행하던 맥의 Java 환경을 그대로 사용할 수 있다.
2. 폴더 안의 **`connect.command`**를 실행한다. 같은 동작의 **`join-server.command`**도 포함한다.
3. 호스트가 알려준 현재 HTTPS 서버 주소를 붙여 넣고 연결한다.
4. 기존 서버 계정으로 로그인한다. 처음 사용하는 사람만 이 서버에 가입한다.
5. 처음 초대받은 곡은 초대 코드로 참여하면 해당 함께 곡으로 바로 이동한다. 이미 참여한 곡은 보관함에서 연다.
6. 함께 곡은 약 2초마다 참여자와 저장·수정한 기록을 자동 확인한다. 호스트와 팀원 모두 최신 앱을 사용한다.

맥에서 서버를 새로 열 필요는 없다. Windows의 공유 서버 창을 계속 켜 두며, 기존 계정과 곡도 유지된다. 이 ZIP에는 서버와 Java 런타임이 들어 있지 않다. Intel 맥과 Apple Silicon 맥 모두 같은 JAR를 사용하며 설치된 Java가 해당 맥에서 실행되어야 한다.

## 기존 소스 실행 방식

GitHub 최신 main을 받은 뒤 **`app/connect.command`**를 그대로 실행한다. 소스 폴더에서는 최신 빌드를 확인하며 소스가 더 새로우면 JDK 21 이상으로 클라이언트를 빌드한다. 기존 앱 창은 닫고 다시 열어야 새 화면을 볼 수 있다. 지난 날짜의 원격 기록을 저장하려면 Windows 호스트도 최신 서버를 실행해야 한다. `app/run.command`의 일반 로컬 실행, `app/package-mac.sh`의 `.app` 생성 방식도 유지한다. 실행 ZIP에는 소스가 없으며 포함된 JAR를 기존 방식으로 실행한다.

## 배포 파일 다시 만들기

최신 소스를 빌드한 다음 Python 3.9 이상에서 실행한다. Python은 배포 파일을 만드는 사람에게만 필요하다.

```sh
mvn -B -ntp -pl app -am package
python3 app/package_client.py --platform all
```

결과는 `app/dist/MMM-client-macOS.zip`, `app/dist/MMM-client-Windows.zip`이다. 두 파일은 같은 JAR를 포함한다. 맥 실행기는 LF 줄바꿈과 실행 권한 755로 보관하고 Windows 실행기는 기존 CMD 방식과 CRLF를 사용한다. JAR보다 새로운 소스나 자원이 있으면 이전 빌드를 배포하지 않도록 중단한다. README에는 소스 커밋과 JAR SHA-256을 기록한다.

이 패키지는 정해진 실행 파일·JAR·안내·글꼴 라이선스만 포함한다. 계정·개인 기록·DB·터널 실행 상태·Java 설치본은 포함하지 않는다.

## 검증 범위

`.github/workflows/verify.yml`의 `mac-client`는 Apple Silicon(`macos-15`)과 Intel(`macos-15-intel`) 환경에서 기존 맥 빌드 스크립트, 클라이언트 기본 검사, ZIP 내용·줄바꿈·실행 권한과 묶음 속 JAR의 실제 서버 연결 화면을 확인한다. 실행 결과는 해당 커밋의 GitHub Actions에서 확인한다. 개인 맥의 MIDI 장치·청음·OS 설정은 사용 환경에서 확인한다.
