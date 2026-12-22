import argparse
import hashlib
import shutil
import struct
import zipfile
from pathlib import Path

system_digest = "0368b4352f31998647d48e1ddb6a907ac455fa4167751993f562070e669791a4"
system_name = "assets/system.zip"
required = {"assets/frizguardian.apk", "assets/frizloader.apk", "assets/firmware.fd", "lib/arm64-v8a/libfrizqemu.so"}


def digest(source):
    checksum = hashlib.sha256()
    while block := source.read(1024 * 1024):
        checksum.update(block)
    return checksum.hexdigest()


def verify(package):
    with zipfile.ZipFile(package) as archive:
        names = set(archive.namelist())
        if not required.issubset(names) or len(names) != len(archive.namelist()):
            raise ValueError("Paket içeriği geçersiz.")
        if archive.getinfo(system_name).compress_type != zipfile.ZIP_STORED:
            raise ValueError("İmaj doğrudan okunamıyor.")
        with archive.open(system_name) as source:
            if digest(source) != system_digest:
                raise ValueError("Sistem bütünlüğü doğrulanamadı.")


def bundle(application, system, destination):
    if destination.exists() or application.resolve() == destination.resolve():
        raise FileExistsError(destination)
    with system.open("rb") as source:
        if digest(source) != system_digest:
            raise ValueError("Beklenmeyen Android imajı.")
    with zipfile.ZipFile(application) as archive:
        if system_name in archive.namelist():
            raise ValueError("Android imajı zaten eklenmiş.")

    temporary = destination.with_suffix(".partial")
    try:
        shutil.copyfile(application, temporary)
        with zipfile.ZipFile(temporary, "a", allowZip64=False) as archive:
            entry = zipfile.ZipInfo(system_name)
            padding = (-(archive.start_dir + 30 + len(system_name) + 4)) % 4
            entry.extra = struct.pack("<HH", 0xcafe, padding) + bytes(padding)
            entry.file_size = system.stat().st_size
            with system.open("rb") as source, archive.open(entry, "w") as target:
                shutil.copyfileobj(source, target, 1024 * 1024)
        verify(temporary)
        temporary.rename(destination)
    finally:
        temporary.unlink(missing_ok=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("application", type=Path)
    parser.add_argument("system", type=Path)
    parser.add_argument("destination", type=Path)
    options = parser.parse_args()
    bundle(options.application, options.system, options.destination)
