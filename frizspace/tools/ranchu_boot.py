import argparse
import pathlib
import re
import subprocess
import tempfile


def disk_arguments(name, path, writable):
    access = "snapshot=on" if writable else "readonly=on"
    drive = f"if=none,file={path},format=raw,{access},id={name}"
    return ["-drive", drive, "-device", f"virtio-blk-device,drive={name}"]


def boot(directory, temporary, timeout):
    parameters = (directory / "VerifiedBootParams.textproto").read_text()
    verified = re.findall(r'^param: "([a-z0-9._=]+)"$', parameters, re.MULTILINE)
    if len(verified) != 3:
        raise ValueError("Expected API 31 revision 3 verified boot parameters")

    userdata = temporary / "userdata.img"
    cache = temporary / "cache.img"
    for image, size in [(userdata, "2G"), (cache, "128M")]:
        subprocess.run(["mke2fs", "-q", "-t", "ext4", "-F", "-b", "4096", "-O", "^orphan_file", str(image), size], check=True)

    devices = "a003e00.virtio_mmio,a003c00.virtio_mmio,a003a00.virtio_mmio,a003800.virtio_mmio"
    command_line = ["console=ttyAMA0", "androidboot.hardware=ranchu", "androidboot.qemu=1", "androidboot.console=ttyAMA0", f"androidboot.boot_devices={devices}", *verified]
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
    subprocess.run(command, cwd=directory, check=True, timeout=timeout)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", type=pathlib.Path)
    parser.add_argument("--timeout", type=int, default=120)
    arguments = parser.parse_args()
    with tempfile.TemporaryDirectory() as temporary:
        try:
            boot(arguments.directory.resolve(), pathlib.Path(temporary), arguments.timeout)
        except subprocess.TimeoutExpired:
            raise SystemExit("Timeout: Android boot completion unverified")
