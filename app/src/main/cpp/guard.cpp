#include <jni.h>
#include <cstdint>
#include <cstring>

namespace {
constexpr jint kGuardVersion = 0x52583201;

bool constant_time_equal(const char* a, const char* b) {
    if (a == nullptr || b == nullptr) return false;
    const size_t a_len = std::strlen(a);
    const size_t b_len = std::strlen(b);
    if (a_len != 64 || b_len != 64) return false;
    unsigned int diff = 0;
    for (size_t i = 0; i < 64; ++i) {
        char x = a[i], y = b[i];
        if (x >= 'a' && x <= 'f') x = static_cast<char>(x - 'a' + 'A');
        if (y >= 'a' && y <= 'f') y = static_cast<char>(y - 'a' + 'A');
        diff |= static_cast<unsigned int>(x ^ y);
    }
    return diff == 0;
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_recorderx_app_security_NativeGuard_verifySigner(JNIEnv* env, jclass, jstring actual, jstring expected) {
    if (actual == nullptr || expected == nullptr) return JNI_FALSE;
    const char* a = env->GetStringUTFChars(actual, nullptr);
    const char* e = env->GetStringUTFChars(expected, nullptr);
    if (a == nullptr || e == nullptr) {
        if (a != nullptr) env->ReleaseStringUTFChars(actual, a);
        if (e != nullptr) env->ReleaseStringUTFChars(expected, e);
        return JNI_FALSE;
    }
    const bool result = constant_time_equal(a, e);
    env->ReleaseStringUTFChars(actual, a);
    env->ReleaseStringUTFChars(expected, e);
    return result ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_recorderx_app_security_NativeGuard_guardVersion(JNIEnv*, jclass) {
    return kGuardVersion;
}
