import argparse
import fcntl
import os
import plistlib
import re
import tempfile
from pathlib import Path

APPLE_ROOT = Path(__file__).resolve().parent.parent
VERSION = APPLE_ROOT.parent / "shared" / "Version.xcconfig"
COUNTER = APPLE_ROOT / ".build-counter"
LOCK = APPLE_ROOT / ".build" / "build-counter.lock"


def read_project_version():
    config = VERSION.read_text(encoding="utf-8")

    def field(name, pattern):
        values = re.findall(rf"(?m)^{name}[ \t]*=[ \t]*(\S+)[ \t]*$", config)
        if len(values) != 1 or not re.fullmatch(pattern, values[0]):
            raise ValueError(f"Expected one valid {name} in {VERSION}")
        return values[0]

    version_pattern = r"(?:0|[1-9][0-9]*)(?:\.(?:0|[1-9][0-9]*)){2}"
    marketing = field("MARKETING_VERSION", version_pattern)
    last = field("LAST_VERSION", version_pattern)
    train = field("LAST_BUILD", r"[1-9][0-9]*[A-Z]+[1-9][0-9]*")
    baseline = int(field("APPLE_LAST_COUNTER", r"[1-9][0-9]*"))
    return baseline, marketing, last, train


def train_letters(minor):
    letters = ""
    index = minor + 1
    while index:
        index, digit = divmod(index - 1, 26)
        letters = chr(ord("A") + digit) + letters
    return letters


def build_number(last, current, anchor, batches, phase):
    previous = tuple(map(int, last.split(".")))
    target = tuple(map(int, current.split(".")))
    generation, letters, serial = re.fullmatch(r"([0-9]+)([A-Z]+)([0-9]+)", anchor).groups()
    if letters != train_letters(previous[1]):
        raise ValueError("Release build train does not match LAST_VERSION")
    if phase not in ("beta", "release") or target < previous:
        raise ValueError("Invalid build phase or product version rollback")
    annual = target[0] != previous[0]
    minor = target[1] != previous[1]
    if annual and target[1:] != (0, 0):
        raise ValueError("An annual upgrade resets both minor and patch")
    if minor and target[2]:
        raise ValueError("A minor upgrade resets the patch")
    r = int(serial)
    n = r + max(0, batches - 1)
    if phase == "beta":
        return f"{generation}{letters}9{n}"
    if target == previous:
        return f"{generation}{letters}{n + 1}"
    if annual or minor:
        return f"{int(generation) + int(annual)}{train_letters(target[1])}{max(1, batches)}"
    return f"{generation}{letters}{max(r + 1, n)}"


def read_counter(baseline: int) -> int:
    if not COUNTER.exists():
        return baseline
    value = COUNTER.read_text(encoding="ascii").strip()
    if not value.isdecimal():
        raise ValueError(f"Invalid local build counter at {COUNTER}")
    number = int(value)
    if number < baseline:
        raise ValueError(f"Local build counter {number} is below the Xcode project baseline {baseline}")
    return number


def write_counter(number: int) -> None:
    descriptor, temporary = tempfile.mkstemp(prefix="build-counter.", dir=LOCK.parent)
    try:
        with os.fdopen(descriptor, "w", encoding="ascii") as output:
            output.write(f"{number}\n")
            output.flush()
            os.fsync(output.fileno())
        os.replace(temporary, COUNTER)
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)


def write_info_plist(path: Path, template: dict, number: int, train: str, marketing: str, binary: bool) -> None:
    template.update(CFBundleVersion=str(number), FuyaoBuildTrain=train, CFBundleShortVersionString=marketing)
    permissions = path.stat().st_mode & 0o777
    descriptor, temporary = tempfile.mkstemp(prefix="numbered-info.", dir=path.parent)
    try:
        with os.fdopen(descriptor, "wb") as output:
            os.fchmod(output.fileno(), permissions)
            plistlib.dump(template, output, fmt=plistlib.FMT_BINARY if binary else plistlib.FMT_XML)
        os.replace(temporary, path)
    finally:
        if os.path.exists(temporary):
            os.unlink(temporary)


def main() -> None:
    parser = argparse.ArgumentParser(description="Reserve one local Apple app build number.")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--peek", action="store_true", help="Show the next number without reserving it.")
    mode.add_argument("--info-plist", type=Path, help="Stamp the processed app Info.plist before Xcode signs the bundle.")
    parser.add_argument("--receipt", type=Path, help="Write the build phase's derived output receipt.")
    args = parser.parse_args()
    if args.receipt and not args.info_plist:
        parser.error("--receipt requires --info-plist")

    baseline, marketing, previous, anchor = read_project_version()
    phase = os.environ.get("FUYAO_BUILD_PHASE", "release")
    if args.info_plist and "CONFIGURATION" in os.environ:
        expected = "Debug" if phase == "beta" else "Release"
        if os.environ["CONFIGURATION"] != expected:
            raise ValueError(f"{phase} requires the {expected} Xcode configuration")
    template = None
    binary = False
    if args.info_plist:
        data = args.info_plist.read_bytes()
        template = plistlib.loads(data)
        binary = data.startswith(b"bplist00")
        if not isinstance(template, dict):
            raise ValueError("The processed app Info.plist must contain a dictionary")
    LOCK.parent.mkdir(parents=True, exist_ok=True)
    with LOCK.open("a+") as lock:
        # ASVS 15.4.1/15.4.2: validate and reserve under the same cross-process lock.
        fcntl.flock(lock.fileno(), fcntl.LOCK_EX)
        current = read_counter(baseline)
        reserved = os.environ.get("FUYAO_RESERVED_BUILD_NUMBER", "").strip() if args.info_plist else ""
        if reserved:
            if not reserved.isascii() or not reserved.isdecimal() or not baseline < int(reserved) <= current:
                raise ValueError("FUYAO_RESERVED_BUILD_NUMBER must be a number already issued by this counter")
            number = int(reserved)
        elif args.info_plist and (os.environ.get("ACTION") == "indexbuild" or os.environ.get("XCODE_RUNNING_FOR_PREVIEWS") == "1"):
            number = current
        else:
            number = current + 1
        # A promotion must use the last beta batch, not consume another development number.
        batches = number - baseline - int(phase == "release")
        train = build_number(previous, marketing, anchor, batches, phase)
        # The shared manifest may already target the next Android release.
        if phase == "beta":
            marketing = previous
        if template is not None:
            is_beta = phase == "beta"
            if template["CFBundleIdentifier"].endswith(".beta") != is_beta:
                raise ValueError("Processed bundle identifier does not match FUYAO_BUILD_PHASE")
            if template.get("CFBundleDisplayName", "").endswith(" Beta") != is_beta:
                raise ValueError("Processed app name does not match FUYAO_BUILD_PHASE")
        if number > current and not args.peek:
            write_counter(number)
        if args.info_plist:
            # Xcode supplies all platform/permission keys; only stamp versions before CodeSign.
            write_info_plist(args.info_plist, template, number, train, marketing, binary)
        if args.receipt:
            args.receipt.parent.mkdir(parents=True, exist_ok=True)
            args.receipt.write_text(f"{number} {train} {marketing}\n", encoding="ascii")
        print(number, train, marketing)


if __name__ == "__main__":
    main()
