#include <jni.h>
#include <assimp/Importer.hpp>
#include <assimp/scene.h>
#include <assimp/Exporter.hpp>
#include <assimp/postprocess.h>
#include <assimp/config.h>
#include <limits>
#include <string>
#include <vector>
#include <exception>
#include <cctype>

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_mahim_quick3d_MainActivity_nativeConvertToGlb(
        JNIEnv* env, jobject, jbyteArray input, jstring extension) {
    if (env == nullptr || input == nullptr || extension == nullptr) return nullptr;

    const jsize inputSize = env->GetArrayLength(input);
    if (inputSize <= 0) return nullptr;

    std::vector<unsigned char> bytes(static_cast<size_t>(inputSize));
    env->GetByteArrayRegion(input, 0, inputSize,
            reinterpret_cast<jbyte*>(bytes.data()));
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return nullptr;
    }

    const char* extChars = env->GetStringUTFChars(extension, nullptr);
    if (extChars == nullptr) return nullptr;
    std::string ext(extChars);
    env->ReleaseStringUTFChars(extension, extChars);

    if (!ext.empty() && ext.front() == '.') ext.erase(0, 1);
    for (char& c : ext) c = static_cast<char>(::tolower(static_cast<unsigned char>(c)));
    if (ext.empty()) return nullptr;

    try {
        Assimp::Importer importer;

        // FBX files from different exporters can contain pivot/helper nodes,
        // multiple geometry layers, and embedded textures. Normalize these
        // before exporting to the single-file GLB format used by Filament.
        importer.SetPropertyBool(AI_CONFIG_IMPORT_FBX_PRESERVE_PIVOTS, false);
        // Import the primary FBX geometry layer only. Reading every layer can duplicate
        // mesh data and trigger failures with files containing malformed extra layers.
        importer.SetPropertyBool(AI_CONFIG_IMPORT_FBX_READ_ALL_GEOMETRY_LAYERS, false);
        importer.SetPropertyBool(AI_CONFIG_IMPORT_FBX_READ_MATERIALS, true);
        importer.SetPropertyBool(AI_CONFIG_IMPORT_FBX_READ_TEXTURES, true);
        importer.SetPropertyBool(AI_CONFIG_IMPORT_COLLADA_IGNORE_UP_DIRECTION, false);

        const unsigned int flags =
                aiProcess_Triangulate |
                aiProcess_JoinIdenticalVertices |
                aiProcess_GenSmoothNormals |
                aiProcess_ImproveCacheLocality |
                aiProcess_SortByPType |
                aiProcess_LimitBoneWeights |
                aiProcess_PreTransformVertices |
                aiProcess_ValidateDataStructure;

        const aiScene* scene = importer.ReadFileFromMemory(
                bytes.data(), bytes.size(), flags, ext.c_str());

        if (scene == nullptr || scene->mRootNode == nullptr ||
                (scene->mFlags & AI_SCENE_FLAGS_INCOMPLETE) != 0 ||
                scene->mNumMeshes == 0) {
            return nullptr;
        }

        Assimp::Exporter exporter;
        const aiExportDataBlob* blob = exporter.ExportToBlob(scene, "glb2");
        if (blob == nullptr || blob->data == nullptr || blob->size < 20 ||
                blob->size > static_cast<size_t>(std::numeric_limits<jsize>::max())) {
            return nullptr;
        }

        // Verify the exported payload is a GLB (glTF binary) before returning
        // it to the renderer. GLB files begin with the ASCII magic "glTF".
        const unsigned char* out = static_cast<const unsigned char*>(blob->data);
        if (out[0] != 'g' || out[1] != 'l' || out[2] != 'T' || out[3] != 'F') {
            return nullptr;
        }

        jbyteArray output = env->NewByteArray(static_cast<jsize>(blob->size));
        if (output == nullptr) return nullptr;
        env->SetByteArrayRegion(output, 0, static_cast<jsize>(blob->size),
                reinterpret_cast<const jbyte*>(blob->data));
        if (env->ExceptionCheck()) {
            env->ExceptionClear();
            return nullptr;
        }
        return output;
    } catch (const std::exception&) {
        return nullptr;
    } catch (...) {
        return nullptr;
    }
}
