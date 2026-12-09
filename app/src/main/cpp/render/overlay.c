#include "bongo_cat/overlay.h"
#include "bongo_cat/gl_api.h"
#include "bongo_cat/image.h"
#include "bongo_cat/path.h"
#include "mver_pointer_overlay.h"
#include <GLES3/gl3.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#define OVERLAY_CACHE_CAP 12

typedef struct TextureSlot {
    char path[BONGO_CAT_PATH_CAP];
    GLuint texture;
    uint64_t used;
} TextureSlot;

struct BongoCatOverlay {
    BongoCatGL gl;
    BongoCatMverPointerOverlay *mver_pointer;
    GLuint program;
    GLint mirror_location;
    GLint image_location;
    GLint erase_left_location;
    GLint erase_right_location;
    GLint premultiply_location;
    GLuint vao;
    GLuint vbo;
    GLuint background;
    int base_width;
    int base_height;
    bool composed_cover;
    bool clean_paws;
    TextureSlot cache[OVERLAY_CACHE_CAP];
    GLuint left;
    GLuint right;
    GLuint effect;
    char left_name[BONGO_CAT_ID_CAP];
    char right_name[BONGO_CAT_ID_CAP];
    char directory[BONGO_CAT_PATH_CAP];
    uint64_t clock;
};

static const char *vertex_source =
    "#version 300 es\n"
    "layout(location=0) in vec2 pos;\n"
    "layout(location=1) in vec2 uv;\n"
    "out vec2 tex;\n"
    "uniform bool mirror;\n"
    "void main() {\n"
    "    float x = mirror ? -pos.x : pos.x;\n"
    "    gl_Position = vec4(x, pos.y, 0.0, 1.0);\n"
    "    tex = uv;\n"
    "}\n";

static const char *fragment_source =
    "#version 300 es\n"
    "precision mediump float;\n"
    "in vec2 tex;\n"
    "out vec4 color;\n"
    "uniform sampler2D image;\n"
    "uniform bool erase_left;\n"
    "uniform bool erase_right;\n"
    "uniform bool premultiply;\n"
    "void main() {\n"
    "    color = texture(image, tex);\n"
    "    if (color.a <= 0.001) discard;\n"
    "    vec2 dl = (tex - vec2(0.700, 0.515)) / vec2(0.080, 0.170);\n"
    "    vec2 dr = (tex - vec2(0.275, 0.397)) / vec2(0.070, 0.160);\n"
    "    bool l = dot(dl, dl) < 1.0;\n"
    "    bool r = dot(dr, dr) < 1.0;\n"
    "    if ((erase_left && l) || (erase_right && r)) color.rgb = vec3(1.0);\n"
    "    if (premultiply) color.rgb *= color.a;\n"
    "}\n";

static void clear_textures(BongoCatOverlay *value) {
    if (value->background) glDeleteTextures(1, &value->background);
    value->background = 0;
    value->base_width = 0;
    value->base_height = 0;
    value->clean_paws = false;
    value->composed_cover = false;
    for (size_t i = 0; i < OVERLAY_CACHE_CAP; ++i) {
        if (value->cache[i].texture) glDeleteTextures(1, &value->cache[i].texture);
        memset(&value->cache[i], 0, sizeof(value->cache[i]));
    }
    value->left = value->right = 0;
    value->effect = 0;
    value->left_name[0] = value->right_name[0] = '\0';
}

BongoCatOverlay *bongo_cat_overlay_create(BongoCatError *error) {
    BongoCatOverlay *value = calloc(1, sizeof(*value));
    if (!value || !bongo_cat_gl_load(&value->gl, error)) {
        free(value);
        return NULL;
    }
    value->program = bongo_cat_gl_program(&value->gl, vertex_source, fragment_source, error);
    if (!value->program) {
        free(value);
        return NULL;
    }
    value->mirror_location = value->gl.uniform_location(value->program, "mirror");
    value->image_location = value->gl.uniform_location(value->program, "image");
    value->erase_left_location = value->gl.uniform_location(value->program, "erase_left");
    value->erase_right_location = value->gl.uniform_location(value->program, "erase_right");
    value->premultiply_location = value->gl.uniform_location(value->program, "premultiply");
    const float vertices[] = {-1, -1, 0, 1, 1, -1, 1, 1, -1, 1, 0, 0, 1, 1, 1, 0};
    value->gl.gen_vertex_arrays(1, &value->vao);
    value->gl.bind_vertex_array(value->vao);
    value->gl.gen_buffers(1, &value->vbo);
    value->gl.bind_buffer(GL_ARRAY_BUFFER, value->vbo);
    value->gl.buffer_data(GL_ARRAY_BUFFER, sizeof(vertices), vertices, GL_STATIC_DRAW);
    value->gl.enable_attribute(0);
    value->gl.attribute_pointer(0, 2, GL_FLOAT, GL_FALSE, sizeof(float) * 4, NULL);
    value->gl.enable_attribute(1);
    value->gl.attribute_pointer(1, 2, GL_FLOAT, GL_FALSE, sizeof(float) * 4,
        (const void *)(sizeof(float) * 2));
    value->gl.bind_vertex_array(0);
    value->mver_pointer = bongo_cat_mver_pointer_overlay_create(error);
    if (!value->mver_pointer) {
        bongo_cat_overlay_destroy(value);
        return NULL;
    }
    return value;
}

void bongo_cat_overlay_destroy(BongoCatOverlay *value) {
    if (!value) return;
    bongo_cat_mver_pointer_overlay_destroy(value->mver_pointer);
    clear_textures(value);
    if (value->vbo) value->gl.delete_buffers(1, &value->vbo);
    if (value->vao) value->gl.delete_vertex_arrays(1, &value->vao);
    if (value->program) value->gl.delete_program(value->program);
    free(value);
}

BongoCatResult bongo_cat_overlay_load(BongoCatOverlay *value, const char *directory, BongoCatError *error) {
    if (!value || !directory) return BONGO_CAT_ERROR_ARGUMENT;
    clear_textures(value);
    snprintf(value->directory, sizeof(value->directory), "%s", directory);
    char path[BONGO_CAT_PATH_CAP];
#ifdef BONGO_CAT_HAS_CUBISM
    bongo_cat_path_join(path, sizeof(path), directory, "resources/background.png");
#else
    bongo_cat_path_join(path, sizeof(path), directory, "resources/cover.png");
    value->composed_cover = true;
    value->clean_paws = true;
    if (!bongo_cat_path_is_file(path)) {
        bongo_cat_path_join(path, sizeof(path), directory, "resources/background.png");
        value->composed_cover = false;
        value->clean_paws = false;
    }
#endif
    if (bongo_cat_path_is_file(path)) {
        value->background = bongo_cat_image_texture(path,
            &value->base_width, &value->base_height, error);
    }
    return bongo_cat_mver_pointer_overlay_load(value->mver_pointer,
        directory, error) ? BONGO_CAT_OK : BONGO_CAT_ERROR_IO;
}

bool bongo_cat_overlay_dimensions(const BongoCatOverlay *value, int *width, int *height) {
    if (!value || value->base_width <= 0 || value->base_height <= 0) return false;
    if (width) *width = value->base_width;
    if (height) *height = value->base_height;
    return true;
}

static GLuint cached_texture(BongoCatOverlay *value, const char *path) {
    value->clock++;
    TextureSlot *oldest = NULL;
    for (size_t i = 0; i < OVERLAY_CACHE_CAP; ++i) {
        TextureSlot *slot = &value->cache[i];
        if (slot->texture && strcmp(slot->path, path) == 0) {
            slot->used = value->clock;
            return slot->texture;
        }
        if (slot->texture &&
            (slot->texture == value->left || slot->texture == value->right ||
            slot->texture == value->effect)) continue;
        if (!oldest || !slot->texture || slot->used < oldest->used) oldest = slot;
    }
    if (!oldest) return 0;
    if (oldest->texture) glDeleteTextures(1, &oldest->texture);
    BongoCatError ignored = {0};
    oldest->texture = bongo_cat_image_texture(path, NULL, NULL, &ignored);
    snprintf(oldest->path, sizeof(oldest->path), "%s", path);
    oldest->used = value->clock;
    return oldest->texture;
}

static bool key_path(BongoCatOverlay *value, const char *group, const char *name,
    char path[BONGO_CAT_PATH_CAP]) {
    char relative[BONGO_CAT_PATH_CAP];
    snprintf(relative, sizeof(relative), "resources/%s/%s.png", group, name);
    bongo_cat_path_join(path, BONGO_CAT_PATH_CAP, value->directory, relative);
    if (bongo_cat_path_is_file(path)) return true;
    if (name[0] == 'F' && name[1] >= '0' && name[1] <= '9') {
        snprintf(relative, sizeof(relative), "resources/%s/Fn.png", group);
        bongo_cat_path_join(path, BONGO_CAT_PATH_CAP, value->directory, relative);
        return bongo_cat_path_is_file(path);
    }
    return false;
}

int bongo_cat_overlay_key(BongoCatOverlay *value, const char *name, bool pressed) {
    if (!value || !name) return -1;
    bool right;
    char path[BONGO_CAT_PATH_CAP];
    if (key_path(value, "right-keys", name, path)) right = true;
    else if (key_path(value, "left-keys", name, path)) right = false;
    else return -1;
    char *active_name = right ? value->right_name : value->left_name;
    GLuint *active = right ? &value->right : &value->left;
    if (pressed) {
        snprintf(active_name, BONGO_CAT_ID_CAP, "%s", name);
        *active = cached_texture(value, path);
    } else if (strcmp(active_name, name) == 0) {
        active_name[0] = '\0';
        *active = 0;
    }
    return right ? 1 : 0;
}

bool bongo_cat_overlay_hand_active(const BongoCatOverlay *value, bool right) {
    return value && (right ? value->right : value->left) != 0;
}

bool bongo_cat_overlay_mver_pointer_enabled(const BongoCatOverlay *value) {
    return value && bongo_cat_mver_pointer_overlay_enabled(value->mver_pointer);
}

bool bongo_cat_overlay_mver_pointer_left_handed(const BongoCatOverlay *value) {
    return value && bongo_cat_mver_pointer_overlay_left_handed(value->mver_pointer);
}

void bongo_cat_overlay_set_mver_pointer(BongoCatOverlay *value,
    float x_ratio, float y_ratio, bool left, bool right, bool side) {
    if (value) bongo_cat_mver_pointer_overlay_set(value->mver_pointer,
        x_ratio, y_ratio, left, right, side);
}

bool bongo_cat_overlay_effect(BongoCatOverlay *value, const char *path) {
    if (!value) return false;
    value->effect = 0;
    if (!path || !*path) return true;
    if (!bongo_cat_path_is_file(path)) return false;
    value->effect = cached_texture(value, path);
    return value->effect != 0;
}

static void draw(BongoCatOverlay *value, GLuint texture, bool mirror, bool is_background) {
    if (!value || !texture) return;
    glDisable(GL_DEPTH_TEST);
    glDisable(GL_CULL_FACE);
    glDisable(GL_STENCIL_TEST);
    glEnable(GL_BLEND);
    value->gl.blend_equation(GL_FUNC_ADD);
    value->gl.blend_func_separate(GL_ONE, GL_ONE_MINUS_SRC_ALPHA,
        GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
    value->gl.use_program(value->program);
    value->gl.uniform_1i(value->mirror_location, mirror);
    value->gl.uniform_1i(value->image_location, 0);
    value->gl.uniform_1i(value->erase_left_location,
        is_background && value->composed_cover && value->clean_paws && value->left != 0);
    value->gl.uniform_1i(value->erase_right_location,
        is_background && value->composed_cover && value->clean_paws && value->right != 0);
    value->gl.uniform_1i(value->premultiply_location, 1);
    value->gl.active_texture(GL_TEXTURE0);
    glBindTexture(GL_TEXTURE_2D, texture);
    value->gl.bind_vertex_array(value->vao);
    glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
    value->gl.bind_vertex_array(0);
}

void bongo_cat_overlay_draw_background(BongoCatOverlay *value, bool mirror) {
    if (value) draw(value, value->background, mirror, true);
}

void bongo_cat_overlay_draw_keys(BongoCatOverlay *value, bool mirror) {
    if (!value) return;
    draw(value, value->left, mirror, false);
    draw(value, value->right, mirror, false);
}

void bongo_cat_overlay_draw_pointer_before_keys(BongoCatOverlay *value) {
    if (value) bongo_cat_mver_pointer_overlay_draw_before_keys(value->mver_pointer);
}

void bongo_cat_overlay_draw_effect(BongoCatOverlay *value, bool mirror) {
    if (!value) return;
    draw(value, value->effect, mirror, false);
}

void bongo_cat_overlay_draw_pointer_after_keys(BongoCatOverlay *value) {
    if (value) bongo_cat_mver_pointer_overlay_draw_after_keys(value->mver_pointer);
}
