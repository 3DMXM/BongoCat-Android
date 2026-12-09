#include "bongo_android_engine.h"
#include "bongo_cat/audio.h"
#include "bongo_cat/config.h"
#include "bongo_cat/input.h"
#include "bongo_cat/model.h"
#include "bongo_cat/mouse.h"
#include "bongo_cat/overlay.h"
#include "bongo_cat/path.h"
#include "../import/model_import.h"
#include "../import/model_storage.h"

#include <GLES3/gl3.h>
#include <android/log.h>
#include <math.h>
#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>
#include <yyjson.h>

#define LOG_TAG "BongoCatEngine"

struct BongoAndroidEngine {
    pthread_mutex_t lock;
    char asset_root[BONGO_CAT_PATH_CAP];
    char data_root[BONGO_CAT_PATH_CAP];
    char preferences_path[BONGO_CAT_PATH_CAP];
    char session_path[BONGO_CAT_PATH_CAP];

    BongoCatConfig config;
    BongoCatModelCatalog models;
    BongoCatBehaviorCatalog behaviors;
    BongoCatInputState input;
    BongoCatMouseTracking mouse_tracking;
    BongoCatLive2DRenderOptions render_options;

    BongoCatAudio *audio;
    BongoCatLive2D *live2d;
    BongoCatOverlay *overlay;

    char loaded_model[BONGO_CAT_ID_CAP];
    char active_effect[BONGO_CAT_PATH_CAP];
    int active_expression;
    bool model_mouse_parameters;
    bool pending_model_reload;
    bool pending_effect_apply;
    bool audio_enabled;

    bool left_mouse_down;
    bool right_mouse_down;
    float pointer_norm_x;
    float pointer_norm_y;
    bool pointer_known;

    float left_stick_x;
    float left_stick_y;
    float right_stick_x;
    float right_stick_y;
    bool left_stick_pressed;
    bool right_stick_pressed;

    int surface_width;
    int surface_height;
    int viewport_width;
    int viewport_height;
    float clear_r;
    float clear_g;
    float clear_b;
    uint64_t last_frame_ns;
};

static uint64_t monotonic_ns(void) {
    struct timespec ts;
    if (clock_gettime(CLOCK_MONOTONIC, &ts) == 0) {
        return (uint64_t)ts.tv_sec * 1000000000ull + (uint64_t)ts.tv_nsec;
    }
    return 0;
}

static float clampf_val(float v, float lo, float hi) {
    return v < lo ? lo : v > hi ? hi : v;
}

static bool stick_active(float x, float y, bool pressed) {
    return pressed || fabsf(x) > 0.001f || fabsf(y) > 0.001f;
}

static void update_hands(BongoAndroidEngine *engine) {
    if (!engine->live2d) return;
    bool left_stick = stick_active(engine->left_stick_x,
        engine->left_stick_y, engine->left_stick_pressed);
    bool right_stick = stick_active(engine->right_stick_x,
        engine->right_stick_y, engine->right_stick_pressed);
    bongo_cat_live2d_set_parameter(engine->live2d, "CatParamStickShowLeftHand", left_stick ? 1.0f : 0.0f);
    bongo_cat_live2d_set_parameter(engine->live2d, "CatParamStickShowRightHand", right_stick ? 1.0f : 0.0f);
    bongo_cat_live2d_set_parameter(engine->live2d, "CatParamLeftHandDown",
        (left_stick || bongo_cat_overlay_hand_active(engine->overlay, false)) ? 1.0f : 0.0f);
    bongo_cat_live2d_set_parameter(engine->live2d, "CatParamRightHandDown",
        (right_stick || bongo_cat_overlay_hand_active(engine->overlay, true)) ? 1.0f : 0.0f);
}

static void reset_gamepad_locked(BongoAndroidEngine *engine) {
    engine->left_stick_x = engine->left_stick_y = 0.0f;
    engine->right_stick_x = engine->right_stick_y = 0.0f;
    engine->left_stick_pressed = engine->right_stick_pressed = false;
    if (!engine->live2d) return;
    const char *params[] = {
        "CatParamStickLX", "CatParamStickLY", "CatParamStickRX",
        "CatParamStickRY", "CatParamStickLeftDown", "CatParamStickRightDown"
    };
    for (size_t i = 0; i < sizeof(params) / sizeof(params[0]); ++i) {
        bongo_cat_live2d_set_parameter(engine->live2d, params[i], 0.0f);
    }
    const char *buttons[] = {
        "South", "East", "West", "North", "Select", "Mode", "Start",
        "LeftTrigger", "RightTrigger", "LeftTrigger2", "RightTrigger2",
        "DPadUp", "DPadDown", "DPadLeft", "DPadRight", "LeftThumb", "RightThumb"
    };
    for (size_t i = 0; i < sizeof(buttons) / sizeof(buttons[0]); ++i) {
        bongo_cat_overlay_key(engine->overlay, buttons[i], false);
    }
    update_hands(engine);
}

static void save_config_locked(BongoAndroidEngine *engine) {
    BongoCatError err = {0};
    bongo_cat_preferences_save(engine->preferences_path, &engine->config, &err);
    err = (BongoCatError){0};
    bongo_cat_session_save(engine->session_path, &engine->config, &err);
}

static void rescan_models_locked(BongoAndroidEngine *engine) {
    BongoCatError err = {0};
    char root[BONGO_CAT_PATH_CAP];
    bongo_cat_models_init(&engine->models);
    if (bongo_cat_path_join(root, sizeof(root), engine->asset_root, "models")) {
        bongo_cat_models_scan(&engine->models, root, true, &err);
    }
    if (bongo_cat_path_join(root, sizeof(root), engine->data_root, "custom-models") &&
        bongo_cat_path_is_dir(root)) {
        bongo_cat_model_cleanup_imports(root, &err);
        bongo_cat_models_scan(&engine->models, root, false, &err);
    }
    for (size_t i = 0; i < engine->models.count; ++i) {
        if (!engine->models.entries[i].preset) {
            bongo_cat_import_apply_metadata(&engine->config,
                engine->models.entries[i].id,
                engine->models.entries[i].adapter_directory);
        }
    }
}

static const BongoCatModelEntry *resolve_target_model_locked(BongoAndroidEngine *engine) {
    const BongoCatModelEntry *entry = bongo_cat_models_find(&engine->models, engine->config.current_model);
    if (entry) return entry;
    const char *fallbacks[] = {"standard", "keyboard", "gamepad"};
    for (size_t i = 0; i < 3; ++i) {
        entry = bongo_cat_models_find(&engine->models, fallbacks[i]);
        if (entry) return entry;
    }
    return engine->models.count > 0 ? &engine->models.entries[0] : NULL;
}

static void compute_aspect_viewport(const BongoAndroidEngine *engine,
    int *out_x, int *out_y, int *out_w, int *out_h) {
    int surf_w = engine->surface_width > 0 ? engine->surface_width : 1;
    int surf_h = engine->surface_height > 0 ? engine->surface_height : 1;
    int ref_w = 612, ref_h = 354;
    if (engine->render_options.mver_projection &&
        engine->render_options.reference_width > 0 &&
        engine->render_options.reference_height > 0) {
        ref_w = engine->render_options.reference_width;
        ref_h = engine->render_options.reference_height;
    } else if (bongo_cat_overlay_dimensions(engine->overlay, &ref_w, &ref_h)) {
        if (ref_w <= 0 || ref_h <= 0) { ref_w = 612; ref_h = 354; }
    }
    float target_aspect = (float)ref_w / (float)ref_h;
    float surf_aspect = (float)surf_w / (float)surf_h;
    int vp_w, vp_h;
    if (surf_aspect >= target_aspect) {
        vp_h = surf_h;
        vp_w = (int)lroundf((float)vp_h * target_aspect);
    } else {
        vp_w = surf_w;
        vp_h = (int)lroundf((float)vp_w / target_aspect);
    }
    if (vp_w < 1) vp_w = 1;
    if (vp_h < 1) vp_h = 1;
    *out_x = (surf_w - vp_w) / 2;
    *out_y = (surf_h - vp_h) / 2;
    *out_w = vp_w;
    *out_h = vp_h;
}

static bool load_model_on_gl_locked(BongoAndroidEngine *engine) {
    const BongoCatModelEntry *entry = resolve_target_model_locked(engine);
    if (!entry || !engine->live2d || !engine->overlay) return false;

    snprintf(engine->config.current_model, sizeof(engine->config.current_model), "%s", entry->id);
    engine->config.current_mode = entry->mode;

    BongoCatError err = {0};
    if (bongo_cat_behaviors_load(&engine->behaviors, entry, &err) != BONGO_CAT_OK) {
        __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "Behavior load warning: %s", err.message);
    }
    bongo_cat_import_mver_render_options(entry->adapter_directory, &engine->render_options);

    int vx = 0, vy = 0, vw = 612, vh = 354;
    if (engine->surface_width > 0 && engine->surface_height > 0) {
        compute_aspect_viewport(engine, &vx, &vy, &vw, &vh);
    }
    engine->viewport_width = vw;
    engine->viewport_height = vh;
    bongo_cat_live2d_reshape(engine->live2d, vw, vh);

    err = (BongoCatError){0};
    if (bongo_cat_live2d_load(engine->live2d, entry->directory, entry->setting_file,
            entry->preset, &engine->render_options, &err) != BONGO_CAT_OK) {
        __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, "Live2D load failed: %s", err.message);
        return false;
    }

    BongoCatParameterRange mouse_range;
    engine->model_mouse_parameters =
        bongo_cat_live2d_parameter(engine->live2d, "ParamMouseLeftDown", &mouse_range) ||
        bongo_cat_live2d_parameter(engine->live2d, "ParamMouseRightDown", &mouse_range);
    bongo_cat_live2d_set_render_options(engine->live2d, &engine->render_options);

    err = (BongoCatError){0};
    if (bongo_cat_overlay_load(engine->overlay, entry->adapter_directory, &err) != BONGO_CAT_OK) {
        __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "Overlay load warning: %s", err.message);
    }

    if (engine->surface_width > 0 && engine->surface_height > 0) {
        compute_aspect_viewport(engine, &vx, &vy, &vw, &vh);
        engine->viewport_width = vw;
        engine->viewport_height = vh;
        bongo_cat_live2d_resize(engine->live2d, vw, vh);
    }

    snprintf(engine->loaded_model, sizeof(engine->loaded_model), "%s", entry->id);
    engine->active_effect[0] = '\0';
    engine->active_expression = -1;
    engine->left_mouse_down = false;
    engine->right_mouse_down = false;
    engine->pointer_known = false;
    memset(&engine->mouse_tracking, 0, sizeof(engine->mouse_tracking));
    reset_gamepad_locked(engine);
    engine->pending_model_reload = false;
    engine->pending_effect_apply = false;
    return true;
}

static void apply_pointer_to_model_locked(BongoAndroidEngine *engine, float nx, float ny) {
    float x = clampf_val(nx, 0.0f, 1.0f);
    float y = clampf_val(ny, 0.0f, 1.0f);
    if (engine->config.model.mouse_mirror) x = 1.0f - x;
    float mx = engine->config.model.mirror ? 1.0f - x : x;

    bongo_cat_overlay_set_mver_pointer(engine->overlay, x, y,
        engine->left_mouse_down, engine->right_mouse_down, false);

    if (!engine->live2d || engine->config.model.ignore_mouse) return;
    static const struct { const char *id; char axis; } bindings[] = {
        {"ParamMouseX", 'X'}, {"ParamMouseY", 'Y'},
        {"ParamAngleX", 'X'}, {"ParamAngleY", 'Y'}, {"ParamAngleZ", 'Z'}
    };
    for (size_t i = 0; i < sizeof(bindings) / sizeof(bindings[0]); ++i) {
        BongoCatParameterRange range;
        if (!bongo_cat_live2d_parameter(engine->live2d, bindings[i].id, &range)) continue;
        float val = bongo_cat_mouse_parameter_value(range.minimum, range.maximum,
            mx, y, bindings[i].axis, engine->config.model.mirror);
        bongo_cat_live2d_set_parameter(engine->live2d, bindings[i].id, val);
    }
    bongo_cat_live2d_set_dragging(engine->live2d, x * 2.0f - 1.0f, 1.0f - y * 2.0f);
}

static void set_axis_locked(BongoAndroidEngine *engine, const char *id, float input) {
    BongoCatParameterRange range;
    if (!engine->live2d || !bongo_cat_live2d_parameter(engine->live2d, id, &range)) return;
    float value = clampf_val(input * range.maximum, range.minimum, range.maximum);
    bongo_cat_live2d_set_parameter(engine->live2d, id, value);
}

static void apply_input_event_locked(BongoAndroidEngine *engine, const BongoCatInputEvent *ev) {
    switch (ev->kind) {
    case BONGO_CAT_INPUT_KEY_DOWN:
    case BONGO_CAT_INPUT_KEY_UP: {
        bool down = ev->kind == BONGO_CAT_INPUT_KEY_DOWN;
        bongo_cat_overlay_key(engine->overlay, ev->name, down);
        update_hands(engine);
        break;
    }
    case BONGO_CAT_INPUT_MOUSE_DOWN:
    case BONGO_CAT_INPUT_MOUSE_UP: {
        bool down = ev->kind == BONGO_CAT_INPUT_MOUSE_DOWN;
        if (strcmp(ev->name, "Left") == 0) {
            engine->left_mouse_down = down;
            bongo_cat_live2d_set_parameter(engine->live2d, "ParamMouseLeftDown", down ? 1.0f : 0.0f);
        } else if (strcmp(ev->name, "Right") == 0) {
            engine->right_mouse_down = down;
            bongo_cat_live2d_set_parameter(engine->live2d, "ParamMouseRightDown", down ? 1.0f : 0.0f);
        }
        apply_pointer_to_model_locked(engine, engine->pointer_norm_x, engine->pointer_norm_y);
        break;
    }
    case BONGO_CAT_INPUT_GAMEPAD_BUTTON: {
        bool down = ev->value > 0.05f;
        if (strcmp(ev->name, "LeftThumb") == 0) {
            engine->left_stick_pressed = down;
            bongo_cat_overlay_key(engine->overlay, ev->name, down);
            bongo_cat_live2d_set_parameter(engine->live2d, "CatParamStickLeftDown", down ? 1.0f : 0.0f);
        } else if (strcmp(ev->name, "RightThumb") == 0) {
            engine->right_stick_pressed = down;
            bongo_cat_overlay_key(engine->overlay, ev->name, down);
            bongo_cat_live2d_set_parameter(engine->live2d, "CatParamStickRightDown", down ? 1.0f : 0.0f);
        } else {
            bongo_cat_overlay_key(engine->overlay, ev->name, down);
        }
        update_hands(engine);
        break;
    }
    case BONGO_CAT_INPUT_GAMEPAD_AXIS: {
        const char *param = NULL;
        if (strcmp(ev->name, "LeftStickX") == 0) {
            param = "CatParamStickLX"; engine->left_stick_x = ev->value;
        } else if (strcmp(ev->name, "LeftStickY") == 0) {
            param = "CatParamStickLY"; engine->left_stick_y = ev->value;
        } else if (strcmp(ev->name, "RightStickX") == 0) {
            param = "CatParamStickRX"; engine->right_stick_x = ev->value;
        } else if (strcmp(ev->name, "RightStickY") == 0) {
            param = "CatParamStickRY"; engine->right_stick_y = ev->value;
        } else if (strcmp(ev->name, "LeftTrigger2") == 0 || strcmp(ev->name, "RightTrigger2") == 0) {
            bongo_cat_overlay_key(engine->overlay, ev->name, ev->value > 0.25f);
        }
        if (param) set_axis_locked(engine, param, ev->value);
        update_hands(engine);
        break;
    }
    default:
        break;
    }
}

BongoAndroidEngine *bongo_android_engine_create(const char *asset_root, const char *data_root) {
    if (!asset_root || !data_root) return NULL;
    BongoAndroidEngine *engine = calloc(1, sizeof(*engine));
    if (!engine) return NULL;
    pthread_mutex_init(&engine->lock, NULL);

    snprintf(engine->asset_root, sizeof(engine->asset_root), "%s", asset_root);
    snprintf(engine->data_root, sizeof(engine->data_root), "%s", data_root);
    bongo_cat_path_join(engine->preferences_path, sizeof(engine->preferences_path), data_root, "preferences.json");
    bongo_cat_path_join(engine->session_path, sizeof(engine->session_path), data_root, "session.json");
    bongo_cat_path_create_directory(data_root);

    bongo_cat_config_defaults(&engine->config);
    bongo_cat_input_init(&engine->input);
    bongo_cat_models_init(&engine->models);

    BongoCatError err = {0};
    bongo_cat_preferences_load(engine->preferences_path, &engine->config, &err);
    err = (BongoCatError){0};
    bongo_cat_session_load(engine->session_path, &engine->config, &err);
    bongo_cat_config_validate(&engine->config);

    engine->audio_enabled = true;
    err = (BongoCatError){0};
    engine->audio = bongo_cat_audio_create(&err);
    if (engine->audio) bongo_cat_audio_set_enabled(engine->audio, true);

    rescan_models_locked(engine);
    const BongoCatModelEntry *entry = resolve_target_model_locked(engine);
    if (entry) {
        snprintf(engine->config.current_model, sizeof(engine->config.current_model), "%s", entry->id);
        engine->config.current_mode = entry->mode;
        err = (BongoCatError){0};
        bongo_cat_behaviors_load(&engine->behaviors, entry, &err);
        bongo_cat_import_mver_render_options(entry->adapter_directory, &engine->render_options);
    }

    engine->clear_r = 0.965f;
    engine->clear_g = 0.969f;
    engine->clear_b = 0.976f;
    engine->pointer_norm_x = 0.5f;
    engine->pointer_norm_y = 0.5f;
    engine->active_expression = -1;
    engine->pending_model_reload = true;
    engine->last_frame_ns = monotonic_ns();
    return engine;
}

void bongo_android_engine_destroy(BongoAndroidEngine *engine) {
    if (!engine) return;
    pthread_mutex_lock(&engine->lock);
    save_config_locked(engine);
    bongo_cat_audio_destroy(engine->audio);
    bongo_cat_overlay_destroy(engine->overlay);
    bongo_cat_live2d_destroy(engine->live2d);
    engine->audio = NULL;
    engine->overlay = NULL;
    engine->live2d = NULL;
    pthread_mutex_unlock(&engine->lock);
    pthread_mutex_destroy(&engine->lock);
    free(engine);
}

void bongo_android_engine_on_surface_created(BongoAndroidEngine *engine) {
    if (!engine) return;
    pthread_mutex_lock(&engine->lock);
    if (engine->overlay) {
        bongo_cat_overlay_destroy(engine->overlay);
        engine->overlay = NULL;
    }
    if (engine->live2d) {
        bongo_cat_live2d_destroy(engine->live2d);
        engine->live2d = NULL;
    }
    BongoCatError err = {0};
    engine->live2d = bongo_cat_live2d_create(engine->asset_root, &err);
    if (!engine->live2d) {
        __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, "Live2D init failed: %s", err.message);
    }
    err = (BongoCatError){0};
    engine->overlay = bongo_cat_overlay_create(&err);
    if (!engine->overlay) {
        __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, "Overlay init failed: %s", err.message);
    }
    engine->loaded_model[0] = '\0';
    engine->pending_model_reload = true;
    engine->last_frame_ns = monotonic_ns();
    pthread_mutex_unlock(&engine->lock);
}

void bongo_android_engine_on_surface_changed(BongoAndroidEngine *engine, int width, int height) {
    if (!engine || width <= 0 || height <= 0) return;
    pthread_mutex_lock(&engine->lock);
    engine->surface_width = width;
    engine->surface_height = height;
    int vx = 0, vy = 0, vw = width, vh = height;
    compute_aspect_viewport(engine, &vx, &vy, &vw, &vh);
    engine->viewport_width = vw;
    engine->viewport_height = vh;
    if (engine->live2d) {
        bongo_cat_live2d_resize(engine->live2d, vw, vh);
    }
    pthread_mutex_unlock(&engine->lock);
}

void bongo_android_engine_on_draw_frame(BongoAndroidEngine *engine) {
    if (!engine) return;
    pthread_mutex_lock(&engine->lock);

    if (engine->pending_model_reload) {
        load_model_on_gl_locked(engine);
    }
    if (engine->pending_effect_apply && engine->overlay) {
        bongo_cat_overlay_effect(engine->overlay, engine->active_effect);
        engine->pending_effect_apply = false;
    }

    uint64_t now_ns = monotonic_ns();
    uint64_t now_ms = now_ns / 1000000ull;

    BongoCatInputEvent ev;
    while (bongo_cat_input_pop(&engine->input, &ev)) {
        uint64_t delay_ms = strcmp(ev.name, "CapsLock") == 0 ? 100 : 0;
        if (ev.kind == BONGO_CAT_INPUT_KEY_DOWN && !delay_ms && engine->config.model.auto_release_seconds > 0.05f) {
            delay_ms = (uint64_t)(engine->config.model.auto_release_seconds * 1000.0f);
        }
        bongo_cat_input_auto_release(&engine->input, &ev, delay_ms);
        apply_input_event_locked(engine, &ev);
    }
    while (bongo_cat_input_take_release(&engine->input, now_ms, &ev)) {
        apply_input_event_locked(engine, &ev);
    }

    double mx = 0.0, my = 0.0;
    if (bongo_cat_input_take_mouse(&engine->input, &mx, &my)) {
        engine->pointer_norm_x = (float)mx;
        engine->pointer_norm_y = (float)my;
        engine->pointer_known = true;
        bongo_cat_mouse_target(&engine->mouse_tracking, mx * 1000.0, my * 1000.0);
    }

    float dt = engine->last_frame_ns && now_ns > engine->last_frame_ns
        ? (float)((now_ns - engine->last_frame_ns) / 1000000000.0)
        : (1.0f / 60.0f);
    if (dt > 0.25f) dt = 0.25f;
    engine->last_frame_ns = now_ns;

    double step_x = 0.0, step_y = 0.0;
    if (bongo_cat_mouse_step(&engine->mouse_tracking, dt, &step_x, &step_y)) {
        apply_pointer_to_model_locked(engine, (float)(step_x / 1000.0), (float)(step_y / 1000.0));
    } else if (engine->pointer_known) {
        apply_pointer_to_model_locked(engine, engine->pointer_norm_x, engine->pointer_norm_y);
    }

    if (engine->live2d && dt > 0.0f) {
        unsigned steps = 1;
        while (steps < 8 && dt / (float)steps > (1.0f / 30.0f)) steps++;
        float step = dt / (float)steps;
        for (unsigned i = 0; i < steps; ++i) {
            bongo_cat_live2d_update(engine->live2d, step);
        }
    }

    int surf_w = engine->surface_width > 0 ? engine->surface_width : 1;
    int surf_h = engine->surface_height > 0 ? engine->surface_height : 1;
    glViewport(0, 0, surf_w, surf_h);
    glDisable(GL_SCISSOR_TEST);
    glColorMask(GL_TRUE, GL_TRUE, GL_TRUE, GL_TRUE);
    glClearColor(engine->clear_r, engine->clear_g, engine->clear_b, 1.0f);
    glClear(GL_COLOR_BUFFER_BIT);

    int vx = 0, vy = 0, vw = surf_w, vh = surf_h;
    compute_aspect_viewport(engine, &vx, &vy, &vw, &vh);
    if (vw != engine->viewport_width || vh != engine->viewport_height) {
        engine->viewport_width = vw;
        engine->viewport_height = vh;
        if (engine->live2d) bongo_cat_live2d_resize(engine->live2d, vw, vh);
    }
    glViewport(vx, vy, vw, vh);

    bool mirror = engine->config.model.mirror;
    bongo_cat_overlay_draw_background(engine->overlay, mirror);
    bongo_cat_live2d_set_mirror(engine->live2d, mirror);
    bongo_cat_live2d_draw(engine->live2d);
    if (!engine->model_mouse_parameters) {
        bongo_cat_overlay_draw_pointer_before_keys(engine->overlay);
    }
    bongo_cat_overlay_draw_keys(engine->overlay, mirror);
    bongo_cat_overlay_draw_effect(engine->overlay, mirror);
    if (!engine->model_mouse_parameters) {
        bongo_cat_overlay_draw_pointer_after_keys(engine->overlay);
    }

    glViewport(0, 0, surf_w, surf_h);
    pthread_mutex_unlock(&engine->lock);
}

void bongo_android_engine_on_pause(BongoAndroidEngine *engine) {
    if (!engine) return;
    pthread_mutex_lock(&engine->lock);
    bongo_cat_audio_set_paused(engine->audio, true);
    save_config_locked(engine);
    pthread_mutex_unlock(&engine->lock);
}

void bongo_android_engine_on_resume(BongoAndroidEngine *engine) {
    if (!engine) return;
    pthread_mutex_lock(&engine->lock);
    bongo_cat_audio_set_paused(engine->audio, false);
    engine->last_frame_ns = monotonic_ns();
    pthread_mutex_unlock(&engine->lock);
}

void bongo_android_engine_set_clear_color(BongoAndroidEngine *engine, float r, float g, float b) {
    if (!engine) return;
    pthread_mutex_lock(&engine->lock);
    engine->clear_r = clampf_val(r, 0.0f, 1.0f);
    engine->clear_g = clampf_val(g, 0.0f, 1.0f);
    engine->clear_b = clampf_val(b, 0.0f, 1.0f);
    pthread_mutex_unlock(&engine->lock);
}

static const char *behavior_kind_str(BongoCatBehaviorKind kind) {
    switch (kind) {
    case BONGO_CAT_BEHAVIOR_MOTION: return "motion";
    case BONGO_CAT_BEHAVIOR_EXPRESSION: return "expression";
    case BONGO_CAT_BEHAVIOR_SOUND: return "sound";
    case BONGO_CAT_BEHAVIOR_EFFECT: return "effect";
    default: return "motion";
    }
}

char *bongo_android_engine_get_state_json(BongoAndroidEngine *engine) {
    if (!engine) return NULL;
    pthread_mutex_lock(&engine->lock);

    yyjson_mut_doc *doc = yyjson_mut_doc_new(NULL);
    yyjson_mut_val *root = yyjson_mut_obj(doc);
    yyjson_mut_doc_set_root(doc, root);

#ifdef BONGO_CAT_HAS_CUBISM
    yyjson_mut_obj_add_bool(doc, root, "hasCubism", true);
#else
    yyjson_mut_obj_add_bool(doc, root, "hasCubism", false);
#endif
    yyjson_mut_obj_add_str(doc, root, "currentModelId", engine->config.current_model);
    yyjson_mut_obj_add_str(doc, root, "currentMode", bongo_cat_mode_name(engine->config.current_mode));
    yyjson_mut_obj_add_int(doc, root, "activeExpression", engine->active_expression);

    yyjson_mut_val *cfg = yyjson_mut_obj_add_obj(doc, root, "config");
    yyjson_mut_obj_add_bool(doc, cfg, "mirror", engine->config.model.mirror);
    yyjson_mut_obj_add_bool(doc, cfg, "mouseMirror", engine->config.model.mouse_mirror);
    yyjson_mut_obj_add_bool(doc, cfg, "ignoreMouse", engine->config.model.ignore_mouse);
    yyjson_mut_obj_add_bool(doc, cfg, "audioEnabled", engine->audio_enabled);
    yyjson_mut_obj_add_real(doc, cfg, "autoReleaseSeconds", engine->config.model.auto_release_seconds);
    yyjson_mut_obj_add_int(doc, cfg, "maxFps", engine->config.model.max_fps);
    yyjson_mut_obj_add_int(doc, cfg, "theme", (int)engine->config.app.theme);
    yyjson_mut_obj_add_int(doc, cfg, "language", (int)engine->config.app.language);

    yyjson_mut_val *models_arr = yyjson_mut_obj_add_arr(doc, root, "models");
    for (size_t i = 0; i < engine->models.count; ++i) {
        const BongoCatModelEntry *entry = &engine->models.entries[i];
        yyjson_mut_val *item = yyjson_mut_arr_add_obj(doc, models_arr);
        yyjson_mut_obj_add_str(doc, item, "id", entry->id);
        yyjson_mut_obj_add_str(doc, item, "displayName",
            entry->display_name[0] ? entry->display_name : entry->id);
        yyjson_mut_obj_add_str(doc, item, "mode", bongo_cat_mode_name(entry->mode));
        yyjson_mut_obj_add_bool(doc, item, "preset", entry->preset);
        char cover_path[BONGO_CAT_PATH_CAP];
        if (bongo_cat_path_join(cover_path, sizeof(cover_path),
                entry->adapter_directory, "resources/cover.png") &&
            bongo_cat_path_is_file(cover_path)) {
            yyjson_mut_obj_add_str(doc, item, "coverPath", cover_path);
        } else {
            yyjson_mut_obj_add_str(doc, item, "coverPath", "");
        }
    }

    yyjson_mut_val *beh_arr = yyjson_mut_obj_add_arr(doc, root, "behaviors");
    for (size_t i = 0; i < engine->behaviors.count; ++i) {
        const BongoCatBehaviorEntry *b = &engine->behaviors.entries[i];
        yyjson_mut_val *item = yyjson_mut_arr_add_obj(doc, beh_arr);
        yyjson_mut_obj_add_str(doc, item, "id", b->id);
        yyjson_mut_obj_add_str(doc, item, "label", b->label);
        yyjson_mut_obj_add_str(doc, item, "kind", behavior_kind_str(b->kind));
        yyjson_mut_obj_add_str(doc, item, "group", b->group);
        yyjson_mut_obj_add_int(doc, item, "index", b->index);
        yyjson_mut_obj_add_bool(doc, item, "hasSound", b->sound[0] != '\0');
    }

    char *json = yyjson_mut_write(doc, 0, NULL);
    yyjson_mut_doc_free(doc);
    pthread_mutex_unlock(&engine->lock);
    return json;
}

bool bongo_android_engine_select_model(BongoAndroidEngine *engine, const char *model_id) {
    if (!engine || !model_id) return false;
    pthread_mutex_lock(&engine->lock);
    const BongoCatModelEntry *entry = bongo_cat_models_find(&engine->models, model_id);
    if (!entry) {
        pthread_mutex_unlock(&engine->lock);
        return false;
    }
    snprintf(engine->config.current_model, sizeof(engine->config.current_model), "%s", entry->id);
    engine->config.current_mode = entry->mode;
    BongoCatError err = {0};
    bongo_cat_behaviors_load(&engine->behaviors, entry, &err);
    bongo_cat_import_mver_render_options(entry->adapter_directory, &engine->render_options);
    engine->pending_model_reload = true;
    engine->active_effect[0] = '\0';
    engine->active_expression = -1;
    save_config_locked(engine);
    pthread_mutex_unlock(&engine->lock);
    return true;
}

char *bongo_android_engine_import_model(BongoAndroidEngine *engine, const char *source_dir) {
    yyjson_mut_doc *doc = yyjson_mut_doc_new(NULL);
    yyjson_mut_val *root = yyjson_mut_obj(doc);
    yyjson_mut_doc_set_root(doc, root);

    if (!engine || !source_dir) {
        yyjson_mut_obj_add_bool(doc, root, "ok", false);
        yyjson_mut_obj_add_str(doc, root, "error", "Invalid arguments");
        char *out = yyjson_mut_write(doc, 0, NULL);
        yyjson_mut_doc_free(doc);
        return out;
    }

    pthread_mutex_lock(&engine->lock);
    BongoCatImportReceipt receipt = {0};
    BongoCatError err = {0};
    BongoCatResult res = bongo_cat_import_install(source_dir, engine->data_root, &receipt, &err);
    if (res == BONGO_CAT_OK && receipt.count > 0) {
        rescan_models_locked(engine);
        const BongoCatModelEntry *entry = bongo_cat_models_find(&engine->models, receipt.ids[0]);
        if (entry) {
            snprintf(engine->config.current_model, sizeof(engine->config.current_model), "%s", entry->id);
            engine->config.current_mode = entry->mode;
            BongoCatError beh_err = {0};
            bongo_cat_behaviors_load(&engine->behaviors, entry, &beh_err);
            bongo_cat_import_mver_render_options(entry->adapter_directory, &engine->render_options);
            engine->pending_model_reload = true;
            save_config_locked(engine);
        }
        yyjson_mut_obj_add_bool(doc, root, "ok", true);
        yyjson_mut_obj_add_str(doc, root, "modelId", receipt.ids[0]);
        yyjson_mut_obj_add_str(doc, root, "error", "");
    } else {
        yyjson_mut_obj_add_bool(doc, root, "ok", false);
        yyjson_mut_obj_add_str(doc, root, "modelId", "");
        yyjson_mut_obj_add_str(doc, root, "error",
            err.message[0] ? err.message : "No valid Live2D / Mver model found in archive");
    }
    pthread_mutex_unlock(&engine->lock);

    char *out = yyjson_mut_write(doc, 0, NULL);
    yyjson_mut_doc_free(doc);
    return out;
}

bool bongo_android_engine_remove_model(BongoAndroidEngine *engine, const char *model_id) {
    if (!engine || !model_id) return false;
    pthread_mutex_lock(&engine->lock);
    const BongoCatModelEntry *entry = bongo_cat_models_find(&engine->models, model_id);
    if (!entry || entry->preset || entry->managed) {
        pthread_mutex_unlock(&engine->lock);
        return false;
    }
    bool was_current = strcmp(engine->config.current_model, model_id) == 0;
    char dir[BONGO_CAT_PATH_CAP];
    snprintf(dir, sizeof(dir), "%s", entry->storage_directory);
    BongoCatError err = {0};
    bool ok = bongo_cat_model_remove_tree(dir, &err);
    if (ok) {
        rescan_models_locked(engine);
        if (was_current) {
            const BongoCatModelEntry *next = resolve_target_model_locked(engine);
            if (next) {
                snprintf(engine->config.current_model, sizeof(engine->config.current_model), "%s", next->id);
                engine->config.current_mode = next->mode;
                bongo_cat_behaviors_load(&engine->behaviors, next, &err);
                bongo_cat_import_mver_render_options(next->adapter_directory, &engine->render_options);
                engine->pending_model_reload = true;
            }
        }
        save_config_locked(engine);
    }
    pthread_mutex_unlock(&engine->lock);
    return ok;
}

void bongo_android_engine_key_event(BongoAndroidEngine *engine, const char *key_name, bool down) {
    if (!engine || !key_name || !key_name[0]) return;
    BongoCatInputEvent ev = {0};
    ev.kind = down ? BONGO_CAT_INPUT_KEY_DOWN : BONGO_CAT_INPUT_KEY_UP;
    ev.timestamp_ms = monotonic_ns() / 1000000ull;
    ev.value = down ? 1.0f : 0.0f;
    snprintf(ev.name, sizeof(ev.name), "%s", key_name);
    bongo_cat_input_push(&engine->input, &ev);
}

void bongo_android_engine_pointer_event(BongoAndroidEngine *engine, float norm_x, float norm_y,
    bool left_down, bool right_down) {
    if (!engine) return;
    bongo_cat_input_mouse(&engine->input, clampf_val(norm_x, 0.0f, 1.0f),
        clampf_val(norm_y, 0.0f, 1.0f));

    BongoCatInputEvent ev = {0};
    ev.timestamp_ms = monotonic_ns() / 1000000ull;
    ev.kind = left_down ? BONGO_CAT_INPUT_MOUSE_DOWN : BONGO_CAT_INPUT_MOUSE_UP;
    snprintf(ev.name, sizeof(ev.name), "Left");
    bongo_cat_input_push(&engine->input, &ev);

    ev.kind = right_down ? BONGO_CAT_INPUT_MOUSE_DOWN : BONGO_CAT_INPUT_MOUSE_UP;
    snprintf(ev.name, sizeof(ev.name), "Right");
    bongo_cat_input_push(&engine->input, &ev);
}

void bongo_android_engine_gamepad_button(BongoAndroidEngine *engine, const char *button_name, bool down) {
    if (!engine || !button_name || !button_name[0]) return;
    BongoCatInputEvent ev = {0};
    ev.kind = BONGO_CAT_INPUT_GAMEPAD_BUTTON;
    ev.timestamp_ms = monotonic_ns() / 1000000ull;
    ev.value = down ? 1.0f : 0.0f;
    snprintf(ev.name, sizeof(ev.name), "%s", button_name);
    bongo_cat_input_push(&engine->input, &ev);
}

void bongo_android_engine_gamepad_axis(BongoAndroidEngine *engine, const char *axis_name, float value) {
    if (!engine || !axis_name || !axis_name[0]) return;
    BongoCatInputEvent ev = {0};
    ev.kind = BONGO_CAT_INPUT_GAMEPAD_AXIS;
    ev.timestamp_ms = monotonic_ns() / 1000000ull;
    ev.value = clampf_val(value, -1.0f, 1.0f);
    snprintf(ev.name, sizeof(ev.name), "%s", axis_name);
    bongo_cat_input_push(&engine->input, &ev);
}

bool bongo_android_engine_trigger_behavior(BongoAndroidEngine *engine, const char *behavior_id) {
    if (!engine || !behavior_id) return false;
    pthread_mutex_lock(&engine->lock);
    const BongoCatBehaviorEntry *target = NULL;
    for (size_t i = 0; i < engine->behaviors.count; ++i) {
        if (strcmp(engine->behaviors.entries[i].id, behavior_id) == 0) {
            target = &engine->behaviors.entries[i];
            break;
        }
    }
    if (!target) {
        pthread_mutex_unlock(&engine->lock);
        return false;
    }

    char sound_to_play[BONGO_CAT_PATH_CAP] = {0};
    bool ok = true;
    switch (target->kind) {
    case BONGO_CAT_BEHAVIOR_MOTION:
        if (engine->live2d) {
            bongo_cat_live2d_start_motion(engine->live2d, target->group, target->index);
        }
        if (target->sound[0]) snprintf(sound_to_play, sizeof(sound_to_play), "%s", target->sound);
        break;
    case BONGO_CAT_BEHAVIOR_EXPRESSION:
        if (engine->live2d) {
            bongo_cat_live2d_set_expression(engine->live2d, target->index);
        }
        engine->active_expression = (engine->active_expression == target->index) ? -1 : target->index;
        break;
    case BONGO_CAT_BEHAVIOR_SOUND:
        if (target->sound[0]) {
            snprintf(sound_to_play, sizeof(sound_to_play), "%s", target->sound);
        } else {
            bongo_cat_audio_stop(engine->audio);
        }
        break;
    case BONGO_CAT_BEHAVIOR_EFFECT:
        if (target->effect[0] && strcmp(engine->active_effect, target->effect) != 0) {
            snprintf(engine->active_effect, sizeof(engine->active_effect), "%s", target->effect);
        } else {
            engine->active_effect[0] = '\0';
        }
        engine->pending_effect_apply = true;
        break;
    }

    if (sound_to_play[0] && engine->audio && engine->audio_enabled) {
        BongoCatError err = {0};
        if (bongo_cat_audio_play(engine->audio, sound_to_play, &err) != BONGO_CAT_OK) {
            __android_log_print(ANDROID_LOG_WARN, LOG_TAG, "Audio play warning: %s", err.message);
        }
    }
    pthread_mutex_unlock(&engine->lock);
    return ok;
}

void bongo_android_engine_update_config(BongoAndroidEngine *engine,
    bool mirror, bool mouse_mirror, bool ignore_mouse, bool audio_enabled,
    float auto_release_seconds, int max_fps, int theme, int language) {
    if (!engine) return;
    pthread_mutex_lock(&engine->lock);
    engine->config.model.mirror = mirror;
    engine->config.model.mouse_mirror = mouse_mirror;
    engine->config.model.ignore_mouse = ignore_mouse;
    engine->config.model.auto_release_seconds = auto_release_seconds;
    engine->config.model.max_fps = max_fps;
    engine->config.app.theme = (BongoCatTheme)theme;
    engine->config.app.language = (BongoCatLanguage)language;
    bongo_cat_config_validate(&engine->config);

    engine->audio_enabled = audio_enabled;
    if (engine->audio) {
        bongo_cat_audio_set_enabled(engine->audio, audio_enabled);
    }
    save_config_locked(engine);
    pthread_mutex_unlock(&engine->lock);
}
