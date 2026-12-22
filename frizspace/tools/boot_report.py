import argparse
import collections
import pathlib
import re


def summarize(path):
    serial = path.read_text(errors="replace")
    services = re.findall(r"Service '([^']+)' \(pid \d+\) exited with status 1\b", serial)
    failures = collections.Counter(services)
    print(path.name)
    for label, event in [
        ("Android init", "init second stage started!"),
        ("VirtIO GPU", "Initialized virtio_gpu"),
        ("Zygote", "service 'zygote'"),
        ("Boot completion trigger", "processing action (sys.boot_completed=1")
    ]:
        line = next((line for line in serial.splitlines() if event in line), None)
        print(label, line.split("]")[0].strip("[ ") if line else "unverified")

    for name, count in failures.most_common(8):
        print(name, "status 1:", count)

    logcat = path.with_suffix(".logcat")
    if not logcat.is_file():
        return

    lines = logcat.read_text(errors="replace").splitlines()
    errors = collections.Counter()
    for line in lines:
        if "Abort message:" in line:
            errors[line.partition("Abort message:")[2].strip()] += 1
        elif "both vsock and goldfish_pipe paths failed" in line:
            errors["Graphics or device transport unavailable"] += 1
        elif "Failed to establish connection with the host" in line:
            errors["Host connection failed"] += 1

    for reason, count in errors.most_common(12):
        print(count, reason)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("logs", type=pathlib.Path, nargs="+")
    for log in parser.parse_args().logs:
        summarize(log)
