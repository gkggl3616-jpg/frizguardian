#include <jni.h>
#include <cstdint>
#include <cstring>
#include <vector>

extern "C" JNIEXPORT jintArray JNICALL
Java_app_friz_guardian_scanner_c_1native_1scanner_scan_1int32(JNIEnv* environment, jobject, jbyteArray snapshot, jint value) {
    if (!snapshot)
        return environment->NewIntArray(0);

    const jsize length = environment->GetArrayLength(snapshot);
    const jsize width = static_cast<jsize>(sizeof(std::int32_t));

    if (length < width)
        return environment->NewIntArray(0);

    std::vector<jbyte> bytes(length);
    environment->GetByteArrayRegion(snapshot, 0, length, bytes.data());

    if (environment->ExceptionCheck())
        return nullptr;

    std::vector<jint> matches;

    for (jsize position = 0; position <= length - width; ++position) {
        std::int32_t candidate = 0;
        std::memcpy(&candidate, bytes.data() + position, sizeof(candidate));

        if (candidate == value)
            matches.push_back(position);
    }

    const jsize count = static_cast<jsize>(matches.size());
    jintArray result = environment->NewIntArray(count);

    if (result && count > 0)
        environment->SetIntArrayRegion(result, 0, count, matches.data());

    return result;
}
