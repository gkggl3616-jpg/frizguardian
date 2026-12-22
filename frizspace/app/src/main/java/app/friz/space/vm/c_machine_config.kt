package app.friz.space.vm

import java.io.File

class c_machine_config(store: c_image_store, profile: machine_profile_t, transfer: File?) {
    val command = listOf(
        store.engine.absolutePath, "-machine", "virt,gic-version=3"
    ) + profile.acceleration + listOf(
        "-cpu", "max", "-object", "iothread,id=storage,poll-max-ns=0",
        "-smp", profile.cores.toString(), "-m", profile.memory.toString(), "-nodefaults", "-nic", "none", "-display", "none", "-qmp", "stdio",
        "-serial", "file:serial.log", "-drive", "if=pflash,format=raw,readonly=on,file=firmware.fd",
        "-drive", "if=pflash,format=qcow2,file=efi_vars.fd", "-drive", "if=none,id=os,file=vda.qcow2,format=qcow2,discard=unmap,detect-zeroes=unmap",
        "-device", "virtio-blk-pci,drive=os,bootindex=1,iothread=storage", "-drive", "if=none,id=data,file=vdb.qcow2,format=qcow2,discard=unmap,detect-zeroes=unmap",
        "-device", "virtio-blk-pci,drive=data,iothread=storage", "-device", "virtio-gpu-pci,romfile=,xres=${profile.width},yres=${profile.height}",
        "-device", "virtio-rng-pci", "-device", "virtio-keyboard-pci", "-device", "virtio-tablet-pci"
    ) + if (transfer == null) emptyList() else listOf(
        "-drive", "if=none,id=transfer,format=raw,readonly=on,file=fat:${transfer.absolutePath}",
        "-device", "qemu-xhci,id=usb", "-device", "usb-storage,bus=usb.0,drive=transfer,removable=on"
    )
}
