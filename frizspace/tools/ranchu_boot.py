import argparse
import pathlib
import re
import subprocess
import tempfile


def disk_arguments(name, path, writable):
    access = "snapshot=on" if writable else "readonly=on"
    drive = f"if=none,file={path},format=raw,{access},id={name}"
    return ["-drive", drive, "-device", f"virtio-blk-device,drive={name}"]


def boot(directory, temporary, timeout, graphics_log, egl):
    parameters = (directory / "VerifiedBootParams.textproto").read_text()
    verified = re.findall(r'^param: "([a-z0-9._=]+)"$', parameters, re.MULTILINE)
    if len(verified) != 3:
        raise ValueError("Expected three verified boot parameters")

    userdata = temporary / "userdata.img"
    cache = temporary / "cache.img"
    for image, size in [(userdata, "2G"), (cache, "128M")]:
        subprocess.run(["mke2fs", "-q", "-t", "ext4", "-F", "-b", "4096", "-O", "^orphan_file", str(image), size], check=True)

    devices = "a003e00.virtio_mmio,a003c00.virtio_mmio,a003a00.virtio_mmio,a003800.virtio_mmio"
    command_line = ["console=ttyAMA0", "androidboot.hardware=ranchu", "androidboot.qemu=1", "androidboot.console=ttyAMA0", f"androidboot.boot_devices={devices}", *verified]
    if graphics_log:
        command_line.extend(["androidboot.qemu.vsync=60", "androidboot.logcat=*:W"])
        if egl:
            command_line.append(f"androidboot.hardwareegl={egl}")

    command = [
        "qemu-system-aarch64", "-machine", "virt,gic-version=3", "-cpu", "cortex-a76",
        "-accel", "tcg", "-smp", "2", "-m", "2048", "-nodefaults", "-display", "none",
        "-serial", "stdio", "-no-reboot", "-kernel", "kernel-ranchu", "-initrd", "ramdisk.img",
        "-append", " ".join(command_line)
    ]
    command += disk_arguments("system", "system.img", False)
    command += disk_arguments("metadata", "encryptionkey.img", True)
    command += disk_arguments("userdata", userdata, True)
    command += disk_arguments("vendor", "vendor.img", False)
    command += disk_arguments("cache", cache, True)
    command += ["-device", "virtio-rng-device"]
    if graphics_log:
        command[command.index("-serial") + 1] = f"file:{graphics_log.resolve()}"
        command += ["-device", "virtio-gpu-pci,romfile=,xres=720,yres=1280", "-monitor", "stdio"]

        logcat = graphics_log.resolve().with_suffix(".logcat")
        if logcat.exists() or logcat == graphics_log.resolve():
            raise FileExistsError(logcat)

        command += [
            "-device", "virtio-serial-pci,id=console",
            "-chardev", "null,id=unused",
            "-device", "virtconsole,chardev=unused,bus=console.0",
            "-chardev", f"file,id=androidlog,path={logcat}",
            "-device", "virtconsole,chardev=androidlog,bus=console.0"
        ]

    subprocess.run(command, cwd=directory, check=True, timeout=timeout)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", type=pathlib.Path)
    parser.add_argument("--timeout", type=int, default=120)
    parser.add_argument("--graphics-log", type=pathlib.Path, help="Enable VirtIO GPU and use stdio for the QEMU monitor. Use screendump with an absolute path.")
    parser.add_argument("--egl", choices=["angle", "emulation"])
    arguments = parser.parse_args()
    if arguments.egl and not arguments.graphics_log:
        parser.error("--egl requires --graphics-log")
    if arguments.graphics_log and arguments.graphics_log.exists():
        parser.error("Choose an unused graphics log path")
    with tempfile.TemporaryDirectory() as temporary:
        try:
            boot(arguments.directory.resolve(), pathlib.Path(temporary), arguments.timeout, arguments.graphics_log, arguments.egl)
        except subprocess.TimeoutExpired:
            raise SystemExit("Timeout: Android boot completion unverified")
