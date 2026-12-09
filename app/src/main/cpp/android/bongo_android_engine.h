#ifndef BONGO_ANDROID_ENGINE_H
#define BONGO_ANDROID_ENGINE_H

#include <stdbool.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

typedef struct BongoAndroidEngine BongoAndroidEngine;

BongoAndroidEngine *bongo_android_engine_create(const char *asset_root, const char *data_root);
void bongo_android_engine_destroy(BongoAndroidEngine *engine);

void bongo_android_engine_on_surface_created(BongoAndroidEngine *engine);
void bongo_android_engine_on_surface_changed(BongoAndroidEngine *engine, int width, int height);
void bongo_android_engine_on_draw_frame(BongoAndroidEngine *engine);
void bongo_android_engine_on_pause(BongoAndroidEngine *engine);
void bongo_android_engine_on_resume(BongoAndroidEngine *engine);

void bongo_android_engine_set_clear_color(BongoAndroidEngine *engine, float r, float g, float b);
char *bongo_android_engine_get_state_json(BongoAndroidEngine *engine);

bool bongo_android_engine_select_model(BongoAndroidEngine *engine, const char *model_id);
char *bongo_android_engine_import_model(BongoAndroidEngine *engine, const char *source_dir);
bool bongo_android_engine_remove_model(BongoAndroidEngine *engine, const char *model_id);

void bongo_android_engine_key_event(BongoAndroidEngine *engine, const char *key_name, bool down);
void bongo_android_engine_pointer_event(BongoAndroidEngine *engine, float norm_x, float norm_y,
    bool left_down, bool right_down);
void bongo_android_engine_gamepad_button(BongoAndroidEngine *engine, const char *button_name, bool down);
void bongo_android_engine_gamepad_axis(BongoAndroidEngine *engine, const char *axis_name, float value);
bool bongo_android_engine_trigger_behavior(BongoAndroidEngine *engine, const char *behavior_id);

void bongo_android_engine_update_config(BongoAndroidEngine *engine,
    bool mirror, bool mouse_mirror, bool ignore_mouse, bool audio_enabled,
    float auto_release_seconds, int max_fps, int theme, int language);

#ifdef __cplusplus
}
#endif

#endif
