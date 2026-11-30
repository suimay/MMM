#!/usr/bin/env python3
"""Package the same built Java 21 client for Windows and macOS without user data."""
from __future__ import annotations

import argparse
import hashlib
import stat
import subprocess
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def validate_jar(jar: Path) -> None:
    try:
        with zipfile.ZipFile(jar) as archive:
            manifest = archive.read("META-INF/MANIFEST.MF").decode("utf-8")
            main = archive.read("mmm/MMM.class")
            archive.getinfo("mmm/ServerConnection.class")
            archive.getinfo("mmm/SharedWeekPanel.class")
            archive.getinfo("mmm/LogoPlayground.class")
            if "Main-Class: mmm.MMM" not in manifest or main[:4] != b"\xca\xfe\xba\xbe":
                raise ValueError("MMM 클라이언트 JAR를 확인하세요.")
            if len(main) < 8 or int.from_bytes(main[6:8], "big") != 65:
                raise ValueError("Java 21 대상으로 빌드한 클라이언트가 필요합니다.")
    except (OSError, KeyError, zipfile.BadZipFile) as error:
        raise ValueError("앱을 먼저 빌드하세요: mvn -pl app -am package") from error


def require_fresh_sources(root: Path, jar: Path) -> None:
    built = jar.stat().st_mtime_ns
    for relative in ("app/src/main", "app/resources", "shared/src/main"):
        folder = root / relative
        if folder.exists() and any(p.is_file() and p.stat().st_mtime_ns > built for p in folder.rglob("*")):
            raise ValueError("JAR보다 새로운 소스나 자원이 있습니다. 최신 main을 먼저 다시 빌드하세요.")


def build_client(root: Path, jar: Path, output: Path, platform: str, revision: str) -> Path:
    if platform not in ("macos", "windows"):
        raise ValueError("지원하는 실행 묶음은 macos 또는 windows입니다.")
    validate_jar(jar)
    require_fresh_sources(root, jar)
    label = "macOS" if platform == "macos" else "Windows"
    prefix = f"MMM-client-{label}"
    output.mkdir(parents=True, exist_ok=True)
    target = output / f"{prefix}.zip"
    pending = output / f"{prefix}.zip.pending"
    digest = hashlib.sha256(jar.read_bytes()).hexdigest()
    files = {
        "OFL.txt": "app/resources/fonts/OFL.txt",
        "docs/CLOUDFLARE-TUNNEL.md": "app/docs/CLOUDFLARE-TUNNEL.md",
        "docs/MAC-CLIENT.md": "app/docs/MAC-CLIENT.md",
    }
    if platform == "macos":
        files.update({
            "run.command": "app/run.command",
            "connect.command": "app/connect.command",
            "join-server.command": "app/connect.command",
        })
    else:
        files.update({"run.cmd": "app/run.cmd", "join-server.cmd": "join-server.cmd"})
    launcher = "connect.command 또는 join-server.command" if platform == "macos" else "join-server.cmd"
    platform_note = ("맥은 기존 .command 실행 방식을 유지합니다. Intel·Apple Silicon 모두 해당 맥의 Java로 실행합니다.\n"
                     "기존에 잘 실행되던 Java를 그대로 사용하세요. 새로 설치한다면 Apple Silicon은 arm64/aarch64, Intel은 x64를 선택합니다."
                     if platform == "macos" else "Windows는 기존 join-server.cmd 실행 방식과 Java 환경을 그대로 사용합니다.")
    readme = f"""MMM · 음음음 접속용 앱 / {label}

이 묶음은 최신 main의 앱이며 서버는 포함하지 않습니다. Java 21 이상이 필요합니다.
{platform_note}

1. ZIP 전체를 풀고 {launcher}를 실행하세요.
2. 호스트가 알려준 현재 HTTPS 서버 주소를 입력하고 연결하세요.
3. 기존 서버 계정으로 로그인하거나 해당 서버에 가입하세요.
4. 처음 초대받은 곡은 초대 코드로 참여하면 바로 열립니다. 이미 참여한 곡은 보관함에서 엽니다.
5. 함께 곡의 참여자와 기록은 약 2초마다 자동 확인합니다. 양쪽 앱 모두 최신 버전을 사용하세요.

이전 공유 서버에도 연결할 수 있습니다. 지난 날짜의 원격 기록을 저장하려면 호스트도 최신 서버를 실행해야 합니다.
같은 저장 폴더로 공유 서버를 다시 열면 기존 계정과 곡을 사용할 수 있습니다. 호스트에게 새 HTTPS 주소를 받아 연결하세요.

소스 기준: {revision}
클라이언트 SHA-256: {digest}
"""

    def entry(archive: zipfile.ZipFile, name: str, data: bytes, executable: bool = False) -> None:
        info = zipfile.ZipInfo(f"{prefix}/{name}")
        info.create_system = 3
        info.external_attr = (stat.S_IFREG | (0o755 if executable else 0o644)) << 16
        info.compress_type = zipfile.ZIP_DEFLATED
        archive.writestr(info, data)

    try:
        with zipfile.ZipFile(pending, "w") as archive:
            entry(archive, "build/MMM.jar", jar.read_bytes())
            for name, source in files.items():
                text = (root / source).read_text(encoding="utf-8-sig").replace("\r\n", "\n")
                if name.endswith(".cmd"):
                    text = text.replace("\n", "\r\n")
                entry(archive, name, text.encode("utf-8"), name.endswith(".command"))
            entry(archive, "README-ko.txt", readme.encode("utf-8-sig" if platform == "windows" else "utf-8"))
            entry(archive, "SHA256SUMS.txt", f"{digest}  build/MMM.jar\n".encode("ascii"))
        pending.replace(target)
    finally:
        pending.unlink(missing_ok=True)
    return target


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--platform", choices=("macos", "windows", "all"), default="all")
    parser.add_argument("--jar", type=Path, default=ROOT / "app/target/MMM-client.jar")
    parser.add_argument("--output", type=Path, default=ROOT / "app/dist")
    args = parser.parse_args()
    revision = subprocess.check_output(["git", "rev-parse", "--short", "HEAD"], cwd=ROOT, text=True).strip()
    platforms = ("macos", "windows") if args.platform == "all" else (args.platform,)
    for platform in platforms:
        print(build_client(ROOT, args.jar.resolve(), args.output.resolve(), platform, revision))


if __name__ == "__main__":
    main()
