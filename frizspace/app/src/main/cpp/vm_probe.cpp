#include <jni.h>
#include <cerrno>
#include <fcntl.h>
#include <sys/ioctl.h>
#include <unistd.h>

#if __has_include(<linux/kvm.h>)
#include <linux/kvm.h>
#endif

extern "C" JNIEXPORT jint JNICALL
Java_app_friz_space_vm_c_1vm_1probe_kvm_1api(JNIEnv*, jobject) {
#if defined(KVM_GET_API_VERSION)
    const int device = open("/dev/kvm", O_RDWR | O_CLOEXEC);

    if (device < 0)
        return -errno;

    const int version = ioctl(device, KVM_GET_API_VERSION, 0);
    const int result = version < 0 ? -errno : version;

    close(device);
    return result;
#else
    return -ENOSYS;
#endif
}
