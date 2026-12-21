// Entry point: REX_DEFINE_APP registers SDL_main-compatible app factory.
#include "shd_pch.h"  // PPCImageConfig (generated)
#include "shd_app.h"

#include <jni.h>
#include <rex/perf/frame_rate.h>

REX_DEFINE_APP(shd, ShdApp::Create)

// Frame counters for the launcher's FPS overlay: {guest VdSwap count, host presents}.
// Both come from rexruntime (rex::perf) — no extra SDK patch needed.
extern "C" JNIEXPORT jlongArray JNICALL
Java_com_fspores_downpour_GameActivity_nativeFrameCounters(JNIEnv* env, jobject) {
  jlong values[2];
  values[0] = static_cast<jlong>(rex::perf::GetGuestSwapCount());
  values[1] = static_cast<jlong>(rex::perf::GetPresentStats().presents.load(std::memory_order_relaxed));
  jlongArray arr = env->NewLongArray(2);
  if (arr != nullptr) env->SetLongArrayRegion(arr, 0, 2, values);
  return arr;
}

// Current dynamic-resolution percent (100 = full 720p) for the launcher's band diagnostics.
extern "C" JNIEXPORT jint JNICALL
Java_com_fspores_downpour_GameActivity_nativeDrsPercent(JNIEnv*, jobject) {
  return jint(rex::perf::GetRenderInfo().percent);
}
