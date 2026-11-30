# 소리가 몇 초 늦게 들리는 문제

2026-11-30 Windows의 실행 중인 앱에서 도움말의 재생 버튼과 피아노 건반을 직접 눌러 확인했다. 화면은 바로 반응했지만 헤드폰 출력의 루프백 신호는 클릭 요청 약 6.2초 뒤에 나타났다. 같은 장치의 비교용 PCM 소리는 약 9ms 뒤에 관찰됐다. 이 수치는 해당 PC의 출력 루프백을 확인한 결과이며, 모든 장치에서의 지연이나 이어폰의 물리적 소리를 측정한 결과는 아니다.

실행 중인 Gervill은 `getLatency()`로 120ms를 보고했으나, 내부 자동 보정 큐에 874 × 1,200바이트, 약 5,946ms의 PCM이 쌓여 있었다. 단순히 `getLatency()`만 확인해서는 이 누적 지연을 확인할 수 없다. 서버 요청 없이 바로 재생하는 건반에서도 같은 현상을 확인했다.

## 수정

- Gervill 인스턴스를 열 때 `jitter correction=false`로 설정한다. 미리 렌더링한 PCM이 자동 보정 큐에 몇 초씩 쌓이는 경로를 사용하지 않는다.
- 출력 버퍼는 40ms를 요청하고, 장치가 거부하면 80ms로 재시도한다. 실제 장치가 적용하는 크기는 다를 수 있다.
- 다른 MIDI 공급자는 기존 표준 `Synthesizer.open()`을 사용한다. 음색·음표·곡 데이터는 바꾸지 않는다.
- 이 설정은 현재 앱의 인스턴스에만 적용한다. 사용자 전체의 Java Sound 환경설정은 수정하지 않는다.
- 소스·실행 ZIP·Mac 실행기·JAR 직접 실행 모두 앱 시작 시 필요한 Java 모듈 옵션을 적용한다. 수동 실행에서 사용하는 옵션은 `--add-exports=java.desktop/com.sun.media.sound=ALL-UNNAMED`다. JDK의 Gervill 확장 API는 리플렉션으로 호출하여 Java 21 대상으로 빌드한다.
- 시작 로그의 `MMM_AUDIO` 줄에서 적용 모드와 엔진이 보고하는 지연값을 확인할 수 있다. `adaptiveQueue=false`가 수정된 Gervill 모드다.

새 앱으로 다시 실행해야 적용된다. 공동 서버와 Cloudflare Tunnel은 다시 시작할 필요가 없다.

수정 앱을 같은 PC에서 다시 실행한 뒤 같은 도움말 피아노 건반을 눌렀을 때, 출력 루프백의 신호가 클릭 요청 약 0.23초 뒤에 관찰됐다. 클릭 자동화 호출 자체가 약 0.14초 걸리므로 0.23초는 순수 오디오 지연을 뜻하지 않는다. 같은 기준의 수정 전 결과는 약 6.2초였다. 새 인스턴스에서는 보고 지연 40ms, 보정 큐 비활성 상태를 확인했다.

## 근거와 검증

- [OpenJDK SoftSynthesizer](https://github.com/openjdk/jdk21u/blob/master/src/java.desktop/share/classes/com/sun/media/sound/SoftSynthesizer.java): `open(SourceDataLine, Map)`의 인스턴스 설정과 보정 큐 생성 경로.
- [OpenJDK SoftJitterCorrector](https://github.com/openjdk/jdk21u/blob/master/src/java.desktop/share/classes/com/sun/media/sound/SoftJitterCorrector.java): PCM 큐와 최대 버퍼 크기.
- `MidiOutputTest`: 실제 Gervill의 오프라인 피아노 렌더링, 보정 큐 비활성 설정, 작은 버퍼 거절 시 재시도, 장치 오류 및 다른 MIDI 공급자와의 호환성.
- `ClientLauncherTest`: 자식 JVM의 오디오 모듈 옵션과 서버 주소·데이터 경로·작업 폴더 유지.

물리적인 장치의 고장이나 Bluetooth 전송 지연은 별도로 확인해야 한다.
