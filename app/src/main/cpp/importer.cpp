#include <jni.h>
#include <assimp/Importer.hpp>
#include <assimp/scene.h>
#include <assimp/Exporter.hpp>
#include <assimp/postprocess.h>
#include <limits>
#include <string>
#include <vector>
extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_mahim_quick3d_MainActivity_nativeConvertToGlb(JNIEnv* env, jobject, jbyteArray input, jstring extension) {
    if (!input || !extension) return nullptr;
    const jsize n = env->GetArrayLength(input);
    if (n <= 0) return nullptr;
    std::vector<unsigned char> bytes(static_cast<size_t>(n));
    env->GetByteArrayRegion(input, 0, n, reinterpret_cast<jbyte*>(bytes.data()));
    if (env->ExceptionCheck()) return nullptr;
    const char* chars = env->GetStringUTFChars(extension, nullptr);
    if (!chars) return nullptr;
    std::string ext(chars);
    env->ReleaseStringUTFChars(extension, chars);
    if (!ext.empty() && ext[0] == '.') ext.erase(0, 1);
    Assimp::Importer importer;
    const aiScene* scene = importer.ReadFileFromMemory(bytes.data(), bytes.size(),
        aiProcess_Triangulate | aiProcess_JoinIdenticalVertices |
        aiProcess_GenSmoothNormals | aiProcess_ImproveCacheLocality |
        aiProcess_SortByPType | aiProcess_LimitBoneWeights |
        aiProcess_ValidateDataStructure, ext.c_str());
    if (!scene || (scene->mFlags & AI_SCENE_FLAGS_INCOMPLETE) || !scene->mRootNode) return nullptr;
    Assimp::Exporter exporter;
    const aiExportDataBlob* blob = exporter.ExportToBlob(scene, "glb2");
    if (!blob || !blob->data || blob->size == 0 ||
        blob->size > static_cast<size_t>(std::numeric_limits<jsize>::max())) return nullptr;
    jbyteArray output = env->NewByteArray(static_cast<jsize>(blob->size));
    if (!output) return nullptr;
    env->SetByteArrayRegion(output, 0, static_cast<jsize>(blob->size),
        reinterpret_cast<const jbyte*>(blob->data));
    return output;
}
