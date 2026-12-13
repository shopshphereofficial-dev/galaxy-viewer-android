#include <jni.h>
#include <android/bitmap.h>
#include <tiffio.h>
#include <algorithm>
#include <cstdint>
#include <string>
#include <unistd.h>

static jlong openTiff(const char* path) {
    TIFF* tif = TIFFOpen(path, "r");
    return reinterpret_cast<jlong>(tif);
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_utilitynest_galaxyviewer_TiffRegionDecoder_nativeOpen(JNIEnv* env, jobject, jstring path) {
    const char* p = env->GetStringUTFChars(path, nullptr);
    TIFF* tif = TIFFOpen(p, "r");
    env->ReleaseStringUTFChars(path, p);
    return reinterpret_cast<jlong>(tif);
}

extern "C" JNIEXPORT jintArray JNICALL
Java_com_utilitynest_galaxyviewer_TiffRegionDecoder_nativeDimensions(JNIEnv* env, jobject, jlong handle) {
    TIFF* tif = reinterpret_cast<TIFF*>(handle);
    if (!tif) return nullptr;
    uint32_t w = 0, h = 0;
    if (!TIFFGetField(tif, TIFFTAG_IMAGEWIDTH, &w) || !TIFFGetField(tif, TIFFTAG_IMAGELENGTH, &h)) return nullptr;
    jint values[2] = { static_cast<jint>(w), static_cast<jint>(h) };
    jintArray out = env->NewIntArray(2);
    env->SetIntArrayRegion(out, 0, 2, values);
    return out;
}

extern "C" JNIEXPORT jobject JNICALL
Java_com_utilitynest_galaxyviewer_TiffRegionDecoder_nativeDecode(JNIEnv* env, jobject, jlong handle,
        jint left, jint top, jint right, jint bottom, jint sample) {
    TIFF* tif = reinterpret_cast<TIFF*>(handle);
    if (!tif || sample < 1 || right <= left || bottom <= top) return nullptr;
    uint32_t imageW = 0, imageH = 0;
    TIFFGetField(tif, TIFFTAG_IMAGEWIDTH, &imageW);
    TIFFGetField(tif, TIFFTAG_IMAGELENGTH, &imageH);
    left = std::max(0, left); top = std::max(0, top);
    right = std::min(static_cast<jint>(imageW), right);
    bottom = std::min(static_cast<jint>(imageH), bottom);
    if (right <= left || bottom <= top) return nullptr;

    const int outW = (right - left + sample - 1) / sample;
    const int outH = (bottom - top + sample - 1) / sample;
    jclass bitmapClass = env->FindClass("android/graphics/Bitmap");
    jclass configClass = env->FindClass("android/graphics/Bitmap$Config");
    jfieldID argbField = env->GetStaticFieldID(configClass, "ARGB_8888", "Landroid/graphics/Bitmap$Config;");
    jobject argb = env->GetStaticObjectField(configClass, argbField);
    jmethodID create = env->GetStaticMethodID(bitmapClass, "createBitmap",
        "(IILandroid/graphics/Bitmap$Config;)Landroid/graphics/Bitmap;");
    jobject bitmap = env->CallStaticObjectMethod(bitmapClass, create, outW, outH, argb);
    if (!bitmap || env->ExceptionCheck()) return nullptr;

    AndroidBitmapInfo info{};
    if (AndroidBitmap_getInfo(env, bitmap, &info) != ANDROID_BITMAP_RESULT_SUCCESS) return nullptr;
    void* pixels = nullptr;
    if (AndroidBitmap_lockPixels(env, bitmap, &pixels) != ANDROID_BITMAP_RESULT_SUCCESS) return nullptr;
    auto* dst = static_cast<uint32_t*>(pixels);
    const bool tiled = TIFFIsTiled(tif) != 0;

    if (tiled) {
        uint32_t tw = 0, th = 0;
        TIFFGetField(tif, TIFFTAG_TILEWIDTH, &tw);
        TIFFGetField(tif, TIFFTAG_TILELENGTH, &th);
        if (tw == 0 || th == 0 || static_cast<uint64_t>(tw) * th > 64000000ULL) {
            AndroidBitmap_unlockPixels(env, bitmap); return nullptr;
        }
        auto* tile = static_cast<uint32_t*>(_TIFFmalloc(static_cast<tmsize_t>(tw) * th * sizeof(uint32_t)));
        if (!tile) { AndroidBitmap_unlockPixels(env, bitmap); return nullptr; }
        for (uint32_t ty = (static_cast<uint32_t>(top) / th) * th; ty < static_cast<uint32_t>(bottom); ty += th) {
            for (uint32_t tx = (static_cast<uint32_t>(left) / tw) * tw; tx < static_cast<uint32_t>(right); tx += tw) {
                if (TIFFReadRGBATile(tif, tx, ty, tile) < 0) continue;
                const int x0 = std::max(left, static_cast<int>(tx));
                const int x1 = std::min(right, static_cast<int>(tx + tw));
                const int y0 = std::max(top, static_cast<int>(ty));
                const int y1 = std::min(bottom, static_cast<int>(ty + th));
                for (int y = y0; y < y1; y += sample) for (int x = x0; x < x1; x += sample) {
                    uint32_t c = tile[(static_cast<uint32_t>(y) - ty) * 0 + (th - 1 - (static_cast<uint32_t>(y) - ty)) * tw + (static_cast<uint32_t>(x) - tx)];
                    int ox = (x - left) / sample, oy = (y - top) / sample;
                    dst[oy * (info.stride / 4) + ox] = c;
                }
            }
        }
        _TIFFfree(tile);
    } else {
        uint32_t rows = 0;
        TIFFGetFieldDefaulted(tif, TIFFTAG_ROWSPERSTRIP, &rows);
        if (rows == 0 || static_cast<uint64_t>(imageW) * rows > 64000000ULL) {
            AndroidBitmap_unlockPixels(env, bitmap); return nullptr;
        }
        auto* strip = static_cast<uint32_t*>(_TIFFmalloc(static_cast<tmsize_t>(imageW) * rows * sizeof(uint32_t)));
        if (!strip) { AndroidBitmap_unlockPixels(env, bitmap); return nullptr; }
        uint32_t first = (static_cast<uint32_t>(top) / rows) * rows;
        for (uint32_t sy = first; sy < static_cast<uint32_t>(bottom); sy += rows) {
            if (TIFFReadRGBAStrip(tif, sy, strip) < 0) continue;
            const uint32_t actualRows = std::min(rows, imageH - sy);
            int y0 = std::max(top, static_cast<int>(sy));
            int y1 = std::min(bottom, static_cast<int>(sy + actualRows));
            for (int y = y0; y < y1; y += sample) for (int x = left; x < right; x += sample) {
                uint32_t c = strip[(actualRows - 1 - (static_cast<uint32_t>(y) - sy)) * imageW + x];
                int ox = (x - left) / sample, oy = (y - top) / sample;
                dst[oy * (info.stride / 4) + ox] = c;
            }
        }
        _TIFFfree(strip);
    }
    AndroidBitmap_unlockPixels(env, bitmap);
    return bitmap;
}

extern "C" JNIEXPORT void JNICALL
Java_com_utilitynest_galaxyviewer_TiffRegionDecoder_nativeClose(JNIEnv*, jobject, jlong handle) {
    TIFF* tif = reinterpret_cast<TIFF*>(handle);
    if (tif) TIFFClose(tif);
}
