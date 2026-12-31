#include <jni.h>
extern "C" JNIEXPORT jstring JNICALL
Java_com_qwenpocket_NativeBridge_status(JNIEnv* env, jclass) {
    return env->NewStringUTF("JNI 正常；llama.cpp 尚未集成");
}
