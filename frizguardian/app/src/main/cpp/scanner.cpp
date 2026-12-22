#include <jni.h>
#include <array>
#include <cstdint>
#include <cstring>
#include <vector>

extern "C" JNIEXPORT jintArray JNICALL
Java_app_friz_guardian_scanner_c_1native_1scanner_scan(JNIEnv* environment, jobject, jbyteArray snapshot, jbyteArray value) {
    if (!snapshot || !value)
        return environment->NewIntArray(0);

    const jsize length = environment->GetArrayLength(snapshot);
    const jsize width = environment->GetArrayLength(value);

    if (width <= 0 || width > static_cast<jsize>(sizeof(std::uint64_t)) || length < width)
        return environment->NewIntArray(0);

    std::array<jbyte, sizeof(std::uint64_t)> pattern = {};
    std::vector<jbyte> bytes(length);

    environment->GetByteArrayRegion(value, 0, width, pattern.data());
    environment->GetByteArrayRegion(snapshot, 0, length, bytes.data());

    if (environment->ExceptionCheck())
        return nullptr;

    std::vector<jint> matches;

    for (jsize position = 0; position <= length - width; ++position) {
        if (std::memcmp(bytes.data() + position, pattern.data(), static_cast<std::size_t>(width)) == 0)
            matches.push_back(position);
    }

    const jsize count = static_cast<jsize>(matches.size());
    jintArray result = environment->NewIntArray(count);

    if (result && count > 0)
        environment->SetIntArrayRegion(result, 0, count, matches.data());

    return result;
}
