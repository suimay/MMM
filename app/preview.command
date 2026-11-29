#!/bin/sh
# macOS source preview; F5 requests a rebuild through exit code 75.
set -eu
cd "$(dirname "$0")"
if [ -z "${JAVA_HOME:-}" ] && [ -x tools/jdk-21-local/Contents/Home/bin/java ]; then
  JAVA_HOME="$PWD/tools/jdk-21-local/Contents/Home"
  export JAVA_HOME
fi
if [ -z "${JAVA_HOME:-}" ] && [ -x /usr/libexec/java_home ]; then
  JAVA_HOME=$(/usr/libexec/java_home -v 21+ 2>/dev/null || true)
  export JAVA_HOME
fi
if [ ! -x "${JAVA_HOME:-}/bin/javac" ]; then
  echo 'JDK 21 이상을 설치하거나 JAVA_HOME을 지정해 주세요.' >&2
  exit 1
fi
mkdir -p build/development-preview
while :; do
  # Keep the previous successful preview available if a later rebuild fails.
  if ./build.sh > build/development-preview/build.log 2>&1; then
    cp build/MMM.jar build/development-preview/last-good.jar
  else
    cat build/development-preview/build.log >&2
    if [ ! -f build/development-preview/last-good.jar ]; then exit 1; fi
    echo '빌드 실패: 마지막 정상 미리보기를 엽니다.' >&2
  fi
  MMM_EXIT=0
  "$JAVA_HOME/bin/java" -Dapple.awt.application.name=MMM -cp build/development-preview/last-good.jar \
    mmm.DevelopmentPreview "$@" >> build/development-preview/runtime.log 2>&1 || MMM_EXIT=$?
  if [ "$MMM_EXIT" -ne 75 ]; then exit "$MMM_EXIT"; fi
done
