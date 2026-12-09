#include "bongo_cat/gl_api.h"

#include <string.h>

bool bongo_cat_gl_load(BongoCatGL *gl, BongoCatError *error) {
    (void)error;
    if (!gl) return false;
    memset(gl, 0, sizeof(*gl));
    gl->create_shader = glCreateShader;
    gl->shader_source = glShaderSource;
    gl->compile_shader = glCompileShader;
    gl->get_shader_iv = glGetShaderiv;
    gl->get_shader_log = glGetShaderInfoLog;
    gl->create_program = glCreateProgram;
    gl->attach_shader = glAttachShader;
    gl->link_program = glLinkProgram;
    gl->get_program_iv = glGetProgramiv;
    gl->get_program_log = glGetProgramInfoLog;
    gl->delete_shader = glDeleteShader;
    gl->delete_program = glDeleteProgram;
    gl->use_program = glUseProgram;
    gl->gen_vertex_arrays = glGenVertexArrays;
    gl->bind_vertex_array = glBindVertexArray;
    gl->delete_vertex_arrays = glDeleteVertexArrays;
    gl->gen_buffers = glGenBuffers;
    gl->bind_buffer = glBindBuffer;
    gl->buffer_data = glBufferData;
    gl->delete_buffers = glDeleteBuffers;
    gl->enable_attribute = glEnableVertexAttribArray;
    gl->attribute_pointer = glVertexAttribPointer;
    gl->uniform_location = glGetUniformLocation;
    gl->uniform_1i = glUniform1i;
    gl->uniform_matrix_4fv = glUniformMatrix4fv;
    gl->active_texture = glActiveTexture;
    gl->blend_equation = glBlendEquation;
    gl->blend_func_separate = glBlendFuncSeparate;
    return true;
}

bool bongo_cat_gl_clear_errors(void) {
    for (unsigned attempt = 0; attempt < 16; ++attempt)
        if (glGetError() == GL_NO_ERROR) return true;
    return false;
}

static GLuint compile(BongoCatGL *gl, GLenum type, const char *source, BongoCatError *error) {
    GLuint shader = gl->create_shader(type);
    gl->shader_source(shader, 1, &source, NULL);
    gl->compile_shader(shader);
    GLint ok = GL_FALSE;
    gl->get_shader_iv(shader, GL_COMPILE_STATUS, &ok);
    if (ok) return shader;
    char message[512];
    gl->get_shader_log(shader, sizeof(message), NULL, message);
    bongo_cat_error_set(error, BONGO_CAT_ERROR_PLATFORM, "Shader compilation failed: %s", message);
    gl->delete_shader(shader);
    return 0;
}

unsigned int bongo_cat_gl_program(BongoCatGL *gl, const char *vertex, const char *fragment,
    BongoCatError *error) {
    GLuint vs = compile(gl, GL_VERTEX_SHADER, vertex, error);
    GLuint fs = compile(gl, GL_FRAGMENT_SHADER, fragment, error);
    if (!vs || !fs) {
        if (vs) gl->delete_shader(vs);
        if (fs) gl->delete_shader(fs);
        return 0;
    }
    GLuint program = gl->create_program();
    gl->attach_shader(program, vs);
    gl->attach_shader(program, fs);
    gl->link_program(program);
    gl->delete_shader(vs);
    gl->delete_shader(fs);
    GLint ok = GL_FALSE;
    gl->get_program_iv(program, GL_LINK_STATUS, &ok);
    if (ok) return program;
    char message[512];
    gl->get_program_log(program, sizeof(message), NULL, message);
    bongo_cat_error_set(error, BONGO_CAT_ERROR_PLATFORM, "Shader link failed: %s", message);
    gl->delete_program(program);
    return 0;
}
