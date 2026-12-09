#include "bongo_cat/file.h"
#include "bongo_cat/gl_api.h"
#include "bongo_cat/image.h"

#include <GLES3/gl3.h>
#include <android/log.h>
#include <stb_image.h>
#include <stb_image_resize2.h>
#include <math.h>
#include <stdlib.h>
#include <string.h>

#define BONGO_CAT_LIVE2D_EFFICIENT_TEXTURE_LIMIT 2048
#ifndef GL_TEXTURE_MAX_ANISOTROPY_EXT
#define GL_TEXTURE_MAX_ANISOTROPY_EXT 0x84FE
#endif
#ifndef GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT
#define GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT 0x84FF
#endif

static int max_int(int a, int b) { return a > b ? a : b; }
static float min_float(float a, float b) { return a < b ? a : b; }

static bool has_gl_extension(const char *name) {
    GLint count = 0;
    glGetIntegerv(GL_NUM_EXTENSIONS, &count);
    for (GLint i = 0; i < count; ++i) {
        const char *ext = (const char *)glGetStringi(GL_EXTENSIONS, (GLuint)i);
        if (ext && strcmp(ext, name) == 0) return true;
    }
    return false;
}

BongoCatResult bongo_cat_image_load(const char *path, BongoCatImage *image, BongoCatError *error) {
    if (!path || !image) return BONGO_CAT_ERROR_ARGUMENT;
    memset(image, 0, sizeof(*image));
    int channels = 0;
    FILE *file = bongo_cat_file_open(path, "rb");
    image->pixels = file ? stbi_load_from_file(file, &image->width,
        &image->height, &channels, STBI_rgb_alpha) : NULL;
    image->pixels_stbi = image->pixels != NULL;
    if (file) fclose(file);
    if (!image->pixels) {
        bongo_cat_error_set(error, BONGO_CAT_ERROR_IO, "Cannot decode image: %s", path);
        return BONGO_CAT_ERROR_IO;
    }
    return BONGO_CAT_OK;
}

void bongo_cat_image_free(BongoCatImage *image) {
    if (!image) return;
    if (image->pixels) {
        if (image->pixels_stbi) stbi_image_free(image->pixels);
        else free(image->pixels);
    }
    memset(image, 0, sizeof(*image));
}

static unsigned int upload(const BongoCatImage *image, GLuint texture, bool model_texture) {
    bool created = texture == 0;
    if (created) glGenTextures(1, &texture);
    glBindTexture(GL_TEXTURE_2D, texture);
    if (created) {
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        if (model_texture && has_gl_extension("GL_EXT_texture_filter_anisotropic")) {
            GLfloat maximum = 1.0f;
            glGetFloatv(GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, &maximum);
            if (maximum > 1.0f) {
                glTexParameterf(GL_TEXTURE_2D, GL_TEXTURE_MAX_ANISOTROPY_EXT,
                    min_float(maximum, 8.0f));
            }
        }
    }
    glPixelStorei(GL_UNPACK_ALIGNMENT, 1);
    if (created) glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, image->width,
        image->height, 0, GL_RGBA, GL_UNSIGNED_BYTE, image->pixels);
    else glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, image->width, image->height,
        GL_RGBA, GL_UNSIGNED_BYTE, image->pixels);
    return texture;
}

unsigned int bongo_cat_image_texture(const char *path, int *width, int *height, BongoCatError *error) {
    BongoCatImage image;
    if (bongo_cat_image_load(path, &image, error) != BONGO_CAT_OK) return 0;
    GLuint texture = upload(&image, 0, false);
    if (width) *width = image.width;
    if (height) *height = image.height;
    bongo_cat_image_free(&image);
    return texture;
}

unsigned int bongo_cat_image_texture_thumbnail(const char *path, int max_width,
    int max_height, int *width, int *height, BongoCatError *error) {
    return bongo_cat_image_texture_resampled(path, max_width, max_height, 0.0f,
        width, height, error);
}

unsigned int bongo_cat_image_texture_model(const char *path, bool direct_decode,
    int *width, int *height, BongoCatImageAlphaMask *alpha, BongoCatError *error) {
    (void)direct_decode;
    BongoCatImage image;
    if (bongo_cat_image_load(path, &image, error) != BONGO_CAT_OK) return 0;
    GLint hardware_limit = 0;
    glGetIntegerv(GL_MAX_TEXTURE_SIZE, &hardware_limit);
    if (hardware_limit < 1) hardware_limit = BONGO_CAT_LIVE2D_EFFICIENT_TEXTURE_LIMIT;
    if (image.width > hardware_limit || image.height > hardware_limit) {
        float scale = min_float((float)hardware_limit / image.width,
            (float)hardware_limit / image.height);
        int target_w = max_int(1, (int)lroundf(image.width * scale));
        int target_h = max_int(1, (int)lroundf(image.height * scale));
        size_t bytes = (size_t)target_w * target_h * 4;
        unsigned char *scaled = malloc(bytes);
        if (scaled && stbir_resize_uint8_srgb(image.pixels, image.width, image.height,
                image.width * 4, scaled, target_w, target_h, target_w * 4, STBIR_RGBA)) {
            bongo_cat_image_free(&image);
            image.pixels = scaled;
            image.width = target_w;
            image.height = target_h;
            image.pixels_stbi = false;
            __android_log_print(ANDROID_LOG_INFO, "BongoCat",
                "Scaled oversized model texture to %dx%d: %s", target_w, target_h, path);
        } else {
            free(scaled);
        }
    }
    bongo_cat_image_make_alpha_mask(&image, alpha);
    bongo_cat_gl_clear_errors();
    GLuint texture = upload(&image, 0, true);
    GLenum upload_error = glGetError();
    if (!texture || upload_error != GL_NO_ERROR) {
        if (texture) glDeleteTextures(1, &texture);
        texture = 0;
        bongo_cat_error_set(error, upload_error == GL_OUT_OF_MEMORY
            ? BONGO_CAT_ERROR_MEMORY : BONGO_CAT_ERROR_PLATFORM,
            "OpenGL ES texture upload failed (0x%x): %s", (unsigned)upload_error, path);
    }
    if (width) *width = image.width;
    if (height) *height = image.height;
    bongo_cat_image_free(&image);
    return texture;
}

static void erase_paw(BongoCatImage *image, bool left) {
    float cx = left ? .700f : .275f, cy = left ? .515f : .397f;
    float rx = left ? .080f : .070f, ry = left ? .170f : .160f;
    for (int y = 0; y < image->height; ++y) for (int x = 0; x < image->width; ++x) {
        float dx = (x / (float)image->width - cx) / rx;
        float dy = (y / (float)image->height - cy) / ry;
        unsigned char *pixel = image->pixels + ((size_t)y * image->width + x) * 4;
        if (dx * dx + dy * dy < 1.0f && pixel[3])
            pixel[0] = pixel[1] = pixel[2] = 255;
    }
}

static bool blend_file(BongoCatImage *base, const char *path, BongoCatError *error) {
    if (!path || !path[0]) return true;
    BongoCatImage layer;
    if (bongo_cat_image_load(path, &layer, error) != BONGO_CAT_OK) return false;
    bool valid = layer.width == base->width && layer.height == base->height;
    if (valid) for (int i = 0; i < base->width * base->height; ++i) {
        unsigned char *dst = base->pixels + i * 4, *src = layer.pixels + i * 4;
        unsigned alpha = src[3], inverse = 255 - alpha, destination_alpha = dst[3];
        unsigned output_alpha = alpha * 255 + destination_alpha * inverse;
        if (!output_alpha) { memset(dst, 0, 4); continue; }
        for (int channel = 0; channel < 3; ++channel) {
            unsigned color = src[channel] * alpha * 255 +
                dst[channel] * destination_alpha * inverse;
            dst[channel] = (unsigned char)((color + output_alpha / 2) / output_alpha);
        }
        dst[3] = (unsigned char)((output_alpha + 127) / 255);
    }
    bongo_cat_image_free(&layer);
    return valid;
}

unsigned int bongo_cat_image_composite_texture(const char *base, const char *left,
    const char *right, unsigned int texture, bool erase_left, bool erase_right,
    BongoCatError *error) {
    BongoCatImage image;
    if (bongo_cat_image_load(base, &image, error) != BONGO_CAT_OK) return 0;
    if (erase_left) erase_paw(&image, true);
    if (erase_right) erase_paw(&image, false);
    bool valid = blend_file(&image, left, error) && blend_file(&image, right, error);
    if (valid) texture = upload(&image, texture, false);
    bongo_cat_image_free(&image);
    return texture;
}
