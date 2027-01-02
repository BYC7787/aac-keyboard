"""Open the local AAC35 test phone. Update only the dedicated test phone."""
import hashlib
import os
from pathlib import Path
import subprocess
import sys
import time
import msvcrt

work = Path(sys.argv[1]).resolve()
sdk = work / "sdk"
avds = work / "avd"
device = avds / "AAC35.avd"
adb = sdk / "platform-tools/adb.exe"
emulator = sdk / "emulator/emulator.exe"
serial = "emulator-5580"
os.environ.update(ANDROID_HOME=str(sdk), ANDROID_AVD_HOME=str(avds),
                  ANDROID_USER_HOME=str(work / "android"))


def run(*args):
    return subprocess.run([adb, *args], timeout=12, capture_output=True, text=True,
                          encoding="utf-8", errors="replace").stdout.strip()


def phone(*args):
    return run("-s", serial, *args)


def ours():
    return str(device).casefold() in [
        s.strip().casefold() for s in phone("emu", "avd", "path").splitlines()
    ]


def ensure_keyboard():
    apk = work.parent / "outputs" / "PictureKeys-0.22.2-debug.apk"
    digest = "d0ed651f85db42a4ab3a856dc538f2379a339b76b567c21ac4a52086edbe89b3"
    if not apk.is_file() or hashlib.sha256(apk.read_bytes()).hexdigest() != digest:
        sys.exit("출력 폴더의 그림키보드 0.22.2 APK를 확인해 주세요.")
    stamp = work / "aac-installed.txt"
    current = phone("shell", "pm", "path", "kr.aac.board")
    if current.startswith("package:") and stamp.exists() and stamp.read_text() == digest:
        if phone("shell", "sha256sum", current[8:]).startswith(digest):
            print("설치된 그림키보드 0.22.2 버전을 사용해요.")
            return
    print("기존 설정을 유지하면서 그림키보드 0.22.2 버전을 설치해요.", flush=True)
    result = subprocess.run([adb, "-s", serial, "install", "-r", str(apk)],
                            timeout=90, capture_output=True)
    if result.returncode or b"Success" not in result.stdout:
        sys.exit("설치하지 못했어요. 기존 앱을 삭제하지 말고 버전과 서명을 확인해 주세요.")
    stamp.write_text(digest)


def main():
    if not all(p.is_file() for p in (adb, emulator, device / "config.ini", avds / "AAC35.ini")):
        sys.exit("전용 가상 기기를 찾지 못했어요. 원래 출력 폴더에서 실행해 주세요.")
    with (work / "aac-start.lock").open("a+b") as lock:
        try:
            msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
        except OSError:
            sys.exit("이미 시작 중이에요. 조금만 기다려 주세요.")
        devices = [s.split()[0] for s in run("devices").splitlines() if s.startswith("emulator-")]
        for name in devices:
            if name != serial and "AAC35" in run("-s", name, "emu", "avd", "name").splitlines():
                sys.exit("다른 창에서 AAC35가 실행되고 있어요. 그 창을 확인해 주세요.")
        if serial in devices:
            if not ours():
                sys.exit("다른 기기가 연결되어 있거나 준비 중이에요. 잠시 후 다시 실행해 주세요.")
            print("이미 실행 중인 AAC35를 사용해요. 작업 표시줄에서 Android Emulator를 확인하세요.")
            print("자동 시험으로 창이 숨겨져 있다면 시험을 마친 뒤 실행해 주세요.")
        else:
            print("그림키보드 시험용 스마트폰을 켜고 있어요. 첫 화면까지 잠시 기다려 주세요.", flush=True)
            with (work / "aac-window.log").open("ab") as log:
                subprocess.Popen([emulator, "-avd", "AAC35", "-port", "5580", "-no-snapshot",
                                  "-no-audio", "-gpu", "software"], cwd=work, stdin=subprocess.DEVNULL,
                                 stdout=log, stderr=log, creationflags=subprocess.CREATE_NO_WINDOW)
        for _ in range(90):
            if phone("shell", "getprop", "sys.boot_completed") == "1":
                if not ours() or phone("shell", "getprop", "ro.build.version.sdk") != "35":
                    sys.exit("기기가 일치하지 않아 앱을 열지 않았어요.")
                ensure_keyboard()
                result = phone("shell", "am", "start", "-W", "-n", "kr.aac.board/.Setup")
                if "Status: ok" not in result:
                    sys.exit("그림키보드 앱을 열지 못했어요. 설치 상태를 확인해 주세요.")
                print("앱을 열었어요. 첫 설정을 마친 뒤 ‘AAC 키보드 테스트하기’를 눌러 보세요.")
                return
            time.sleep(2)
        sys.exit("시작이 늦어지고 있어요. 가상 기기 화면을 확인해 주세요.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, subprocess.TimeoutExpired) as exc:
        sys.exit("시험 기기 연결을 확인할 수 없어요. 잠시 후 다시 시도해 주세요. " + str(exc))
