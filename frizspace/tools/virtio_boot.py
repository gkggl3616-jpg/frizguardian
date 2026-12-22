import argparse
import hashlib
import os
import pathlib
import shutil
import subprocess
import tempfile
import zipfile


archive_digest = "0368b4352f31998647d48e1ddb6a907ac455fa4167751993f562070e669791a4"
disks = ("efi_vars.fd", "vda.qcow2", "vdb.qcow2")


def extract_images(archive_path, directory):
    with archive_path.open("rb") as source:
        if hashlib.file_digest(source, "sha256").hexdigest() != archive_digest:
            raise ValueError("Expected jqssun ARM64 UTM release v2026.12.17")

        source.seek(0)
        with zipfile.ZipFile(source) as archive:
            for name in disks:
                with archive.open(f"LineageOS_on_arm64.utm/Data/{name}") as image, (directory / name).open("xb") as target:
                    shutil.copyfileobj(image, target, 1024 * 1024)


def machine(firmware, serial, software_gl=False):
    display = "sdl,gl=on" if software_gl else "none"
    gpu = "virtio-gpu-gl-pci,romfile=,xres=540,yres=960" if software_gl else "virtio-gpu-pci,romfile=,xres=720,yres=1280"
    command = [
        "qemu-system-aarch64", "-machine", "virt,gic-version=3", "-accel", "tcg,thread=multi",
        "-cpu", "max", "-smp", "4", "-m", "3072", "-nodefaults", "-nic", "none",
        "-display", display, "-monitor", "stdio", "-serial", f"file:{serial}",
        "-drive", f"if=pflash,format=raw,readonly=on,file={firmware}",
        "-drive", "if=pflash,format=qcow2,file=efi_vars.fd,snapshot=on",
        "-drive", "if=none,id=os,file=vda.qcow2,format=qcow2,snapshot=on",
        "-device", "virtio-blk-pci,drive=os,bootindex=1",
        "-drive", "if=none,id=data,file=vdb.qcow2,format=qcow2,snapshot=on",
        "-device", "virtio-blk-pci,drive=data",
        "-device", gpu,
        "-device", "virtio-rng-pci", "-device", "virtio-keyboard-pci", "-device", "virtio-tablet-pci"
    ]


    if software_gl:
        logcat = serial.with_suffix(".logcat")
        if logcat.exists() or serial == logcat:
            raise FileExistsError(logcat)

        command += [
            "-device", "virtio-serial-pci,id=console",
            "-chardev", "null,id=unused",
            "-device", "virtconsole,chardev=unused,bus=console.0",
            "-chardev", f"file,id=androidlog,path={logcat}",
            "-device", "virtconsole,chardev=androidlog,bus=console.0"
        ]

    return command


def main():
    parser = argparse.ArgumentParser(description="Isolated Linux QEMU test. Use screendump with an absolute path in the monitor.")
    parser.add_argument("archive", type=pathlib.Path)
    parser.add_argument("firmware", type=pathlib.Path)
    parser.add_argument("serial", type=pathlib.Path)
    parser.add_argument("--software-gl", action="store_true", help="Use SDL offscreen with Mesa software rendering and VirtIO GL")
    arguments = parser.parse_args()
    firmware = arguments.firmware.resolve(strict=True)
    serial = arguments.serial.resolve()
    if serial.exists() or "," in str(serial) or "," in str(firmware):
        parser.error("Choose a new serial log and paths without commas")

    with tempfile.TemporaryDirectory(dir=serial.parent) as temporary:
        directory = pathlib.Path(temporary)
        extract_images(arguments.archive, directory)
        environment = dict(os.environ, TMPDIR=str(directory))
        if arguments.software_gl:
            environment.update(SDL_VIDEODRIVER="offscreen", LIBGL_ALWAYS_SOFTWARE="1", EGL_PLATFORM="surfaceless")

        subprocess.run(machine(firmware, serial, arguments.software_gl), cwd=directory, env=environment, check=True)


if __name__ == "__main__":
    main()
